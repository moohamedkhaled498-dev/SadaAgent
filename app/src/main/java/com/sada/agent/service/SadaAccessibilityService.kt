package com.sada.agent.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.util.DisplayMetrics
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.sada.agent.agent.GeminiResponseParser
import com.sada.agent.agent.UiElementSummary
import com.sada.agent.core.ArabicTextUtils
import com.sada.agent.core.NavAction
import com.sada.agent.core.ScrollDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import kotlin.coroutines.resume

class SadaAccessibilityService : AccessibilityService() {

    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // On-demand node inspection avoids constant CPU usage.
    }

    override fun onInterrupt() {
        // No continuous loop to interrupt.
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
            _isConnected.value = false
        }
        screenshotExecutor.shutdownNow()
    }

    fun collectUiElements(maxNodes: Int = 140): Pair<String, List<UiElementSummary>> {
        val root = rootInActiveWindow ?: return Pair("", emptyList())
        val pkg = root.packageName?.toString() ?: ""
        val list = mutableListOf<UiElementSummary>()

        fun traverse(node: AccessibilityNodeInfo?) {
            if (node == null || list.size >= maxNodes) return
            val rect = Rect()
            node.getBoundsInScreen(rect)
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val viewId = node.viewIdResourceName.orEmpty()
            val clickable = node.isClickable
            val editable = node.isEditable
            val visible = node.isVisibleToUser

            if (visible && (text.isNotEmpty() || desc.isNotEmpty() || clickable || editable)) {
                list.add(
                    UiElementSummary(
                        className = node.className?.toString().orEmpty(),
                        text = text,
                        contentDesc = desc,
                        viewId = viewId,
                        clickable = clickable,
                        editable = editable,
                        boundsLeft = rect.left,
                        boundsTop = rect.top,
                        boundsRight = rect.right,
                        boundsBottom = rect.bottom
                    )
                )
            }
            for (i in 0 until node.childCount) {
                traverse(node.getChild(i))
            }
        }

        traverse(root)
        return Pair(pkg, list)
    }

    fun readVisibleTextSummary(maxChars: Int = 450): String {
        val (_, elements) = collectUiElements()
        val lines = elements
            .mapNotNull { it.text.ifBlank { it.contentDesc }.takeIf { s -> s.isNotBlank() } }
            .distinct()
            .take(18)
        return lines.joinToString(" ، ").take(maxChars)
    }

    fun tapByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val targetNorm = ArabicTextUtils.normalize(query)
        if (targetNorm.isEmpty()) return false

        fun findAndClick(node: AccessibilityNodeInfo?): Boolean {
            if (node == null) return false
            val text = ArabicTextUtils.normalize(node.text?.toString().orEmpty())
            val desc = ArabicTextUtils.normalize(node.contentDescription?.toString().orEmpty())
            val matched = (text.isNotEmpty() && (text == targetNorm || text.contains(targetNorm))) ||
                (desc.isNotEmpty() && (desc == targetNorm || desc.contains(targetNorm)))
            if (matched) {
                var clickable: AccessibilityNodeInfo? = node
                while (clickable != null) {
                    if (clickable.isClickable) {
                        return clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    }
                    clickable = clickable.parent
                }
                val rect = Rect()
                node.getBoundsInScreen(rect)
                if (!rect.isEmpty) {
                    return tapAbsolute(rect.exactCenterX(), rect.exactCenterY())
                }
            }
            for (i in 0 until node.childCount) {
                if (findAndClick(node.getChild(i))) return true
            }
            return false
        }

        return findAndClick(root)
    }

    fun tapNormalized(xNorm: Int, yNorm: Int): Boolean {
        val metrics = screenMetrics()
        val px = GeminiResponseParser.normalizedToPixel(xNorm, metrics.widthPixels).toFloat()
        val py = GeminiResponseParser.normalizedToPixel(yNorm, metrics.heightPixels).toFloat()
        return tapAbsolute(px, py)
    }

    fun tapAbsolute(x: Float, y: Float): Boolean {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    fun typeInFocusedField(text: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val target = findEditableNode(root) ?: return false
        target.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditableNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isEditable && node.isFocused) return node
        for (i in 0 until node.childCount) {
            val found = findEditableNode(node.getChild(i))
            if (found != null) return found
        }
        if (node.isEditable) return node
        return null
    }

    fun performScroll(direction: ScrollDirection): Boolean {
        val m = screenMetrics()
        val cx = m.widthPixels * 0.5f
        val cy = m.heightPixels * 0.5f
        val path = Path()
        when (direction) {
            ScrollDirection.DOWN -> {
                path.moveTo(cx, m.heightPixels * 0.72f)
                path.lineTo(cx, m.heightPixels * 0.25f)
            }
            ScrollDirection.UP -> {
                path.moveTo(cx, m.heightPixels * 0.28f)
                path.lineTo(cx, m.heightPixels * 0.75f)
            }
            ScrollDirection.LEFT -> {
                path.moveTo(m.widthPixels * 0.22f, cy)
                path.lineTo(m.widthPixels * 0.80f, cy)
            }
            ScrollDirection.RIGHT -> {
                path.moveTo(m.widthPixels * 0.80f, cy)
                path.lineTo(m.widthPixels * 0.22f, cy)
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 260L)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun performNav(nav: NavAction): Boolean {
        val action = when (nav) {
            NavAction.BACK -> GLOBAL_ACTION_BACK
            NavAction.HOME -> GLOBAL_ACTION_HOME
            NavAction.RECENTS -> GLOBAL_ACTION_RECENTS
            NavAction.NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
            NavAction.QUICK_SETTINGS -> GLOBAL_ACTION_QUICK_SETTINGS
            NavAction.LOCK_SCREEN -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_LOCK_SCREEN
                else return false
            }
        }
        return performGlobalAction(action)
    }

    suspend fun captureScreenshotBase64(
        maxDimension: Int = 1024,
        jpegQuality: Int = 72
    ): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null

        val rawBitmap = suspendCancellableCoroutine<Bitmap?> { cont ->
            try {
                takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    screenshotExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(screenshot: ScreenshotResult) {
                            try {
                                val hwBitmap = Bitmap.wrapHardwareBuffer(
                                    screenshot.hardwareBuffer,
                                    screenshot.colorSpace
                                )
                                val swBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                                screenshot.hardwareBuffer.close()
                                hwBitmap?.recycle()
                                if (cont.isActive) cont.resume(swBitmap)
                            } catch (_: Exception) {
                                if (cont.isActive) cont.resume(null)
                            }
                        }

                        override fun onFailure(errorCode: Int) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                )
            } catch (_: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        } ?: return null

        return withContext(Dispatchers.Default) {
            try {
                val scaled = scaleDown(rawBitmap, maxDimension)
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(40, 95), out)
                if (scaled !== rawBitmap) scaled.recycle()
                rawBitmap.recycle()
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            } catch (_: Exception) {
                rawBitmap.recycle()
                null
            }
        }
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        val longest = maxOf(w, h)
        if (longest <= maxDim) return src
        val ratio = maxDim.toFloat() / longest.toFloat()
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    @Suppress("DEPRECATION")
    private fun screenMetrics(): DisplayMetrics {
        return resources.displayMetrics
    }

    companion object {
        @Volatile
        var instance: SadaAccessibilityService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()
    }
}
