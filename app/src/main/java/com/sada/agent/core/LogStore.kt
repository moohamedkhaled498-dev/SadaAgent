package com.sada.agent.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class LogStore(private val maxEntries: Int = 80) {
    private val _entries = MutableStateFlow<List<LogEntry>>(
        listOf(
            LogEntry(
                source = LogSource.SYSTEM,
                title = "مرحباً بك في صدى v2",
                detail = "الأوامر الأوفلاين والروتين اليومي شغّالين فوراً بدون مفتاح API. أضف Gemini Key للذكاء الأونلاين ورؤية الشاشة."
            )
        )
    )
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun add(
        source: LogSource,
        title: String,
        detail: String = "",
        success: Boolean = true,
        usedVision: Boolean = false
    ) {
        val entry = LogEntry(
            source = source,
            title = title,
            detail = detail,
            success = success,
            usedVision = usedVision
        )
        _entries.value = (listOf(entry) + _entries.value).take(maxEntries)
    }

    fun clear() {
        _entries.value = emptyList()
    }
}
