package com.sada.agent.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sada.agent.core.AppSettings
import com.sada.agent.core.LogEntry
import com.sada.agent.core.LogSource
import com.sada.agent.routine.Routine
import com.sada.agent.service.WakeServiceStats
import com.sada.agent.ui.theme.SadaColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    settings: AppSettings,
    accessibilityConnected: Boolean,
    wakeStats: WakeServiceStats,
    logs: List<LogEntry>,
    routines: List<Routine>,
    isBusy: Boolean,
    isListening: Boolean,
    onMicClick: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onToggleWakeService: () -> Unit,
    onInspectVision: () -> Unit,
    onRunRoutine: (Routine) -> Unit,
    onClearLogs: () -> Unit
) {
    var commandText by remember { mutableStateOf("") }
    val pulse = rememberInfiniteTransition(label = "micPulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening || wakeStats.running) 1.07f else 1f,
        animationSpec = infiniteRepeatable(tween(950), RepeatMode.Reverse),
        label = "pulseScale"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SadaColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Status Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SadaColors.Surface),
                border = BorderStroke(1.dp, SadaColors.Border),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "مساعد صدى",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = SadaColors.TextPrimary
                            )
                            Text(
                                if (settings.geminiApiKey.isNotBlank()) "أوفلاين + Gemini Vision جاهز" else "وضع الأوفلاين والروتين جاهز",
                                color = SadaColors.Primary,
                                fontSize = 13.sp
                            )
                        }
                        Surface(
                            color = if (accessibilityConnected) SadaColors.Success.copy(0.16f) else SadaColors.Warning.copy(0.16f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                if (accessibilityConnected) "التحكم نشط" else "فعّل الوصول",
                                color = if (accessibilityConnected) SadaColors.Success else SadaColors.Warning,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Wake Word status row + battery-saving readout
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SadaColors.SurfaceHigh)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "النداء الصوتي: ${wakeStats.activeEngineLabel}",
                                color = SadaColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            val detail = if (wakeStats.running && wakeStats.totalFramesChecked > 0) {
                                "توفير بطارية: تجاهل ${wakeStats.savedPercent}% من الهدوء • مرات التفعيل: ${wakeStats.wakeTriggers}"
                            } else wakeStats.statusText
                            Text(detail, color = SadaColors.TextSecondary, fontSize = 11.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = onToggleWakeService,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (wakeStats.running) SadaColors.Error.copy(0.85f) else SadaColors.Primary,
                                contentColor = if (wakeStats.running) Color.White else Color(0xFF042F2E)
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (wakeStats.running) "إيقاف" else "تشغيل", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Big Mic Orb + Vision Action
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = SadaColors.Surface),
                border = BorderStroke(1.dp, SadaColors.Border),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(116.dp)
                            .scale(scale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = if (isListening) listOf(SadaColors.Secondary, SadaColors.PrimaryDark)
                                    else listOf(SadaColors.Primary.copy(0.95f), SadaColors.PrimaryDark)
                                )
                            )
                            .clickable(enabled = !isBusy) { onMicClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = Color(0xFF042F2E),
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(38.dp)
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (isListening) "●" else "🎙", fontSize = 30.sp, color = Color(0xFF042F2E))
                                Text(
                                    if (isListening) "بيسمع..." else "اتكلم",
                                    color = Color(0xFF042F2E),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    OutlinedButton(
                        onClick = onInspectVision,
                        enabled = !isBusy,
                        border = BorderStroke(1.dp, SadaColors.Secondary.copy(0.6f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("👁️ حلّل الشاشة بالصورة (Vision)", color = SadaColors.Secondary, fontSize = 13.sp)
                    }

                    Spacer(Modifier.height(14.dp))

                    // Text Command Input
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = commandText,
                            onValueChange = { commandText = it },
                            placeholder = { Text("اكتب أمر… مثلاً: وضع النوم أو افتح واتساب", fontSize = 13.sp) },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = SadaColors.Primary,
                                unfocusedBorderColor = SadaColors.Border,
                                focusedContainerColor = SadaColors.SurfaceHigh,
                                unfocusedContainerColor = SadaColors.SurfaceHigh,
                                focusedTextColor = SadaColors.TextPrimary,
                                unfocusedTextColor = SadaColors.TextPrimary
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                val cmd = commandText.trim()
                                if (cmd.isNotEmpty()) {
                                    onSubmitCommand(cmd)
                                    commandText = ""
                                }
                            },
                            enabled = !isBusy && commandText.isNotBlank(),
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SadaColors.Primary)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "إرسال", tint = Color(0xFF042F2E))
                        }
                    }
                }
            }
        }

        // Quick Actions / Routine Chips
        item {
            Text(
                "أوامر وروتين سريع",
                color = SadaColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                routines.filter { it.enabled }.take(4).forEach { routine ->
                    AssistChip(
                        onClick = { onRunRoutine(routine) },
                        label = { Text("${routine.iconEmoji} ${routine.name}", fontSize = 12.sp) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = SadaColors.SurfaceHigh,
                            labelColor = SadaColors.TextPrimary
                        ),
                        border = BorderStroke(1.dp, SadaColors.Border)
                    )
                }
                listOf("شغل الكشاف", "اطفي الكشاف", "البطارية كام", "الساعة كام").forEach { quick ->
                    AssistChip(
                        onClick = { onSubmitCommand(quick) },
                        label = { Text(quick, fontSize = 12.sp) },
                        leadingIcon = {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = SadaColors.Primary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = SadaColors.Surface,
                            labelColor = SadaColors.TextPrimary
                        ),
                        border = BorderStroke(1.dp, SadaColors.Border)
                    )
                }
            }
        }

        // Execution Log Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "سجل التنفيذ",
                    color = SadaColors.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                if (logs.isNotEmpty()) {
                    TextButton(onClick = onClearLogs) {
                        Icon(Icons.Default.Clear, contentDescription = null, modifier = Modifier.size(16.dp), tint = SadaColors.TextSecondary)
                        Spacer(Modifier.width(4.dp))
                        Text("مسح", color = SadaColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }
        }

        items(logs, key = { it.id }) { entry ->
            LogItemCard(entry)
        }
    }
}

@Composable
private fun LogItemCard(entry: LogEntry) {
    val timeStr = remember(entry.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(entry.timestampMs))
    }
    val badgeColor = when (entry.source) {
        LogSource.GEMINI_VISION -> SadaColors.Secondary
        LogSource.GEMINI -> Color(0xFFA78BFA)
        LogSource.ROUTINE -> SadaColors.Warning
        LogSource.WAKE -> SadaColors.Primary
        LogSource.OFFLINE -> SadaColors.Success
        LogSource.SYSTEM -> SadaColors.TextSecondary
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = SadaColors.Surface),
        border = BorderStroke(1.dp, if (entry.success) SadaColors.Border else SadaColors.Error.copy(0.45f)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(color = badgeColor.copy(0.18f), shape = RoundedCornerShape(6.dp)) {
                        Text(
                            if (entry.usedVision) "👁 ${entry.source.labelAr}" else entry.source.labelAr,
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        entry.title,
                        color = SadaColors.TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
                Text(timeStr, color = SadaColors.TextSecondary, fontSize = 10.sp)
            }
            if (entry.detail.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    entry.detail,
                    color = if (entry.success) SadaColors.TextSecondary else SadaColors.Error,
                    fontSize = 12.sp
                )
            }
        }
    }
}
