package com.sada.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sada.agent.core.AppSettings
import com.sada.agent.core.VisionMode
import com.sada.agent.core.WakeEngineMode
import com.sada.agent.ui.theme.SadaColors
import com.sada.agent.wake.VoskModelState

@Composable
fun SettingsScreen(
    settings: AppSettings,
    voskModelState: VoskModelState,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onDownloadVoskModel: () -> Unit,
    onDeleteVoskModel: () -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SadaColors.Background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("الإعدادات", color = SadaColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }

        // Gemini API Section
        item {
            SectionCard("الذكاء الأونلاين (Gemini)") {
                OutlinedTextField(
                    value = settings.geminiApiKey,
                    onValueChange = { v -> onUpdateSettings { it.copy(geminiApiKey = v) } },
                    label = { Text("Gemini API Key (اختياري)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.geminiModel,
                    onValueChange = { v -> onUpdateSettings { it.copy(geminiModel = v) } },
                    label = { Text("اسم الموديل") },
                    placeholder = { Text(AppSettings.DEFAULT_GEMINI_MODEL) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "الأوامر الأوفلاين والروتين اليومي شغّالين فوراً بدون مفتاح.",
                    color = SadaColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
        }

        // Vision Section
        item {
            SectionCard("رؤية الشاشة بالصور (Gemini Vision)") {
                VisionMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateSettings { it.copy(visionMode = mode) } }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.visionMode == mode,
                            onClick = { onUpdateSettings { it.copy(visionMode = mode) } },
                            colors = RadioButtonDefaults.colors(selectedColor = SadaColors.Secondary)
                        )
                        Column {
                            Text(mode.titleAr, color = SadaColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(mode.subtitleAr, color = SadaColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "أقصى دقة للصورة: ${settings.visionMaxDimension}px • الجودة: ${settings.visionJpegQuality}%",
                    color = SadaColors.TextSecondary,
                    fontSize = 12.sp
                )
                Slider(
                    value = settings.visionJpegQuality.toFloat(),
                    onValueChange = { q -> onUpdateSettings { it.copy(visionJpegQuality = q.toInt()) } },
                    valueRange = 45f..90f,
                    colors = SliderDefaults.colors(thumbColor = SadaColors.Secondary, activeTrackColor = SadaColors.Secondary)
                )
            }
        }

        // Wake Word Engine Section
        item {
            SectionCard("محرك النداء الصوتي (Wake Word) والبطارية") {
                WakeEngineMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdateSettings { it.copy(wakeEngineMode = mode) } }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = settings.wakeEngineMode == mode,
                            onClick = { onUpdateSettings { it.copy(wakeEngineMode = mode) } },
                            colors = RadioButtonDefaults.colors(selectedColor = SadaColors.Primary)
                        )
                        Column {
                            Text(mode.titleAr, color = SadaColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(mode.subtitleAr, color = SadaColors.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = settings.wakeWordPhrases,
                    onValueChange = { v -> onUpdateSettings { it.copy(wakeWordPhrases = v) } },
                    label = { Text("جمل التنبيه (افصل بفاصلة)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(8.dp))
                Text(
                    "حساسية بوابة الصوت (VAD): ${settings.vadSensitivity}%",
                    color = SadaColors.TextSecondary,
                    fontSize = 12.sp
                )
                Slider(
                    value = settings.vadSensitivity.toFloat(),
                    onValueChange = { s -> onUpdateSettings { it.copy(vadSensitivity = s.toInt()) } },
                    valueRange = 15f..90f,
                    colors = SliderDefaults.colors(thumbColor = SadaColors.Primary, activeTrackColor = SadaColors.Primary)
                )

                Spacer(Modifier.height(8.dp))
                // Vosk Offline Model Status & Downloader
                Card(
                    colors = CardDefaults.cardColors(containerColor = SadaColors.SurfaceHigh),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "موديل Vosk العربي الأوفلاين (vosk-model-small-ar)",
                            color = SadaColors.TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                        when (voskModelState) {
                            VoskModelState.NotInstalled -> {
                                Text(
                                    "غير محمّل بعد. يمكنك استخدام وضع VAD الخفيف الآن، أو تحميل الموديل ليعمل Wake Word محلياً 100%.",
                                    color = SadaColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                                Button(
                                    onClick = onDownloadVoskModel,
                                    colors = ButtonDefaults.buttonColors(containerColor = SadaColors.Primary, contentColor = Color(0xFF042F2E)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("تحميل موديل Vosk العربي", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            is VoskModelState.Downloading -> {
                                Text("جاري التحميل... ${voskModelState.progressPercent}%", color = SadaColors.Primary, fontSize = 12.sp)
                                LinearProgressIndicator(
                                    progress = { voskModelState.progressPercent / 100f },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = SadaColors.Primary
                                )
                            }
                            VoskModelState.Extracting -> {
                                Text("جاري فك الضغط والتجهيز...", color = SadaColors.Primary, fontSize = 12.sp)
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SadaColors.Primary)
                            }
                            is VoskModelState.Ready -> {
                                Text(
                                    "✅ الموديل جاهز (${voskModelState.sizeMb} MB) — أوفلاين 100%",
                                    color = SadaColors.Success,
                                    fontSize = 12.sp
                                )
                                OutlinedButton(onClick = onDeleteVoskModel, modifier = Modifier.fillMaxWidth()) {
                                    Text("حذف الموديل لتوفير المساحة", color = SadaColors.Error, fontSize = 12.sp)
                                }
                            }
                            is VoskModelState.Error -> {
                                Text(voskModelState.message, color = SadaColors.Error, fontSize = 11.sp)
                                Button(onClick = onDownloadVoskModel, modifier = Modifier.fillMaxWidth()) {
                                    Text("إعادة المحاولة", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Voice / UX Section
        item {
            SectionCard("الصوت والتفاعل") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("نطق الردود بالصوت (TTS)", color = SadaColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("يقرأ صدى الردود ونتائج الأوامر بصوت عربي", color = SadaColors.TextSecondary, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = settings.ttsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(ttsEnabled = v) } },
                        colors = SwitchDefaults.colors(checkedThumbColor = SadaColors.Primary)
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SadaColors.Surface),
        border = BorderStroke(1.dp, SadaColors.Border),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = SadaColors.Primary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            content()
        }
    }
}
