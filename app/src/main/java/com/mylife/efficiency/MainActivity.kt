package com.mylife.efficiency

import android.os.Bundle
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
import com.mylife.efficiency.ui.navigation.EfficiencyNavHost
import com.mylife.efficiency.ui.navigation.FocusRoute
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as EfficiencyApplication).container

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
                }
            }
        }
    }
}
