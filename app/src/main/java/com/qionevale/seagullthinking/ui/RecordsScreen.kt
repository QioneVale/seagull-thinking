@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qionevale.seagullthinking.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.qionevale.seagullthinking.data.AdRecord
import com.qionevale.seagullthinking.data.AnalysisAnswer
import com.qionevale.seagullthinking.data.Dimensions
import com.qionevale.seagullthinking.data.Fmt
import kotlinx.coroutines.launch

/**
 * 记录：按天归档的广告分析。点一条进详情，详情里可以导出到手机本地文件。
 */
@Composable
fun RecordsScreen(vm: AppViewModel, onOpen: (Long) -> Unit) {
    val records by vm.records.collectAsState()
    val answers by vm.answers.collectAsState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val byRecord = remember(answers) { answers.groupBy { it.recordId } }
    val days = remember(records) {
        records.groupBy { it.dayKey }.toSortedMap(compareByDescending { it })
    }
    val dayKeys = remember(days) { days.keys.toList() }

    // 每天第一条在列表里的下标，用来跳转
    val indexOfDay = remember(dayKeys) {
        var acc = 0
        dayKeys.associateWith { key ->
            val at = acc
            acc += 1 + (days[key]?.size ?: 0)
            at
        }
    }

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            title = "记录",
            subtitle = "一共 ${records.size} 条广告分析"
        )

        if (records.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "还没有记录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "回「搞薯条」点一下海鸥，拆完一条就有了",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            return@Column
        }

        // 日期跳转
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            dayKeys.take(30).forEach { key ->
                val count = days[key]?.size ?: 0
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        indexOfDay[key]?.let { at ->
                            scope.launch { listState.animateScrollToItem(at) }
                        }
                    }
                ) {
                    Text(
                        "${shortDay(key)} · $count",
                        Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 18.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
        ) {
            dayKeys.forEach { key ->
                item(key = "day-$key") {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            dayTitle(key),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${days[key]?.size ?: 0} 条",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(
                    count = days[key]?.size ?: 0,
                    key = { i -> days[key]!![i].id }
                ) { i ->
                    val record = days[key]!![i]
                    RecordRow(
                        record = record,
                        filled = byRecord[record.id]?.size ?: 0,
                        onClick = { onOpen(record.id) }
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun RecordRow(record: AdRecord, filled: Int, onClick: () -> Unit) {
    SeagullCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "${Fmt.toLocal(record.watchedAt).hour}时",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    record.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${Fmt.clock(record.watchedAt)} · 已填 $filled / ${Dimensions.fieldCount} 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                "打开",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun shortDay(key: String): String {
    val date = runCatching { java.time.LocalDate.parse(key) }.getOrNull() ?: return key
    val today = java.time.LocalDate.now()
    return when (date) {
        today -> "今天"
        today.minusDays(1) -> "昨天"
        else -> "${date.monthValue}/${date.dayOfMonth}"
    }
}

private fun dayTitle(key: String): String {
    val date = runCatching { java.time.LocalDate.parse(key) }.getOrNull() ?: return key
    val today = java.time.LocalDate.now()
    val week = "日一二三四五六"[date.dayOfWeek.value % 7]
    val base = "${date.monthValue}月${date.dayOfMonth}日 · 星期$week"
    return when (date) {
        today -> "今天 · $base"
        today.minusDays(1) -> "昨天 · $base"
        else -> base
    }
}

/** 记录详情里的一个字段：名称 + 内容 */
@Composable
fun AnswerBlock(name: String, content: String) {
    Column(Modifier.padding(bottom = 12.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(3.dp))
        Text(
            content,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** 把一条记录的所有答案按维度归好 */
fun groupAnswers(answers: List<AnalysisAnswer>): Map<Int, List<AnalysisAnswer>> =
    answers.groupBy { it.dimIndex }
