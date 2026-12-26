package com.mylife.efficiency

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.mylife.efficiency.domain.model.ReminderKind
import com.mylife.efficiency.notification.AlertRef
import com.mylife.efficiency.notification.ReminderNotifications
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.navigation.*
import com.mylife.efficiency.ui.theme.EfficiencyTheme

/**
 * 唯一的 Activity。
 *
 * 关键点：
 * 1. `enableEdgeToEdge()` —— targetSdk 35+ 上系统本来就会强制全屏铺满，
 *    显式调用是为了拿到一致的 insets 行为（bug-001 的根因在此）。
 * 2. 真正的内缩由 [com.mylife.efficiency.ui.components.AppScaffold] 的 Scaffold 负责，
 *    页面不再自己猜状态栏高度。
 * 3. 主题状态从 [EfficiencyApplication] 的 AppContainer 读取，旋转屏幕不会丢。
 * 4. 阶段 7 起强调色与底部入口顺序也来自设置流：这两项都要影响"整棵视图树"
 *    （配色方案 + 底部栏），所以统一在顶层收一次，不放到页面里各自读。
 */
class MainActivity : ComponentActivity() {

    private val entry = mutableStateOf<Intent?>(null)
    private val container get() = (application as EfficiencyApplication).container
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) refreshAlarms()
        else Toast.makeText(this, "通知未开启，可在设置的「专注与提醒」中开启", Toast.LENGTH_LONG).show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        entry.value = intent
    }

    override fun onResume() {
        super.onResume()
        refreshAlarms()
    }

    private fun refreshAlarms() {
        lifecycleScope.launch {
            container.focusTimer.handle("refresh")
            container.reminderSync.refresh(force = true)
        }
    }

    private fun requestNotificationsWhenNeeded() {
        if (Build.VERSION.SDK_INT < 33 || ReminderNotifications.permitted(this)) return
        val prefs = getSharedPreferences("permissions", MODE_PRIVATE)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (prefs.getBoolean("notificationAsked", false)) return@repeatOnLifecycle
                combine(container.reminderSync.hasReminders, container.focusTimer.hasSession,
                    container.settingsRepository.settings) { reminders, session, settings ->
                    settings.remindersEnabled && (reminders || session)
                }.first { it }
                if (!ReminderNotifications.permitted(this@MainActivity)) {
                    prefs.edit().putBoolean("notificationAsked", true).apply()
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) entry.value = intent
        requestNotificationsWhenNeeded()

        setContent {
            val themeMode by container.themeController.mode.collectAsStateWithLifecycle()
            val accentKey by container.themeController.accentKey.collectAsStateWithLifecycle()
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings(),
            )

            val navController = rememberNavController()
            val current by navController.currentBackStackEntryAsState()
            val focus = current?.destination?.hasRoute(FocusRoute::class) == true
            EfficiencyTheme(themeMode = if (focus) ThemeMode.DARK else themeMode, accentKey = accentKey, immersive = focus) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background,
                ) {
                    EfficiencyNavHost(
                        navController = navController,
                        themeMode = themeMode,
                        onThemeModeChange = container.themeController::setMode,
                        onRequestCalendarFocus = container.calendarFocus::request,
                        accentKey = accentKey,
                        onAccentChange = container.themeController::setAccent,
                        tabOrder = settings.tabOrder,
                    )
                    val launch by entry
                    LaunchedEffect(launch) {
                        val incoming = launch ?: return@LaunchedEffect
                        entry.value = null
                        val route = incoming.destination() ?: return@LaunchedEffect
                        navController.navigate(route) {
                            launchSingleTop = true
                            if (route == HomeRoute) popUpTo<HomeRoute> { inclusive = true }
                        }
                    }
                }
            }
        }
    }
}

private fun Intent.destination(): Any? {
    if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    val path = when (action) {
        ReminderNotifications.NEW_TASK -> "new"
        ReminderNotifications.QUICK_FOCUS -> "focus"
        ReminderNotifications.OPEN -> data?.takeIf { it.scheme == "mylife" && it.host == "open" }
            ?.pathSegments?.joinToString("/") ?: return null
        else -> return null
    }
    return when (path) {
        "home" -> HomeRoute
        "new" -> TaskNewRoute()
        "focus" -> FocusRoute
        "settings" -> MoreRoute
        else -> {
            val ref = AlertRef.parse(path) ?: return null
            if (ref.kind != ReminderKind.ANNIVERSARY && ref.id <= 0) return null
            when (ref.kind) {
                ReminderKind.TASK -> TaskEditRoute(ref.id)
                ReminderKind.HABIT -> HabitDetailRoute(ref.id)
                ReminderKind.EVENT -> EventEditRoute(ref.id)
                ReminderKind.INTERVAL -> IntervalRoute
                ReminderKind.ANNIVERSARY -> AnniversariesRoute
            }
        }
    }
}
