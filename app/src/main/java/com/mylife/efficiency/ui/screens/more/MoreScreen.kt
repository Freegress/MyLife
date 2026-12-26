package com.mylife.efficiency.ui.screens.more

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.AppSettings
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.notification.ReminderNotifications
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.AppInfoHint
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.MinutePickerSheet
import com.mylife.efficiency.ui.components.SectionHeader
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.navigation.TabDestination
import com.mylife.efficiency.ui.screens.calendar.CalendarView
import com.mylife.efficiency.ui.screens.home.HomeModules
import com.mylife.efficiency.ui.theme.AccentPalette
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Spacing
import kotlinx.coroutines.launch

/**
 * 更多页 = 设置总入口。
 *
 * 阶段 7 把原来只有"外观 + 数据 + 关于"的页面扩成四块：
 * 外观（深浅 + 强调色）、日历默认视图、专注与提醒、布局（首页模块 / 底部入口）。
 *
 * 外观（深浅 + 强调色）已经挪到"自定义"页（[onOpenCustomize]），
 * 换主题要重绘整棵树，所以主题仍由 MainActivity 顶层持有。
 */
@Composable
fun MoreScreen(
    onOpenCustomize: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenTab: (TabDestination) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MoreViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val defaultCalendarView by viewModel.defaultCalendarView.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "—"
    }

    // 通知权限是系统状态，可能在设置里被改掉，回到前台要重新读一次。
    var canNotify by remember { mutableStateOf(ReminderNotifications.canNotify(context)) }
    LifecycleResumeEffect(Unit) {
        canNotify = ReminderNotifications.canNotify(context)
        onPauseOrDispose { }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        canNotify = granted && ReminderNotifications.canNotify(context)
    }

    val visibleTabs = TabDestination.visibleTabs(settings.tabOrder)
    val hiddenTabs = TabDestination.hiddenTabs(settings.tabOrder)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.screenHorizontal),
    ) {
        SectionHeader(
            title = stringResource(R.string.more_appearance),
            hint = stringResource(R.string.more_appearance_hint),
        )
        // 外观（深浅 + 强调色）统一收到"自定义"页，这里只留跳转，
        // 免得两个页面各有一套同样的控件、改一个忘一个。
        NavigationRow(
            label = stringResource(R.string.drawer_customize),
            onClick = onOpenCustomize,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SectionHeader(
            title = stringResource(R.string.more_calendar),
            hint = stringResource(R.string.more_calendar_hint),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            CalendarView.entries.forEach { view ->
                ThemeOption(
                    label = stringResource(view.moreLabelRes()),
                    selected = defaultCalendarView == view,
                    onClick = { viewModel.setDefaultCalendarView(view) },
                )
            }
        }

        SectionHeader(
            title = stringResource(R.string.more_focus_reminders),
            hint = stringResource(R.string.more_focus_reminders_hint),
        )
        DurationRow(
            label = stringResource(R.string.more_focus_minutes),
            value = settings.focusMinutes,
            limits = AppSettings.MIN_FOCUS_MINUTES..AppSettings.MAX_FOCUS_MINUTES,
            onChange = viewModel::setFocusMinutes,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        DurationRow(
            label = stringResource(R.string.more_break_minutes),
            value = settings.breakMinutes,
            limits = AppSettings.MIN_BREAK_MINUTES..AppSettings.MAX_BREAK_MINUTES,
            onChange = viewModel::setBreakMinutes,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        ToggleRow(
            label = stringResource(R.string.more_reminders_enabled),
            hint = stringResource(R.string.more_reminders_hint),
            checked = settings.remindersEnabled,
            onCheckedChange = viewModel::setRemindersEnabled,
        )
        if (settings.remindersEnabled) {
            ToggleRow(
                label = stringResource(R.string.more_reminder_tasks),
                hint = null,
                checked = settings.taskRemindersEnabled,
                onCheckedChange = viewModel::setTaskRemindersEnabled,
            )
            ToggleRow(
                label = stringResource(R.string.more_reminder_events),
                hint = null,
                checked = settings.eventRemindersEnabled,
                onCheckedChange = viewModel::setEventRemindersEnabled,
            )
            ToggleRow(
                label = stringResource(R.string.more_reminder_habits),
                hint = null,
                checked = settings.habitRemindersEnabled,
                onCheckedChange = viewModel::setHabitRemindersEnabled,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.more_notification_permission),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        if (canNotify) R.string.more_permission_granted else R.string.more_permission_missing,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!canNotify) {
                TextButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_open_permission))
                }
            }
        }

        SectionHeader(
            title = stringResource(R.string.more_layout),
            hint = stringResource(R.string.more_layout_hint),
        )
        // 首页在阶段 8 重写成"今天"的统一时间流，不再按模块分区，
        // 所以这里不再提供"首页模块"开关——留着会是点了没反应的死设置。
        Text(
            text = stringResource(R.string.more_nav_tabs),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.md),
        )
        // 只列底栏入口：日历/更多已经不在底栏（改到抽屉里），列出来会让开关失去意义。
        TabDestination.bottomBarTabs.forEach { tab ->
            val isAlwaysVisible = tab == TabDestination.alwaysVisible
            ReorderRow(
                label = stringResource(tab.labelRes),
                checked = isAlwaysVisible || tab in visibleTabs,
                onCheckedChange = { checked -> viewModel.setTabVisible(tab, checked) },
                onMoveUp = { viewModel.moveTab(tab, -1) },
                onMoveDown = { viewModel.moveTab(tab, 1) },
                moveEnabled = !isAlwaysVisible && tab in visibleTabs,
                alwaysOn = isAlwaysVisible,
            )
        }
        Spacer(Modifier.height(Spacing.sm))
        TextButton(
            onClick = {
                viewModel.resetLayout()
                scope.launch { snackbarHost?.showMessage(context.getString(R.string.more_reset_toast)) }
            },
        ) {
            Text(stringResource(R.string.action_reset_layout))
        }

        SectionHeader(title = stringResource(R.string.more_tools))
        NavigationRow(
            label = stringResource(R.string.more_goals),
            onClick = onOpenGoals,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        NavigationRow(
            label = stringResource(R.string.more_stats),
            onClick = onOpenStats,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        // 被隐藏的一级入口在这里保留一行文字入口，保证功能不会因为隐藏而失联。
        hiddenTabs.forEach { tab ->
            NavigationRow(
                label = stringResource(R.string.more_hidden_tab_entry, stringResource(tab.labelRes)),
                onClick = { onOpenTab(tab) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        SectionHeader(title = stringResource(R.string.more_data))
        NavigationRow(
            label = stringResource(R.string.action_manage_categories),
            onClick = onOpenCategories,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        SectionHeader(title = stringResource(R.string.more_about))
        InfoRow(label = stringResource(R.string.more_version), value = versionName)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        InfoRow(label = stringResource(R.string.more_stage), value = stringResource(R.string.more_stage_value))
        Spacer(modifier = Modifier.height(Spacing.xl))

        Text(
            text = stringResource(R.string.more_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(Spacing.xxl))
    }
}

@Composable
private fun DurationRow(
    label: String,
    value: Int,
    limits: IntRange,
    onChange: (Int) -> Unit,
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().clickable { editing = true }.padding(vertical = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.more_minutes_value, value), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Icon(SoftIcons.Next, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (editing) {
        MinutePickerSheet(
            title = label, initial = value, limits = limits, asTimer = true,
            onDismiss = { editing = false },
            onConfirm = {
                editing = false
                onChange(it)
            },
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    hint: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (hint != null) {
                AppInfoHint(text = hint)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ReorderRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    moveEnabled: Boolean,
    alwaysOn: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = if (alwaysOn) null else onCheckedChange,
            enabled = !alwaysOn,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (alwaysOn) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f),
        )
        if (moveEnabled) {
            TextButton(onClick = onMoveUp) { Text(stringResource(R.string.action_move_up)) }
            TextButton(onClick = onMoveDown) { Text(stringResource(R.string.action_move_down)) }
        }
    }
}

@Composable
private fun ThemeOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, style = MaterialTheme.typography.labelLarge) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    )
}

/** 可点击的跳转行：右侧是箭头，整行可点。 */
@Composable
private fun NavigationRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Icon(
            imageVector = SoftIcons.Next,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "更多 · 深色", showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun MoreScreenDarkPreview() {
    EfficiencyTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            MoreScreen(
                onOpenCustomize = {},
                onOpenCategories = {},
                onOpenGoals = {},
                onOpenStats = {},
                onOpenTab = {},
            )
        }
    }
}

@Preview(name = "更多 · 浅色", showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun MoreScreenLightPreview() {
    EfficiencyTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            MoreScreen(
                onOpenCustomize = {},
                onOpenCategories = {},
                onOpenGoals = {},
                onOpenStats = {},
                onOpenTab = {},
            )
        }
    }
}

private fun CalendarView.moreLabelRes(): Int = when (this) {
    CalendarView.DAY -> R.string.calendar_view_day
    CalendarView.WEEK -> R.string.calendar_view_week
    CalendarView.MONTH -> R.string.calendar_view_month
}
