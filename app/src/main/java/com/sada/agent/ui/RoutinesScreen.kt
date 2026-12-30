package com.sada.agent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sada.agent.routine.Routine
import com.sada.agent.routine.RoutineStep
import com.sada.agent.routine.RoutineStepType
import com.sada.agent.ui.theme.SadaColors

@Composable
fun RoutinesScreen(
    routines: List<Routine>,
    onRunRoutine: (Routine) -> Unit,
    onToggleRoutine: (String) -> Unit,
    onSaveRoutine: (Routine) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onResetDefaults: () -> Unit
) {
    var editingRoutine by remember { mutableStateOf<Routine?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = SadaColors.Background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingRoutine = null
                    showEditor = true
                },
                containerColor = SadaColors.Primary,
                contentColor = Color(0xFF042F2E)
            ) {
                Icon(Icons.Default.Add, contentDescription = "روتين جديد")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "الروتين والأوامر المخصصة",
                            color = SadaColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            "نفّذ عدة خطوات بجملة واحدة أوفلاين (مثل: وضع النوم، وضع السواقة)",
                            color = SadaColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = onResetDefaults) {
                        Icon(Icons.Default.Refresh, contentDescription = "استعادة الافتراضي", tint = SadaColors.TextSecondary)
                    }
                }
            }

            items(routines, key = { it.id }) { routine ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SadaColors.Surface),
                    border = BorderStroke(1.dp, SadaColors.Border),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Text(routine.iconEmoji, fontSize = 24.sp)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        routine.name,
                                        color = SadaColors.TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        "${routine.steps.size} خطوات • ${routine.triggerPhrases.take(2).joinToString(" / ")}",
                                        color = SadaColors.Primary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Switch(
                                checked = routine.enabled,
                                onCheckedChange = { onToggleRoutine(routine.id) },
                                colors = SwitchDefaults.colors(checkedThumbColor = SadaColors.Primary)
                            )
                        }

                        if (routine.description.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(routine.description, color = SadaColors.TextSecondary, fontSize = 12.sp)
                        }

                        Spacer(Modifier.height(10.dp))

                        // Step pills preview
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            routine.steps.forEachIndexed { idx, step ->
                                Surface(
                                    color = SadaColors.SurfaceHigh,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "${idx + 1}. ${step.type.labelAr}: ${step.value}",
                                        color = SadaColors.TextPrimary,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onRunRoutine(routine) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SadaColors.Primary,
                                    contentColor = Color(0xFF042F2E)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text("تشغيل الآن", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            IconButton(
                                onClick = {
                                    editingRoutine = routine
                                    showEditor = true
                                }
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = SadaColors.TextSecondary)
                            }
                            IconButton(onClick = { onDeleteRoutine(routine.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف", tint = SadaColors.Error.copy(0.85f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        RoutineEditorDialog(
            initial = editingRoutine,
            onDismiss = { showEditor = false },
            onSave = { routine ->
                onSaveRoutine(routine)
                showEditor = false
            }
        )
    }
}

@Composable
private fun RoutineEditorDialog(
    initial: Routine?,
    onDismiss: () -> Unit,
    onSave: (Routine) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var emoji by remember { mutableStateOf(initial?.iconEmoji ?: "⚡") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var triggersText by remember { mutableStateOf(initial?.triggerPhrases?.joinToString("، ") ?: "") }
    val steps = remember {
        mutableStateListOf<RoutineStep>().apply {
            if (initial != null && initial.steps.isNotEmpty()) addAll(initial.steps)
            else add(RoutineStep(RoutineStepType.SPEAK, "تم تنفيذ الروتين"))
        }
    }
    var stepMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SadaColors.Surface,
        title = {
            Text(
                if (initial == null) "إضافة روتين جديد" else "تعديل الروتين",
                color = SadaColors.TextPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(2) },
                        label = { Text("أيقونة") },
                        singleLine = true,
                        modifier = Modifier.width(74.dp)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("اسم الروتين") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = triggersText,
                    onValueChange = { triggersText = it },
                    label = { Text("جمل التشغيل (افصل بفاصلة)") },
                    placeholder = { Text("وضع الجيم، رايح اتمرن") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("وصف مختصر (اختياري)") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("الخطوات (${steps.size})", color = SadaColors.Primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)

                steps.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = step.value,
                            onValueChange = { steps[idx] = step.copy(value = it) },
                            label = { Text("${idx + 1}. ${step.type.labelAr}", fontSize = 11.sp) },
                            placeholder = { Text(step.type.hintAr, fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (steps.size > 1) {
                            IconButton(onClick = { steps.removeAt(idx) }) {
                                Icon(Icons.Default.Delete, contentDescription = "حذف الخطوة", tint = SadaColors.Error)
                            }
                        }
                    }
                }

                Column {
                    OutlinedButton(onClick = { stepMenuExpanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة خطوة")
                    }
                    DropdownMenu(
                        expanded = stepMenuExpanded,
                        onDismissRequest = { stepMenuExpanded = false }
                    ) {
                        RoutineStepType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.labelAr) },
                                onClick = {
                                    val defaultVal = when (type) {
                                        RoutineStepType.SET_BRIGHTNESS -> "50"
                                        RoutineStepType.SET_VOLUME -> "60"
                                        RoutineStepType.SET_DND, RoutineStepType.SET_FLASHLIGHT -> "on"
                                        RoutineStepType.SET_TIMER -> "25"
                                        RoutineStepType.OPEN_PANEL -> "wifi"
                                        RoutineStepType.MEDIA_CONTROL -> "play_pause"
                                        RoutineStepType.DELAY_MS -> "1"
                                        else -> ""
                                    }
                                    steps.add(RoutineStep(type, defaultVal))
                                    stepMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val triggers = triggersText
                        .split(',', '،', '\n')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .ifEmpty { listOf(name.trim().ifBlank { "روتين" }) }
                    onSave(
                        Routine(
                            id = initial?.id ?: "custom_${System.currentTimeMillis()}",
                            name = name.trim().ifBlank { "روتين مخصص" },
                            iconEmoji = emoji.ifBlank { "⚡" },
                            description = description.trim(),
                            triggerPhrases = triggers,
                            steps = steps.toList(),
                            enabled = initial?.enabled ?: true,
                            isBuiltIn = initial?.isBuiltIn ?: false
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SadaColors.Primary, contentColor = Color(0xFF042F2E))
            ) {
                Text("حفظ", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = SadaColors.TextSecondary) }
        }
    )
}
