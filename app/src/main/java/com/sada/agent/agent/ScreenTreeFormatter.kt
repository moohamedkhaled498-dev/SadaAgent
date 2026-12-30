package com.sada.agent.agent

import com.sada.agent.core.ArabicTextUtils
import com.sada.agent.core.VisionMode

data class UiElementSummary(
    val className: String,
    val text: String,
    val contentDesc: String,
    val viewId: String,
    val clickable: Boolean,
    val editable: Boolean,
    val boundsLeft: Int,
    val boundsTop: Int,
    val boundsRight: Int,
    val boundsBottom: Int
) {
    val hasLabel: Boolean
        get() = text.isNotBlank() || contentDesc.isNotBlank()
}

data class ScreenStats(
    val totalInteractive: Int,
    val unlabeledInteractive: Int,
    val labeledCount: Int,
    val unlabeledRatio: Float
)

object ScreenTreeFormatter {
    private val visualKeywords = arrayOf(
        "شايف ايه", "ايه اللي في الشاشة", "صف الشاشة", "صورة", "ايقونة", "رمز",
        "لون", "شكل", "يمين", "شمال", "فوق", "تحت", "اللي جنب", "المربع",
        "النقط", "ثلاث نقط", "التلات نقط", "السهم", "القلب", "العدسة", "البحث",
        "screenshot", "what do you see", "icon", "vision", "بصورة", "بالصور", "اسكرين"
    )

    fun analyze(elements: List<UiElementSummary>): ScreenStats {
        val interactive = elements.filter { it.clickable || it.editable }
        val unlabeled = interactive.count { !it.hasLabel }
        val labeled = elements.count { it.hasLabel }
        val ratio = if (interactive.isEmpty()) 0f else unlabeled.toFloat() / interactive.size.toFloat()
        return ScreenStats(
            totalInteractive = interactive.size,
            unlabeledInteractive = unlabeled,
            labeledCount = labeled,
            unlabeledRatio = ratio
        )
    }

    fun shouldUseVision(
        userCommand: String,
        elements: List<UiElementSummary>,
        mode: VisionMode
    ): Boolean {
        return when (mode) {
            VisionMode.OFF -> false
            VisionMode.ALWAYS -> true
            VisionMode.AUTO -> {
                val normCmd = ArabicTextUtils.normalize(userCommand)
                if (ArabicTextUtils.containsAny(normCmd, *visualKeywords)) {
                    return true
                }
                val stats = analyze(elements)
                // Sparse text screen (e.g., game, canvas, image viewer, PDF, custom Compose view)
                if (stats.labeledCount < 3) return true
                // Many interactive buttons/icons have no text or contentDescription
                if (stats.totalInteractive >= 2 && stats.unlabeledInteractive >= 2 && stats.unlabeledRatio >= 0.30f) {
                    return true
                }
                false
            }
        }
    }

    fun formatCompact(
        packageName: String,
        elements: List<UiElementSummary>,
        maxElements: Int = 60
    ): String {
        val stats = analyze(elements)
        val sb = StringBuilder()
        sb.appendLine("App: $packageName")
        sb.appendLine("Stats: labeled=${stats.labeledCount}, interactive=${stats.totalInteractive}, unlabeled_interactive=${stats.unlabeledInteractive}")
        elements
            .filter { it.hasLabel || it.clickable || it.editable }
            .take(maxElements)
            .forEachIndexed { idx, el ->
                val shortClass = el.className.substringAfterLast('.')
                val flags = buildList {
                    if (el.clickable) add("click")
                    if (el.editable) add("edit")
                }.joinToString(",")
                val label = when {
                    el.text.isNotBlank() -> "\"${el.text.take(60)}\""
                    el.contentDesc.isNotBlank() -> "desc=\"${el.contentDesc.take(60)}\""
                    else -> "<NO_TEXT_ICON>"
                }
                val idPart = if (el.viewId.isNotBlank()) " id=${el.viewId.substringAfterLast('/')}" else ""
                sb.appendLine("[$idx] $shortClass($flags) $label$idPart bounds=[${el.boundsLeft},${el.boundsTop},${el.boundsRight},${el.boundsBottom}]")
            }
        return sb.toString().trim()
    }
}
