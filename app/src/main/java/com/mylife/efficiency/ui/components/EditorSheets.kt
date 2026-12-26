package com.mylife.efficiency.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mylife.efficiency.R
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.CategoryIconKeys
import com.mylife.efficiency.domain.model.CategoryPalette
import com.mylife.efficiency.ui.theme.LocalHighlight
import com.mylife.efficiency.ui.theme.readableOn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CardSheet(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val accent = LocalHighlight.current
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 22.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(34.dp, 4.dp)
                .background(MaterialTheme.colorScheme.outlineVariant, CircleShape))
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.Medium, fontSize = 21.sp, modifier = Modifier.weight(1f))
                Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = readableOn(accent))) {
                    Text(stringResource(R.string.action_confirm))
                }
            }
            content()
        }
    }
}


@Composable
internal fun EditorStyleSheet(
    categories: List<Category>,
    initialCategory: Long?,
    initialIcon: String?,
    initialColor: Long?,
    fallbackColor: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long?, String?, Long?) -> Unit,
) {
    var categoryId by rememberSaveable { mutableStateOf(initialCategory) }
    var iconKey by rememberSaveable { mutableStateOf(initialIcon) }
    var color by rememberSaveable { mutableStateOf(initialColor) }
    val category = categories.firstOrNull { it.id == categoryId }
    val currentColor = color ?: category?.colorArgb ?: fallbackColor
    val currentIcon = iconKey ?: category?.iconKey
    val reset = { iconKey = null; color = null }
    CardSheet(stringResource(R.string.task_field_category), onDismiss, { onConfirm(categoryId, iconKey, color) }) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            EditorChoice(stringResource(R.string.category_none), categoryId == null) { categoryId = null; reset() }
            categories.forEach { item ->
                EditorChoice(item.name, item.id == categoryId) {
                    if (item.id != categoryId) { categoryId = item.id; reset() }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.category_field_color), modifier = Modifier.weight(1f))
            TextButton(onClick = reset, enabled = iconKey != null || color != null) {
                Text(stringResource(R.string.task_card_reset))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val labels = androidx.compose.ui.res.stringArrayResource(R.array.task_colors)
            (listOf(DefaultTaskColor) + CategoryPalette.all).forEachIndexed { index, argb ->
                val active = currentColor == argb
                Box(Modifier.weight(1f).height(44.dp).semantics { selected = active; contentDescription = labels[index] }
                    .clickable(role = Role.RadioButton) { color = argb }, contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color(argb), CircleShape),
                        contentAlignment = Alignment.Center) {
                        if (active) Icon(SoftIcons.Check, null, Modifier.size(16.dp), tint = readableOn(Color(argb)))
                    }
                }
            }
        }
        Text(stringResource(R.string.category_field_icon), modifier = Modifier.padding(vertical = 10.dp))
        CategoryIconKeys.all.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val active = currentIcon == key
                    val tint = if (active) Color(currentColor) else MaterialTheme.colorScheme.surfaceVariant
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(CircleShape).background(tint)
                            .semantics { selected = active }.clickable(role = Role.RadioButton) { iconKey = key },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(CategoryIcons.of(key), key, Modifier.size(23.dp),
                            tint = readableOn(tint))
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditorChoice(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val accent = LocalHighlight.current
    Box(
        modifier.heightIn(min = 40.dp).clip(CircleShape)
            .background(if (active) accent else MaterialTheme.colorScheme.surfaceVariant)
            .semantics { selected = active }.clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 13.sp, color = if (active) readableOn(accent) else MaterialTheme.colorScheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun EditorNotesSheet(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf(initial) }
    CardSheet(stringResource(R.string.task_card_note), onDismiss, { onConfirm(text) }) {
        OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 7,
            placeholder = { Text(stringResource(R.string.task_field_description_hint)) },
            shape = RoundedCornerShape(20.dp))
    }
}
