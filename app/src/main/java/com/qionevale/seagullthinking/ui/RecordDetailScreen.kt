@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qionevale.seagullthinking.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qionevale.seagullthinking.data.Dimensions
import com.qionevale.seagullthinking.data.Fmt
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 一条记录的详情：十二个维度的分析内容，点「导出」写成一个 Markdown 文件到手机本地。
 */
@Composable
fun RecordDetailScreen(
    vm: AppViewModel,
    recordId: Long,
    onBack: () -> Unit
) {
    val records by vm.records.collectAsState()
    val allAnswers by vm.answers.collectAsState()
    val allLegacy by vm.analyses.collectAsState()
    val scope = rememberCoroutineScope()

    val record = records.firstOrNull { it.id == recordId }
    var confirmDelete by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var noteEditing by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }

    val answers = remember(allAnswers, recordId) {
        allAnswers.filter { it.recordId == recordId }
    }
    val byDim = remember(answers) { groupAnswers(answers) }
    val legacy = remember(allLegacy, recordId) {
        allLegacy.filter { it.recordId == recordId }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri == null) {
            exporting = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            runCatching { vm.exportRecordMarkdown(recordId, uri) }
                .onSuccess { vm.say("已导出 $it 项到手机本地文件") }
                .onFailure { vm.say("导出失败：${it.message}") }
            exporting = false
        }
    }

    if (record == null) {
        Column(Modifier.fillMaxSize()) {
            PageHeader(title = "记录详情", onBack = onBack)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("这条记录已经不在了", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val stamp = remember(recordId) {
        SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
    }
    val safeTitle = record.title.replace(Regex("[\\\\/:*?\"<>|\\s]"), "_").take(24)

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            title = "记录详情",
            subtitle = "${Fmt.full(record.watchedAt)}",
            onBack = onBack
        )

        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            SeagullCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        record.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    GhostPill(
                        text = "改名",
                        icon = Icons.Rounded.Edit,
                        onClick = { renaming = true }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "看到广告：${Fmt.full(record.watchedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "写完分析：${Fmt.full(record.analysisDoneAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "已填 ${answers.size} / ${Dimensions.fieldCount} 项",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryPill(
                        text = if (exporting) "导出中…" else "导出",
                        icon = Icons.Rounded.Download,
                        enabled = !exporting,
                        onClick = {
                            exporting = true
                            exportLauncher.launch("广告分析-$safeTitle-$stamp.md")
                        }
                    )
                    GhostPill(
                        text = if (record.note.isBlank()) "写随笔" else "改随笔",
                        onClick = { noteEditing = true }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "导出会让你选一个手机里的位置，存成一个 .md 文件。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(18.dp))

            // 十二个维度
            Dimensions.list.forEachIndexed { dimIndex, dim ->
                val list = byDim[dimIndex].orEmpty()
                Spacer(Modifier.height(10.dp))
                Text(
                    dim.heading,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    dim.caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                SeagullCard {
                    if (list.isEmpty()) {
                        Text(
                            "这一维没填",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        list.forEach { a ->
                            val field = dim.fields.getOrNull(a.fieldIndex)
                            AnswerBlock(
                                name = field?.name ?: "字段 ${a.fieldIndex + 1}",
                                content = a.content
                            )
                        }
                    }
                }
            }

            if (legacy.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "旧版分析点",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                SeagullCard {
                    legacy.forEach { a -> AnswerBlock(a.label, a.content) }
                }
            }

            if (record.note.isNotBlank()) {
                Spacer(Modifier.height(18.dp))
                Text(
                    "随笔",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                SeagullCard {
                    Text(record.note, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "写于 ${Fmt.full(record.noteAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                GhostPill(
                    text = "删除这条记录",
                    icon = Icons.Rounded.DeleteOutline,
                    onClick = { confirmDelete = true }
                )
            }
            Spacer(Modifier.height(110.dp))
        }
    }

    if (renaming) {
        InputDialog(
            title = "给这条记录起个名字",
            initial = record.title,
            placeholder = "比如：某理财 App 的开屏广告",
            onDismiss = { renaming = false },
            onConfirm = { text ->
                scope.launch { vm.renameRecord(record, text) }
                renaming = false
            }
        )
    }

    if (noteEditing) {
        InputDialog(
            title = "写这条随笔",
            initial = record.note,
            placeholder = "拆完这条广告，你联想到什么？",
            onDismiss = { noteEditing = false },
            onConfirm = { text ->
                scope.launch { vm.saveNote(record, text) }
                noteEditing = false
            }
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "删除这条记录？",
            text = "${record.title}\n十二维度的分析内容和随笔会一起删掉。",
            confirmText = "删除",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                scope.launch { vm.deleteRecord(record) }
                onBack()
            }
        )
    }
}
