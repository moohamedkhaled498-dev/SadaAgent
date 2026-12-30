package com.sada.agent.wake

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

sealed class VoskModelState {
    data object NotInstalled : VoskModelState()
    data class Downloading(val progressPercent: Int) : VoskModelState()
    data object Extracting : VoskModelState()
    data class Ready(val path: String, val sizeMb: Int) : VoskModelState()
    data class Error(val message: String) : VoskModelState()
}

class VoskModelManager(private val context: Context) {
    private val modelsRoot: File
        get() = File(context.filesDir, "vosk_models").apply { mkdirs() }

    private val _state = MutableStateFlow(detectState())
    val state: StateFlow<VoskModelState> = _state.asStateFlow()

    fun getReadyModelDir(): File? {
        return try {
            val dir = findModelDir(modelsRoot)
            if (dir != null && dir.exists()) dir else null
        } catch (_: Exception) {
            null
        }
    }

    private fun detectState(): VoskModelState {
        val dir = getReadyModelDir() ?: return VoskModelState.NotInstalled
        return try {
            val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            val mb = (bytes / (1024L * 1024L)).toInt().coerceAtLeast(1)
            VoskModelState.Ready(dir.absolutePath, mb)
        } catch (_: Exception) {
            VoskModelState.NotInstalled
        }
    }

    fun checkInstalled(): VoskModelState {
        val s = detectState()
        _state.value = s
        return s
    }

    suspend fun downloadArabicModel(url: String): Boolean = withContext(Dispatchers.IO) {
        val zipFile = File(context.cacheDir, "vosk_ar_model.zip")
        try {
            _state.value = VoskModelState.Downloading(0)
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 60_000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) {
                conn.disconnect()
                _state.value = VoskModelState.Error("تعذر التحميل (HTTP ${conn.responseCode})")
                return@withContext false
            }

            val total = conn.contentLengthLong
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(zipFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0) {
                            val pct = ((downloaded * 100) / total).toInt().coerceIn(0, 99)
                            _state.value = VoskModelState.Downloading(pct)
                        }
                    }
                }
            }
            conn.disconnect()

            _state.value = VoskModelState.Extracting
            modelsRoot.deleteRecursively()
            modelsRoot.mkdirs()
            val canonicalRoot = modelsRoot.canonicalPath + File.separator

            ZipInputStream(BufferedInputStream(zipFile.inputStream())).use { zis ->
                val buffer = ByteArray(16 * 1024)
                var entry = zis.nextEntry
                while (entry != null) {
                    val outFile = File(modelsRoot, entry.name)
                    if (!outFile.canonicalPath.startsWith(canonicalRoot)) {
                        throw SecurityException("Zip path traversal blocked")
                    }
                    if (entry.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos ->
                            while (true) {
                                val len = zis.read(buffer)
                                if (len <= 0) break
                                fos.write(buffer, 0, len)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            zipFile.delete()
            val ready = checkInstalled() is VoskModelState.Ready
            if (!ready) {
                _state.value = VoskModelState.Error("الملف الذي تم تحميله لا يحتوي على موديل Vosk صالح")
            }
            ready
        } catch (e: Exception) {
            zipFile.delete()
            _state.value = VoskModelState.Error("فشل تحميل الموديل: ${e.message ?: "خطأ غير معروف"}")
            false
        }
    }

    fun deleteModel() {
        modelsRoot.deleteRecursively()
        _state.value = VoskModelState.NotInstalled
    }

    private fun findModelDir(root: File): File? {
        if (!root.exists()) return null
        if (File(root, "conf/mfcc.conf").exists() || File(root, "am/final.mdl").exists()) {
            return root
        }
        root.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                val found = findModelDir(child)
                if (found != null) return found
            }
        }
        return null
    }
}
