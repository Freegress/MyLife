package com.mylife.efficiency.ui.screens.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.components.SoftIcons
import com.mylife.efficiency.domain.model.Category
import com.mylife.efficiency.domain.model.CategoryIconKeys
import com.mylife.efficiency.domain.model.CategoryPalette
import com.mylife.efficiency.domain.settings.ThemeMode
import com.mylife.efficiency.ui.AppViewModelFactory
import com.mylife.efficiency.ui.components.CategoryColorPicker
import com.mylife.efficiency.ui.components.CategoryIconPicker
import com.mylife.efficiency.ui.components.CategoryIcons
import com.mylife.efficiency.ui.components.ConfirmDialog
import com.mylife.efficiency.ui.components.EmptyState
import com.mylife.efficiency.ui.components.LoadingIndicator
import com.mylife.efficiency.ui.components.LocalSnackbarHost
import com.mylife.efficiency.ui.components.PrimaryButton
import com.mylife.efficiency.ui.components.showMessage
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Sizes
import com.mylife.efficiency.ui.theme.Spacing
import com.mylife.efficiency.ui.theme.readableOn
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * 分类管理：新建、改名、换图标换颜色、删除。
 *
 * 版式对齐参考 App 的 Categories 页：上面是"自定义分类"清单（行首 56dp 分类色方块），
 * 中间用分隔线切开一组"默认分类"的只读说明，底部常驻整宽主按钮。
 * 只读那组不是数据：本应用的分类没有"内置/自定义"字段，默认分类也是普通行，
 * 这里只承担"告诉用户还有一类不可编辑分类"的信息职责，不额外造领域字段。
 *
 * 删除不删任务：数据库外键是 ON DELETE SET NULL，界面在确认框里明确写出
 * "这 N 个任务会变成未分类"。任务计数来自实时查询，不是估算。
 */
@Composable
fun CategoryListScreen(
    modifier: Modifier = Modifier,
    viewModel: CategoryViewModel = viewModel(factory = AppViewModelFactory.factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editorTarget by remember { mutableStateOf<EditorTarget?>(null) }
    var pendingDelete by remember { mutableStateOf<Category?>(null) }
    val snackbarHost = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    CategoryListContent(
        state = state,
        onEdit = { category -> editorTarget = EditorTarget(category, category.colorArgb) },
        onDelete = { category -> pendingDelete = category },
        onCreate = {
            editorTarget = EditorTarget(
                category = null,
                color = viewModel.suggestedColor(state.categories),
            )
        },
        modifier = modifier,
    )

    editorTarget?.let { target ->
        CategoryEditorDialog(
            target = target,
            onDismiss = { editorTarget = null },
            onConfirm = { name, iconKey, color ->
                val existing = target.category
                if (existing == null) {
                    viewModel.create(name, iconKey, color)
                } else {
                    viewModel.update(existing, name, iconKey, color)
                }
                editorTarget = null
                val host = snackbarHost
                if (host != null) {
                    scope.launch {
                        host.showMessage(
                            context.getString(
                                if (existing == null) {
                                    R.string.category_toast_created
                                } else {
                                    R.string.category_toast_saved
                                },
                                name,
                            ),
                        )
                    }
                }
            },
        )
    }

    pendingDelete?.let { category ->
        val count = state.taskCounts[category.id] ?: 0
        ConfirmDialog(
            title = stringResource(R.string.category_delete_title),
            message = stringResource(R.string.category_delete_message, count),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                viewModel.delete(category)
                pendingDelete = null
                val host = snackbarHost
                if (host != null) {
                    scope.launch {
                        host.showMessage(
                            context.getString(R.string.category_toast_deleted, category.name),
                        )
                    }
                }
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

/**
 * 无状态的内容区，便于预览和复用：
 * 列表自己滚动，底部主按钮常驻（参考 App 的 "NEW CATEGORY" 不随列表滚走）。
 */
@Composable
private fun CategoryListContent(
    state: CategoryUiState,
    onEdit: (Category) -> Unit,
    onDelete: (Category) -> Unit,
    onCreate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                // LoadingIndicator 自带 xxl 内边距，这里不再叠一层。
                state.loading -> LoadingIndicator()

                state.categories.isEmpty() -> EmptyState(
                    icon = SoftIcons.Star,
                    title = stringResource(R.string.category_empty_title),
                    description = stringResource(R.string.category_empty_desc),
                    modifier = Modifier.align(Alignment.Center),
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = Spacing.xl),
                ) {
                    item(key = "custom_header") {
                        CategorySectionHeader(count = state.categories.size)
                    }

                    itemsIndexed(
                        items = state.categories,
                        key = { _, category -> category.id },
                    ) { index, category ->
                        CategoryRowItem(
                            category = category,
                            taskCount = state.taskCounts[category.id] ?: 0,
                            onEdit = { onEdit(category) },
                            onDelete = { onDelete(category) },
                        )
                        // 分隔线只落在条目之间：最后一条下面不留半条，也不与下一组的分隔线叠成 2px。
                        if (index != state.categories.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = Spacing.screenHorizontal),
                                color = MaterialTheme.colorScheme.outlineVariant,
                            )
                        }
                    }

                    item(key = "default_header") {
                        DefaultCategoriesSection()
                    }
                }
            }
        }

        PrimaryButton(
            text = stringResource(R.string.action_create_category),
            onClick = onCreate,
            modifier = Modifier.padding(
                start = Spacing.screenHorizontal,
                end = Spacing.screenHorizontal,
                top = Spacing.lg,
                bottom = Spacing.lg,
            ),
        )
    }
}

