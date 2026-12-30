package com.sada.agent

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.sada.agent.core.AppSettings
import com.sada.agent.service.SadaAccessibilityService
import com.sada.agent.service.WakeWordService
import com.sada.agent.ui.HomeScreen
import com.sada.agent.ui.PermissionItem
import com.sada.agent.ui.PermissionsScreen
import com.sada.agent.ui.RoutinesScreen
import com.sada.agent.ui.SettingsScreen
import com.sada.agent.ui.theme.SadaColors
import com.sada.agent.ui.theme.SadaTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val app: SadaApplication
        get() = application as SadaApplication

    private var isBusy by mutableStateOf(false)
    private var isListening by mutableStateOf(false)
    private var permissionRefreshTick by mutableIntStateOf(0)

    private val speechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            executeCommand(spoken)
        }
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefreshTick++
        if (!granted) {
            Toast.makeText(this, "صلاحية الميكروفون مطلوبة للأوامر الصوتية", Toast.LENGTH_SHORT).show()
        }
    }

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permissionRefreshTick++
    }

    override fun onResume() {
        super.onResume()
        permissionRefreshTick++
        app.voskModelManager.checkInstalled()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            SadaTheme {
                var selectedTab by remember { mutableIntStateOf(0) }
                val settings by app.settingsStore.settings.collectAsState()
                val logs by app.logStore.entries.collectAsState()
                val routines by app.routineStore.routines.collectAsState()
                val accessibilityConnected by SadaAccessibilityService.isConnected.collectAsState()
                val wakeStats by WakeWordService.stats.collectAsState()
                val voskState by app.voskModelManager.state.collectAsState()

                // Touch tick to re-evaluate runtime permission flags on resume
                @Suppress("UNUSED_EXPRESSION")
                permissionRefreshTick

                val permissions = buildPermissionItems(accessibilityConnected)

                Scaffold(
                    containerColor = SadaColors.Background,
                    bottomBar = {
                        NavigationBar(containerColor = SadaColors.Surface) {
                            val navColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color(0xFF042F2E),
                                selectedTextColor = SadaColors.Primary,
                                indicatorColor = SadaColors.Primary,
                                unselectedIconColor = SadaColors.TextSecondary,
                                unselectedTextColor = SadaColors.TextSecondary
                            )
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Default.Home, contentDescription = "الرئيسية") },
                                label = { Text("الرئيسية", fontSize = 11.sp) },
                                colors = navColors
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "الروتين") },
                                label = { Text("الروتين", fontSize = 11.sp) },
                                colors = navColors
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Default.CheckCircle, contentDescription = "الصلاحيات") },
                                label = { Text("الصلاحيات", fontSize = 11.sp) },
                                colors = navColors
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Default.Settings, contentDescription = "الإعدادات") },
                                label = { Text("الإعدادات", fontSize = 11.sp) },
                                colors = navColors
                            )
                        }
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                settings = settings,
                                accessibilityConnected = accessibilityConnected,
                                wakeStats = wakeStats,
                                logs = logs,
                                routines = routines,
                                isBusy = isBusy,
                                isListening = isListening,
                                onMicClick = { launchVoicePrompt() },
                                onSubmitCommand = { executeCommand(it) },
                                onToggleWakeService = { toggleWakeService(wakeStats.running) },
                                onInspectVision = { inspectScreenWithVision() },
                                onRunRoutine = { routine ->
                                    lifecycleScope.launch {
                                        isBusy = true
                                        app.orchestrator.runRoutine(routine)
                                        isBusy = false
                                    }
                                },
                                onClearLogs = { app.logStore.clear() }
                            )
                            1 -> RoutinesScreen(
                                routines = routines,
                                onRunRoutine = { routine ->
                                    lifecycleScope.launch {
                                        isBusy = true
                                        val res = app.orchestrator.runRoutine(routine)
                                        isBusy = false
                                        Toast.makeText(this@MainActivity, res.message, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onToggleRoutine = { app.routineStore.toggleEnabled(it) },
                                onSaveRoutine = { app.routineStore.upsert(it) },
                                onDeleteRoutine = { app.routineStore.delete(it) },
                                onResetDefaults = { app.routineStore.resetDefaults() }
                            )
                            2 -> PermissionsScreen(items = permissions)
                            3 -> SettingsScreen(
                                settings = settings,
                                voskModelState = voskState,
                                onUpdateSettings = { transform -> app.settingsStore.update(transform) },
                                onDownloadVoskModel = {
                                    lifecycleScope.launch {
                                        app.voskModelManager.downloadArabicModel(AppSettings.DEFAULT_VOSK_MODEL_URL)
                                    }
                                },
                                onDeleteVoskModel = { app.voskModelManager.deleteModel() }
                            )
                        }
                    }
                }
            }
        }
    }

    private fun executeCommand(cmd: String) {
        lifecycleScope.launch {
            isBusy = true
            app.orchestrator.handleCommand(cmd)
            isBusy = false
        }
    }

    private fun inspectScreenWithVision() {
        lifecycleScope.launch {
            isBusy = true
            val res = app.orchestrator.runVisionInspection()
            isBusy = false
            Toast.makeText(this@MainActivity, res.message, Toast.LENGTH_LONG).show()
        }
    }

    private fun launchVoicePrompt() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "قول أمرك لمساعد صدى...")
        }
        try {
            isListening = true
            speechLauncher.launch(intent)
        } catch (_: Exception) {
            isListening = false
            Toast.makeText(this, "خدمة التعرف الصوتي غير متوفرة على جهازك", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleWakeService(running: Boolean) {
        if (running) {
            WakeWordService.stop(this)
            return
        }
        val micOk = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!micOk) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        WakeWordService.start(this)
    }

    private fun buildPermissionItems(accessibilityConnected: Boolean): List<PermissionItem> {
        val micGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        val writeSettingsGranted = Settings.System.canWrite(this)
        val nm = getSystemService(NotificationManager::class.java)
        val dndGranted = nm.isNotificationPolicyAccessGranted
        val pm = getSystemService(PowerManager::class.java)
        val batteryExempt = pm.isIgnoringBatteryOptimizations(packageName)

        return listOf(
            PermissionItem(
                id = "accessibility",
                title = "إمكانية الوصول (Accessibility)",
                description = "قراءة عناصر الشاشة والضغط والتمرير والتقاط لقطة شاشة لـ Vision.",
                granted = accessibilityConnected,
                requiredFor = "التحكم بالتطبيقات + Vision",
                onGrant = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            ),
            PermissionItem(
                id = "mic",
                title = "الميكروفون",
                description = "استقبال الأوامر الصوتية وتشغيل محرك النداء الصوتي الخفيف.",
                granted = micGranted,
                requiredFor = "الأوامر الصوتية + Wake Word",
                onGrant = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
            ),
            PermissionItem(
                id = "notifications",
                title = "الإشعارات",
                description = "إظهار إشعار خفيف أثناء عمل خدمة النداء الصوتي في الخلفية.",
                granted = notifGranted,
                requiredFor = "خدمة الخلفية",
                onGrant = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            ),
            PermissionItem(
                id = "dnd",
                title = "عدم الإزعاج (DND)",
                description = "تفعيل وإيقاف وضع عدم الإزعاج تلقائياً في روتين النوم والتركيز.",
                granted = dndGranted,
                requiredFor = "وضع النوم والتركيز",
                onGrant = { startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }
            ),
            PermissionItem(
                id = "write_settings",
                title = "تعديل إعدادات النظام",
                description = "تغيير سطوع الشاشة تلقائياً بالأوامر والروتين.",
                granted = writeSettingsGranted,
                requiredFor = "السطوع + الروتين اليومي",
                onGrant = {
                    startActivity(
                        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))
                    )
                }
            ),
            PermissionItem(
                id = "battery",
                title = "استثناء من توفير البطارية",
                description = "يمنع النظام من إيقاف خدمة النداء الصوتي (VAD/Vosk) تلقائياً.",
                granted = batteryExempt,
                requiredFor = "استقرار Wake Word",
                onGrant = {
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
                    )
                }
            )
        )
    }
}
