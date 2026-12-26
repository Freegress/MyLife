package com.mylife.efficiency.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Spacing

/**
 * 分组标题。页面里所有"一块内容"的开头都应该用它，
 * 保证标题字号、上下间距在全应用一致。
 *
 * @param actionLabel 右侧的可选操作文案，如"全部"、"管理"。
 * @param hint 非空时在标题右侧渲染"小圆圈问号"，说明文字收进弹窗而不是铺在页面上。
 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onBackground,
    hint: String? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing.lg, bottom = Spacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                )
                if (hint != null) {
                    AppInfoHint(text = hint, modifier = Modifier.padding(start = Spacing.xxs))
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SectionHeaderPreview() {
    EfficiencyTheme {
        Column(modifier = Modifier.padding(Spacing.lg)) {
            SectionHeader(title = "今日概览")
            SectionHeader(title = "最近的任务", subtitle = "共 0 条", actionLabel = "全部", onActionClick = {})
        }
    }
}
