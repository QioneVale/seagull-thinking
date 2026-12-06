@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.qionevale.seagullthinking.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.qionevale.seagullthinking.data.Accent
import com.qionevale.seagullthinking.data.DarkPref
import com.qionevale.seagullthinking.data.Files
import com.qionevale.seagullthinking.data.Fmt
import com.qionevale.seagullthinking.data.FontPref
import com.qionevale.seagullthinking.overlay.OverlayController
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PersonalizeScreen(vm: AppViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val f = Files.bgFile(ctx)
                    Files.copyTo(ctx, uri, f)
                    vm.settingsRepo.setBackground(f.absolutePath)
                }.onFailure { vm.say("这张图读不了：${it.message}") }
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        PageHeader(title = "个性化", subtitle = "改完立刻生效", onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {

            SectionLabel("深浅模式")
            SegmentedOptions(
                options = DarkPref.entries.map { it to it.label },
                selected = settings.dark,
                onSelect = { scope.launch { vm.settingsRepo.setDark(it) } }
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel("主题色")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Accent.entries.forEach { accent ->
                    val selected = settings.accent == accent
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color(accent.argb))
                            .then(
                                if (selected) Modifier.border(
                                    2.dp,
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
                                    CircleShape
                                ) else Modifier
                            )
                            .clickable { scope.launch { vm.settingsRepo.setAccent(accent) } },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "当前：${settings.accent.label}，会用在按钮、进度、选中态上",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel("背景图")
            SeagullCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (settings.backgroundPath != null) "已设置自定义背景" else "默认纯色背景",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "从相册选一张，会铺满整个 App",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    GhostPill(text = "选择", onClick = { bgPicker.launch("image/*") })
                }
                if (settings.backgroundPath != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "清除背景图",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.clickable {
                            scope.launch {
                                vm.settingsRepo.setBackground(null)
                                File(settings.backgroundPath!!).delete()
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("字体")
            SegmentedOptions(
                options = FontPref.entries.map { it to it.label },
                selected = settings.font,
                onSelect = { scope.launch { vm.settingsRepo.setFont(it) } }
            )
            Spacer(Modifier.height(12.dp))
            SeagullCard {
                Text(
                    "看广告不是看热闹，是看别人怎么把钱挣走。",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = when (settings.font) {
                            FontPref.SYSTEM -> FontFamily.Default
                            FontPref.SERIF -> FontFamily.Serif
                            FontPref.MONO -> FontFamily.Monospace
                        }
                    )
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "上面这段就是预览，换字体立刻能看到差别。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("字号")
            var scale by remember(settings.fontScale) { mutableFloatStateOf(settings.fontScale) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("A", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    onValueChangeFinished = {
                        scope.launch { vm.settingsRepo.setFontScale(scale) }
                    },
                    valueRange = 0.85f..1.25f,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                )
                Text("A", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                "当前 ${(scale * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel("卡片圆角")
            SegmentedOptions(
                options = listOf(true to "圆角", false to "直角"),
                selected = settings.cardRound,
                onSelect = { scope.launch { vm.settingsRepo.setCardRound(it) } }
            )

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun PlanScreen(vm: AppViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var cookie by remember { mutableStateOf("") }
    var granted by remember { mutableStateOf(OverlayController.canDraw(ctx)) }

    // 从系统授权页回来时刷新一下权限状态
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        granted = OverlayController.canDraw(ctx)
        if (granted && settings.overlayEnabled) {
            vm.setOverlayEnabled(true)
        }
    }

    LaunchedEffect(settings.biliCookie) { cookie = settings.biliCookie }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        PageHeader(title = "薯条计划", subtitle = "定个量，剩下的交给习惯", onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {

            SectionLabel("每天拆几条")
            var daily by remember(settings.dailyTarget) { mutableFloatStateOf(settings.dailyTarget.toFloat()) }
            SeagullCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${daily.toInt()}",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "条 / 天",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 5, 10).forEach { n ->
                            SurfaceChip(
                                text = "$n",
                                active = settings.dailyTarget == n,
                                onClick = { scope.launch { vm.settingsRepo.setDailyTarget(n) } }
                            )
                        }
                    }
                }
                Slider(
                    value = daily,
                    onValueChange = { daily = it },
                    onValueChangeFinished = {
                        scope.launch { vm.settingsRepo.setDailyTarget(daily.toInt()) }
                    },
                    valueRange = 1f..50f
                )
                Text(
                    "范围 1–50 条。半年 × 每天 10 条 = 1800 次商业观察。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("广告分析悬浮窗")
            SeagullCard {
                ToggleRow(
                    title = "切到别的 App 时自动弹出",
                    desc = "分析没存之前，切到有广告的 App，屏幕上会浮出海鸥按钮。点它就地展开小面板，边看广告边填，不会切回 App。",
                    checked = settings.overlayEnabled,
                    onChange = { vm.setOverlayEnabled(it) }
                )
                Spacer(Modifier.height(12.dp))
                if (granted) {
                    Text(
                        "悬浮窗权限已给。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "还差一步：系统不允许 App 在其他应用上层显示内容。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(8.dp))
                    PrimaryPill(
                        text = "去授权",
                        onClick = {
                            runCatching {
                                permissionLauncher.launch(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${ctx.packageName}")
                                    )
                                )
                            }.onFailure { vm.say("打不开系统授权页：${it.message}") }
                        }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("B 站 Cookie（可选）")
            SeagullCard {
                Text(
                    "遇到「需要登录」的提示时，把浏览器里的 SESSDATA 填进来，成功率会高很多。只保存在本机。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                SeagullTextField(
                    value = cookie,
                    onValueChange = { cookie = it },
                    placeholder = "SESSDATA=xxxx 或直接粘贴值",
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                Row {
                    PrimaryPill(text = "保存 Cookie", onClick = {
                        scope.launch {
                            vm.settingsRepo.setBiliCookie(cookie.trim())
                            vm.say("已保存")
                        }
                    })
                    Spacer(Modifier.width(10.dp))
                    GhostPill(text = "清空", onClick = {
                        cookie = ""
                        scope.launch { vm.settingsRepo.setBiliCookie("") }
                    })
                }
            }

            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    desc: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                desc,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SurfaceChip(text: String, active: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        shape = RoundedCornerShape(50),
        color = if (active) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        contentColor = if (active) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = onClick
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
fun StorageScreen(vm: AppViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val records by vm.records.collectAsState()
    val answers by vm.answers.collectAsState()
    val quotes by vm.quotes.collectAsState()
    val tracks by vm.tracks.collectAsState()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmClear by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val exportName = remember {
        "seagull-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date())
    }

    fun doExport(mime: String, name: String, writer: suspend (Uri) -> Int) {
        val tree = settings.exportTreeUri
        if (tree != null) {
            scope.launch {
                busy = true
                runCatching {
                    val dir = DocumentFile.fromTreeUri(ctx, Uri.parse(tree))
                    val file = dir?.createFile(mime, name)
                        ?: throw IllegalStateException("这个目录写不进去，换一个目录试试")
                    writer(file.uri)
                }.onSuccess { vm.say("已导出 $it 条到所选目录") }
                    .onFailure { vm.say("导出失败：${it.message}") }
                busy = false
            }
        } else {
            vm.say("先选一个导出目录")
        }
    }

    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            scope.launch {
                vm.settingsRepo.setExportTree(uri.toString())
                vm.say("目录已设定")
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        PageHeader(title = "存储与导出", subtitle = "数据是你的，随时能带走", onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {

            SectionLabel("数据概览")
            SeagullCard {
                StatRow("广告记录", "${records.size} 条")
                StatRow("已填分析字段", "${answers.size} 项")
                StatRow("随笔", "${records.count { it.note.isNotBlank() }} 条")
                StatRow("明志语录", "${quotes.size} 句")
                StatRow("曲目", "${tracks.size} 首")
                StatRow("累计听歌", Fmt.duration(tracks.sumOf { it.listenedMs }))
                StatRow("完整听完", "${tracks.sumOf { it.playCount }} 次")
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("存储位置")
            SeagullCard {
                Text(
                    if (settings.exportTreeUri == null) "还没有选导出目录" else "已选目录，导出会直接写进去",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    settings.exportTreeUri ?: "App 内部数据始终存在应用私有目录，不会因为选目录而搬家。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row {
                    PrimaryPill(text = "选择目录", onClick = { treePicker.launch(null) })
                    if (settings.exportTreeUri != null) {
                        Spacer(Modifier.width(10.dp))
                        GhostPill(text = "清除", onClick = {
                            scope.launch { vm.settingsRepo.setExportTree(null) }
                        })
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("导出")
            SeagullCard {
                Text(
                    "JSON 是完整备份（含十二维度分析、随笔、语录、听歌统计）；CSV 方便丢进 Excel 复盘。\n单条分析可以在「记录」里点开那条，单独导出成一个 Markdown 文件。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryPill(
                        text = if (busy) "导出中…" else "导出 JSON",
                        enabled = !busy,
                        onClick = { doExport("application/json", "$exportName.json") { vm.exportJson(it) } }
                    )
                    GhostPill(
                        text = "导出 CSV",
                        onClick = { doExport("text/csv", "$exportName.csv") { vm.exportCsv(it) } }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "已选目录后会直接写入；没选目录会提示先选一个。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("危险操作")
            SeagullCard {
                Text(
                    "清空所有记录、分析、随笔、语录、曲目和统计。不可恢复，建议先导出。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "清空全部数据",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.clickable { confirmClear = true }
                )
            }

            Spacer(Modifier.height(40.dp))
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "确定清空？",
            text = "所有数据会被删除，且无法恢复。先导出备份更稳妥。",
            confirmText = "清空",
            onDismiss = { confirmClear = false },
            onConfirm = {
                confirmClear = false
                vm.clearAll { vm.say("已清空") }
            }
        )
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
