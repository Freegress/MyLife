package com.mylife.efficiency.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.theme.EditorPalette
import com.mylife.efficiency.ui.theme.editorPalette
import com.mylife.efficiency.ui.theme.readableOn

/** 任务和习惯的编辑浮卡。每个入口提供自己的摘要、控件和保存逻辑。 */
@Composable
internal fun FloatingEditorCard(
    header: String,
    title: String,
    titleLabel: String,
    placeholder: String,
    subtitle: String,
    onTitle: (String) -> Unit,
    onSubtitle: () -> Unit,
    onNotes: () -> Unit,
    hasNotes: Boolean,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    onArchive: (() -> Unit)? = null,
    saving: Boolean = false,
    error: String? = null,
    actions: @Composable RowScope.(EditorPalette) -> Unit,
) {
    val palette = editorPalette()
    val focus = LocalFocusManager.current
    val shape = RoundedCornerShape(34.dp)
    Column(
        modifier.widthIn(max = 480.dp).fillMaxWidth().imePadding().padding(14.dp)
            .shadow(18.dp, shape).clip(shape)
            .background(Brush.linearGradient(listOf(palette.start, palette.end)))
            .border(1.dp, palette.glass, shape)
            .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 17.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(header, color = palette.content.copy(alpha = 0.90f), fontSize = 14.sp, modifier = Modifier.weight(1f))
            if (onArchive != null) {
                IconButton(onClick = onArchive) {
                    Icon(SoftIcons.Archive, stringResource(R.string.action_archive_habit), Modifier.size(21.dp), palette.content)
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(SoftIcons.Delete, stringResource(R.string.action_delete), Modifier.size(21.dp), palette.content)
                }
            }
            IconButton(onClick = onNotes) {
                Box(
                    Modifier.size(34.dp).background(if (hasNotes) palette.content else Color.Transparent, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(SoftIcons.Note, stringResource(R.string.task_card_note), Modifier.size(21.dp),
                        if (hasNotes) palette.start else palette.content)
                }
            }
        }
        val titleStyle = TextStyle(
            color = palette.content, fontSize = if (title.length > 9) 27.sp else 34.sp,
            lineHeight = 42.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.7).sp,
        )
        BasicTextField(
            value = title, onValueChange = onTitle,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = 49.dp)
                .semantics { contentDescription = titleLabel },
            textStyle = titleStyle, cursorBrush = SolidColor(palette.content), maxLines = 2,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (title.isEmpty()) {
                        Text(placeholder, style = titleStyle, color = palette.content)
                    }
                    field()
                }
            },
        )
        Text(
            subtitle,
            color = palette.content.copy(alpha = 0.94f), fontSize = 14.sp, lineHeight = 20.sp,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onSubtitle)
                .padding(horizontal = 6.dp, vertical = 5.dp),
        )
        if (error != null) Text(error, color = palette.content, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.padding(start = 6.dp))
        Spacer(Modifier.height(25.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            CompositionLocalProvider(LocalContentColor provides palette.content) { actions(palette) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 21.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardButton(stringResource(R.string.action_cancel), palette, false, !saving, onCancel)
            CardButton(stringResource(R.string.action_save), palette, true, !saving, onSave)
        }
    }
}

@Composable
internal fun RowScope.EditorAction(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    val content = LocalContentColor.current
    val fill by animateColorAsState(color, label = "Editor option")
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(25.dp)).clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(55.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(25.dp),
                if (fill.alpha < 0.6f) content else readableOn(fill))
        }
        Text(label, color = content, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun RowScope.CardButton(
    text: String, palette: EditorPalette, primary: Boolean, enabled: Boolean, onClick: () -> Unit,
) {
    Box(
        Modifier.weight(1f).height(48.dp).clip(CircleShape)
            .background(if (primary) palette.save else palette.cancel)
            .border(1.dp, Color.White.copy(alpha = if (primary) 0.34f else 0.19f), CircleShape)
            .clickable(role = Role.Button, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = palette.content, fontSize = 15.sp, fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal)
    }
}
