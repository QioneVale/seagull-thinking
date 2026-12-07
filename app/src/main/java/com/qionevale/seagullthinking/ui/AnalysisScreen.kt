@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qionevale.seagullthinking.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * 广告分析：一个维度一页，维度由用户在设置里定。
 *
 * 页名用大一号黑体放在页面顶部，说明用正常字体跟在下面；
 * 每个字段名用正常黑色字体，填写提示用浅色字放在输入框里当占位词。
 *
 * 这个页面被两个入口共用：App 内点海鸥进来，以及悬浮窗点进来。
 */
@Composable
fun AnalysisScreen(
    vm: AppViewModel,
    /** 收起页面，草稿保留 */
    onClose: () -> Unit,
    /** 保存成功，参数是新记录 id */
    onSaved: (Long) -> Unit,
    /** 是否从悬浮窗进来（顶部提示不同） */
    fromOverlay: Boolean = false,
    /** 悬浮窗是否可用，用来决定要不要提示"切出去自动弹悬浮窗" */
    overlayReady: Boolean = false
) {
    val draft by vm.draft.collectAsState()
    val settings by vm.settings.collectAsState()
    /** 用户可以在设置里改维度，这里每次都用最新的那套 */
    val schema = settings.schema
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var confirmAbandon by remember { mutableStateOf(false) }
    var confirmSave by remember { mutableStateOf(false) }

    val lastIndex = (schema.count - 1).coerceAtLeast(0)
    val page = draft.page.coerceIn(0, lastIndex)
    val isLast = page == lastIndex
    val scroll = rememberScrollState()

    // 从悬浮窗进来时草稿可能还没开，补一次（已有草稿不会覆盖）
    LaunchedEffect(Unit) {
        if (!draft.active) vm.startAnalysis()
    }

    fun goTo(target: Int) {
        val p = target.coerceIn(0, lastIndex)
        vm.setDraftPage(p)
        scope.launch { scroll.animateScrollTo(0) }
    }

    fun save() {
        if (saving) return
        if (draft.filledFields(schema) == 0) {
            vm.say("至少写一个字段再保存")
            return
        }
        saving = true
        scope.launch {
            runCatching { vm.saveAnalysis() }
                .onSuccess { id ->
                    saving = false
                    onSaved(id)
                }
                .onFailure {
                    saving = false
                    vm.say("保存失败：${it.message}")
                }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        // 顶栏
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    "收起",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (fromOverlay) "广告分析 · 悬浮窗" else "广告分析",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "第 ${page + 1} / ${schema.count} 页 · 已填 ${draft.filledFields(schema)} / ${schema.fieldCount} 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { confirmAbandon = true }) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    null,
                    Modifier.size(17.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(4.dp))
                Text("放弃", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { if (isLast) save() else confirmSave = true }) {
                Text("保存", fontWeight = FontWeight.SemiBold)
            }
        }

        LinearProgressIndicator(
            progress = { (page + 1f) / schema.count.coerceAtLeast(1) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .height(4.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        // 页码条：点一下直接跳
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            schema.dimensions.forEachIndexed { i, d ->
                val current = i == page
                val filled = draft.filledIn(d)
                val total = d.fields.size
                Surface(
                    shape = RoundedCornerShape(50),
                    color = when {
                        current -> MaterialTheme.colorScheme.primary
                        filled > 0 -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    },
                    contentColor = when {
                        current -> MaterialTheme.colorScheme.onPrimary
                        filled > 0 -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    onClick = { goTo(i) }
                ) {
                    Text(
                        if (filled > 0) "${i + 1} · $filled/$total" else "${i + 1}",
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        // 正文
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scroll)
                .padding(horizontal = 22.dp)
        ) {
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(180)) { -it / 5 } + fadeOut(tween(150)))
                    } else {
                        (slideInHorizontally(tween(240)) { -it / 4 } + fadeIn(tween(240))) togetherWith
                            (slideOutHorizontally(tween(180)) { it / 5 } + fadeOut(tween(150)))
                    }
                },
                label = "dimension"
            ) { i ->
                val d = schema.dimension(i.coerceIn(0, lastIndex))
                Column {
                    // 页面名称：大一号黑色字体
                    Text(
                        d.heading,
                        style = MaterialTheme.typography.headlineSmall.copy(fontSize = 25.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(6.dp))
                    // 说明：正常字体
                    Text(
                        d.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(18.dp))

                    d.fields.forEachIndexed { fieldIndex, field ->
                        // 维度名称：正常字体黑色
                        Text(
                            field.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(6.dp))
                        SeagullTextField(
                            value = draft.value(d, field),
                            onValueChange = { vm.setDraftValue(d.id, field.id, it) },
                            // 填写提示：浅色字，放在内容填写栏里当占位词
                            placeholder = field.placeholder,
                            minLines = 2,
                            maxLines = 8
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }

            if (overlayReady && !fromOverlay) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "广告要自己找：切到有广告的 App，屏幕上会自动浮出海鸥按钮。点它会在当前屏幕上展开一块小面板，边看广告边填，不用切回来。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(20.dp))
        }

        // 底部翻页
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (page > 0) {
                GhostPill(text = "上一页", onClick = { goTo(page - 1) })
            }
            Spacer(Modifier.weight(1f))
            if (!isLast) {
                PrimaryPill(text = "下一页", onClick = { goTo(page + 1) })
            } else {
                PrimaryPill(
                    text = if (saving) "保存中…" else "保存",
                    icon = Icons.Rounded.Check,
                    enabled = !saving,
                    onClick = { save() }
                )
            }
        }
    }

    if (confirmSave) {
        ConfirmDialog(
            title = "现在就保存？",
            text = "还有 ${schema.count - page - 1} 页没翻到。已填 ${draft.filledFields(schema)} 项，保存后会存进「记录」。",
            confirmText = "保存",
            onDismiss = { confirmSave = false },
            onConfirm = { confirmSave = false; save() }
        )
    }

    if (confirmAbandon) {
        ConfirmDialog(
            title = "放弃这次分析？",
            text = "已经写下的 ${draft.filledFields(schema)} 项会被清空，不会留下记录。",
            confirmText = "放弃",
            onDismiss = { confirmAbandon = false },
            onConfirm = {
                confirmAbandon = false
                vm.abandonAnalysis()
                onClose()
            }
        )
    }
}
