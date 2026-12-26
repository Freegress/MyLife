package com.mylife.efficiency.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing

/**
 * 小圆圈问号：把原本铺在界面上的说明文字收起来，点开才看。
 *
 * 参考 HabitNow 的做法——每块功能旁边一枚弱化的 ? 图标，说明放进弹窗，
 * 避免页面上堆一大段灰字。文字要求由调用方从 strings 传入。
 */
@Composable
fun AppInfoHint(
    text: String,
    modifier: Modifier = Modifier,
    contentDescription: String = stringResource(R.string.info_hint_action),
) {
    var showDialog by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(Sizes.minTouchTarget)
            .clip(CircleShape)
            .clickable(role = Role.Button) { showDialog = true },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = SoftIcons.Help,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Sizes.infoHintIcon),
        )
    }
    if (showDialog) {
        AppInfoDialog(text = text, onDismiss = { showDialog = false })
    }
}

/** 只读的说明弹窗，也供"帮助"入口直接复用。 */
@Composable
fun AppInfoDialog(
    text: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = title?.let { { Text(text = it, style = MaterialTheme.typography.titleMedium) } },
        text = { Text(text = text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.info_dialog_confirm))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}

/** 一行"标签 + 问号"，用于设置项、开关项旁边。 */
@Composable
fun LabelWithInfo(
    label: String,
    hint: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        AppInfoHint(text = hint)
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun AppInfoHintPreview() {
    EfficiencyTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            AppInfoHint(text = "这里是一段说明文字。")
            LabelWithInfo(label = "提醒", hint = "到点会给你发一条通知。")
        }
    }
}