/** 分组标题：左侧"自定义分类"，右侧"N 个可用"。 */
@Composable
private fun CategorySectionHeader(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenHorizontal)
            .padding(top = Spacing.xl, bottom = Spacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.category_section_custom),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.category_section_custom_count, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * 单个分类行：56dp 圆角方块（分类色）+ 两行文字 + 行尾删除。
 *
 * 图标色用主题的 readableOn 从分类色亮度里挑黑/白：分类色是数据（浅黄到深蓝都有），
 * 写死白色会在浅色分类上糊掉，而 MaterialTheme.colorScheme.onPrimary 只对主色成立。
 */
@Composable
private fun CategoryRowItem(
    category: Category,
    taskCount: Int,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val blockColor = Color(category.colorArgb)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(Sizes.categoryRowHeight)
            .clickable(onClick = onEdit)
            .padding(horizontal = Spacing.screenHorizontal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(Sizes.categoryIconBlock)
                .background(color = blockColor, shape = MaterialTheme.shapes.medium),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CategoryIcons.of(category.iconKey),
                contentDescription = null,
                modifier = Modifier.size(CategoryIconGlyphSize),
                tint = readableOn(blockColor),
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = Spacing.md),
        ) {
            Text(
                text = category.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.category_entry_count, taskCount),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 删除留在行尾：本应用没有二级编辑页，若把删除埋进强按手势，
        // 现有"随手删掉误建分类"的路径会消失。行尾按钮可发现性更好。
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = SoftIcons.Delete,
                contentDescription = stringResource(R.string.action_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 只读的分组说明：与上面的自定义分类用一条分隔线切开。 */
@Composable
private fun DefaultCategoriesSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.screenHorizontal)
            .padding(top = Spacing.xl),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = stringResource(R.string.category_section_default),
            modifier = Modifier.padding(top = Spacing.lg),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = stringResource(R.string.category_section_default_hint),
            modifier = Modifier.padding(top = Spacing.xxs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 打开编辑器时携带的初始值：编辑已有分类，或新建并预设一个未使用的颜色。 */
private data class EditorTarget(
    val category: Category?,
    val color: Long,
)

/**
 * 图标块里图标的边长（Dimens 暂无 24dp 图标刻度，Material 默认图标也是 24dp，
 * 这里显式写出来是为了不让"图标块变大、图标也跟着乱变"）。
 */
private val CategoryIconGlyphSize: Dp = 24.dp

@Composable
private fun CategoryEditorDialog(
    target: EditorTarget,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long) -> Unit,
) {
    var name by remember { mutableStateOf(target.category?.name.orEmpty()) }
    var iconKey by remember { mutableStateOf(target.category?.iconKey ?: CategoryIconKeys.fallback) }
    var color by remember { mutableStateOf(target.color) }
    var error by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (target.category == null) R.string.category_new else R.string.category_edit,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = false
                    },
                    label = { Text(stringResource(R.string.category_field_name)) },
                    isError = error,
                    supportingText = if (error) {
                        { Text(stringResource(R.string.category_error_name)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                )

                Text(
                    text = stringResource(R.string.category_field_icon),
                    modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CategoryIconPicker(selected = iconKey, color = color, onSelect = { iconKey = it })

                Text(
                    text = stringResource(R.string.category_field_color),
                    modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CategoryColorPicker(selected = color, onSelect = { color = it })
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isBlank()) {
                        error = true
                    } else {
                        onConfirm(name, iconKey, color)
                    }
                },
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    )
}

@Preview(showBackground = true, widthDp = 393, heightDp = 823)
@Composable
private fun CategoryListPreview() {
    val sample = remember {
        listOf(
            Category(
                id = 1,
                name = "工作",
                iconKey = CategoryIconKeys.BUILD,
                colorArgb = CategoryPalette.MINT,
                sortOrder = 0,
                createdAt = Instant.EPOCH,
            ),
            Category(
                id = 2,
                name = "生活",
                iconKey = CategoryIconKeys.HOME,
                colorArgb = CategoryPalette.BLUE,
                sortOrder = 1,
                createdAt = Instant.EPOCH,
            ),
            Category(
                id = 3,
                name = "学习",
                iconKey = CategoryIconKeys.STAR,
                colorArgb = CategoryPalette.AMBER,
                sortOrder = 2,
                createdAt = Instant.EPOCH,
            ),
        )
    }
    EfficiencyTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CategoryListContent(
                state = CategoryUiState(
                    categories = sample,
                    taskCounts = mapOf(1L to 2, 2L to 0, 3L to 5),
                    loading = false,
                ),
                onEdit = {},
                onDelete = {},
                onCreate = {},
            )
        }
    }
}
