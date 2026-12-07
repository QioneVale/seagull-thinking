package com.qionevale.seagullthinking.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.qionevale.seagullthinking.data.Fmt
import java.time.LocalDate

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onStartAnalysis: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val records by vm.records.collectAsState()
    val draft by vm.draft.collectAsState()
    val today = LocalDate.now()
    val todayKey = today.toString()
    val todayRecords = records.filter { it.dayKey == todayKey }
    val target = settings.dailyTarget
    val done = todayRecords.size
    val streak = remember(records) { streakDays(records.map { it.dayKey }.toSet(), today) }

    val latestId = records.maxOfOrNull { it.id } ?: 0L
    val pendingReward = latestId > settings.celebratedRecord

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = 12.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    greeting(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    "${today.monthValue}月${today.dayOfMonth}日 · 星期${"日一二三四五六"[today.dayOfWeek.value % 7]}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape)
                    .pointerInput(Unit) { detectTapGestures { onOpenSettings() } },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Tune,
                    "设置",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // 今日进度
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.weight(1f)) {
                SeagullCard {
                    Text("今日薯条", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "$done",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            " / $target 条",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    ProgressDots(done = done, total = target)
                }
            }
            Box(Modifier.width(112.dp)) {
                SeagullCard {
                    Text("连续", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$streak",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text("天", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        GullScene(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 4.dp),
            done = done,
            pendingReward = pendingReward,
            onGullClick = onStartAnalysis,
            onRewardShown = { vm.markCelebrated(latestId) }
        )

        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                when {
                    draft.active -> "有一条分析还没存，点海鸥接着填（已填 ${draft.filledFields(settings.schema)} 项）"
                    done >= target -> "今天的薯条吃饱了，还想拆就继续点它"
                    else -> "点一下海鸥，它飞去码头搞薯条，你去找一条广告来拆"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            val last = todayRecords.maxByOrNull { it.watchedAt }
            Text(
                if (last != null) "上一条：${last.title} · ${Fmt.clock(last.watchedAt)}"
                else "广告要自己找：刷到广告，点悬浮窗的海鸥按钮回来填",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun greeting(): String {
    val h = java.time.LocalTime.now().hour
    return when {
        h < 5 -> "还没睡？"
        h < 11 -> "早上好"
        h < 14 -> "中午好"
        h < 18 -> "下午好"
        h < 23 -> "晚上好"
        else -> "夜深了"
    }
}

private fun streakDays(days: Set<String>, today: LocalDate): Int {
    var d = today
    if (!days.contains(d.toString())) d = d.minusDays(1)
    var n = 0
    while (days.contains(d.toString())) {
        n++
        d = d.minusDays(1)
        if (n > 999) break
    }
    return n
}

@Composable
private fun ProgressDots(done: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val shown = total.coerceAtMost(12)
        repeat(shown) { i ->
            val filled = i < done
            Box(
                Modifier
                    .weight(1f, fill = false)
                    .height(5.dp)
                    .background(
                        if (filled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        RoundedCornerShape(3.dp)
                    )
            )
        }
        if (total > shown) {
            Text(
                "+${total - shown}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
