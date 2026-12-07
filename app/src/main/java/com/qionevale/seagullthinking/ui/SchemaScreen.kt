@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qionevale.seagullthinking.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qionevale.seagullthinking.data.AnalysisSchema
import com.qionevale.seagullthinking.data.DimField
import com.qionevale.seagullthinking.data.Dimension

/**
 * 「设置 → 分析维度」。
 *
 * 默认是十二个维度、69 个字段。用户填过一次之后，可以在这里
 * 把用不上的维度、字段删掉，也可以改名、加自己的维度。
 * 改的是之后新开的分析；已经存下的记录带着当时的名字快照，不受影响。
 */
@Composable
fun SchemaScreen(vm: AppViewModel, onBack: () -> Unit) {
    val loadedSchema by vm.schema.collectAsState()
    val schema = loadedSchema

    // DataStore 还没读出来就先别让人编辑，否则会拿默认十二维度覆盖用户的自定义
    if (schema == null) {
        Column(Modifier.fillMaxSize()) {
            PageHeader(title = "分析维度", onBack = onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在读取…", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    // 进来时拷一份，改的时候完全在本地，点保存才落盘
    var dims by remember { mutableStateOf(schema.deepCopy().dimensions) }
    var confirmReset by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Dimension?>(null) }

    fun move(from: Int, to: Int) {
        if (to !in dims.indices) return
        dims = dims.toMutableList().also { list ->
            val item = list.removeAt(from)
            list.add(to, item)
        }
    }

    fun save() {
        when {
            dims.isEmpty() -> vm.say("至少要留一个维度")
            dims.any { it.title.isBlank() } -> vm.say("维度名称不能为空")
            dims.any { it.fields.isEmpty() } -> vm.say("每个维度至少要有一个字段")
            dims.any { d -> d.fields.any { it.name.isBlank() } } -> vm.say("字段名称不能为空")
            else -> {
                vm.setSchema(AnalysisSchema(dims).renumbered())
                onBack()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            title = "分析维度",
            subtitle = "${dims.size} 个维度 · ${dims.sumOf { it.fields.size }} 个字段",
            onBack = onBack,
            actions = {
                TextButton(onClick = { save() }) {
                    Text("保存", fontWeight = FontWeight.SemiBold)
                }
            }
        )

        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            SeagullCard(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.07f)) {
                Text(
                    "先按默认的十二个维度填一条，再回来把用不上的删掉",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "用不上的维度只会让你多滑几页。删掉它、改名、或者加自己关心的字段，下一次分析就按新样子出页。已经存下的记录不受影响。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(14.dp))

            dims.forEachIndexed { index, dim ->
                key(dim.id) {
                    DimensionEditor(
                        index = index,
                        dim = dim,
                        canMoveUp = index > 0,
                        canMoveDown = index < dims.lastIndex,
                        canDelete = dims.size > 1,
                        onChange = { updated ->
                            dims = dims.toMutableList().also { it[index] = updated }
                        },
                        onMoveUp = { move(index, index - 1) },
                        onMoveDown = { move(index, index + 1) },
                        onDelete = { deleteTarget = dim }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            Spacer(Modifier.height(6.dp))
            GhostPill(
                text = "添加一个维度",
                icon = Icons.Rounded.ExpandMore,
                onClick = {
                    dims = dims + Dimension(
                        id = AnalysisSchema.newDimId(),
                        number = dims.size + 1,
                        title = "新维度",
                        subtitle = "",
                        fields = listOf(
                            DimField(
                                id = AnalysisSchema.newFieldId(),
                                name = "新字段",
                                placeholder = ""
                            )
                        )
                    )
                }
            )
            Spacer(Modifier.height(10.dp))
            GhostPill(
                text = "恢复默认十二维度",
                onClick = { confirmReset = true }
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "「恢复默认」只改维度结构，不会动任何已存记录。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(110.dp))
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "恢复默认十二维度？",
            text = "现在这套自定义维度会被覆盖。已经存下的记录不受影响。",
            confirmText = "恢复",
            onDismiss = { confirmReset = false },
            onConfirm = {
                confirmReset = false
                dims = AnalysisSchema.DEFAULT.deepCopy().dimensions
            }
        )
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "删掉「${target.title}」？",
            text = "这一维里的 ${target.fields.size} 个字段会一起删掉。已经存下的记录不受影响。",
            confirmText = "删除",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                dims = dims.filterNot { it.id == target.id }
            }
        )
    }
}

@Composable
private fun DimensionEditor(
    index: Int,
    dim: Dimension,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canDelete: Boolean,
    onChange: (Dimension) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    var open by remember(dim.id) { mutableStateOf(false) }

    SeagullCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${index + 1}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(
                Modifier
                    .weight(1f)
                    .clickable { open = !open }
            ) {
                Text(
                    dim.title.ifBlank { "未命名维度" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    "${dim.fields.size} 个字段" +
                        dim.subtitle.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.KeyboardArrowUp,
                    "上移",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (canMoveUp) 1f else 0.35f
                    )
                )
            }
            IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    "下移",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = if (canMoveDown) 1f else 0.35f
                    )
                )
            }
            IconButton(onClick = { open = !open }, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    if (open) "收起" else "编辑",
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (open) {

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Spacer(Modifier.height(4.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (canDelete) {
                    TextButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("删除这个维度", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Text(
                "维度名称",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(5.dp))
            SeagullTextField(
                value = dim.title,
                onValueChange = { onChange(dim.copy(title = it)) },
                placeholder = "例如：目标受众画像",
                singleLine = true
            )

            Spacer(Modifier.height(10.dp))
            Text(
                "说明（显示在名称下面那一行）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(5.dp))
            SeagullTextField(
                value = dim.subtitle,
                onValueChange = { onChange(dim.copy(subtitle = it)) },
                placeholder = "可选，例如：这条广告想打动的是哪群人",
                singleLine = true
            )

            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "要填的字段",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${dim.fields.size} 个",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(8.dp))

            dim.fields.forEachIndexed { fieldIndex, field ->
                key(field.id) {
                    FieldEditor(
                        index = fieldIndex,
                        field = field,
                        canDelete = dim.fields.size > 1,
                        onChange = { updated ->
                            onChange(
                                dim.copy(
                                    fields = dim.fields.toMutableList()
                                        .also { it[fieldIndex] = updated }
                                )
                            )
                        },
                        onDelete = {
                            onChange(dim.copy(fields = dim.fields.filterNot { it.id == field.id }))
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            GhostPill(
                text = "添加一个字段",
                icon = Icons.Rounded.ExpandMore,
                onClick = {
                    onChange(
                        dim.copy(
                            fields = dim.fields + DimField(
                                id = AnalysisSchema.newFieldId(),
                                name = "新字段",
                                placeholder = ""
                            )
                        )
                    )
                }
            )

        }
    }
}

@Composable
private fun FieldEditor(
    index: Int,
    field: DimField,
    canDelete: Boolean,
    onChange: (DimField) -> Unit,
    onDelete: () -> Unit
) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            "${index + 1}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 14.dp, end = 8.dp)
        )
        Column(Modifier.weight(1f)) {
            SeagullTextField(
                value = field.name,
                onValueChange = { onChange(field.copy(name = it)) },
                placeholder = "字段名，例如：社会身份/职业角色",
                singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            SeagullTextField(
                value = field.placeholder,
                onValueChange = { onChange(field.copy(placeholder = it)) },
                placeholder = "浅色提示词，可留空",
                singleLine = true
            )
        }
        if (canDelete) {
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    "删除字段",
                    modifier = Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Spacer(Modifier.width(32.dp))
        }
    }
}
