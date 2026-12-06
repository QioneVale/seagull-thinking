package com.qionevale.seagullthinking.data

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

/**
 * 一次广告分析的草稿。
 *
 * App 内的分析页和悬浮窗拉起的分析页是两个 Activity，但它们必须看到同一份草稿，
 * 所以草稿放在进程级的 [DraftStore] 里，并且落盘，进程被杀也不丢。
 */
data class AnalysisDraft(
    /** 开始这次分析的时刻（点海鸥 / 点悬浮窗的那一刻）；0 表示当前没有进行中的分析 */
    val startedAt: Long = 0L,
    /** 停在哪一页，0 起 */
    val page: Int = 0,
    /** key = Dimensions.key(dimIndex, fieldIndex) */
    val values: Map<String, String> = emptyMap()
) {
    val active: Boolean get() = startedAt > 0L

    fun value(dimIndex: Int, fieldIndex: Int): String =
        values[Dimensions.key(dimIndex, fieldIndex)].orEmpty()

    fun with(dimIndex: Int, fieldIndex: Int, text: String): AnalysisDraft =
        copy(values = values + (Dimensions.key(dimIndex, fieldIndex) to text))

    fun filledIn(dimIndex: Int): Int =
        Dimensions.list[dimIndex].fields.indices.count { value(dimIndex, it).isNotBlank() }

    val filledFields: Int
        get() = Dimensions.list.indices.sumOf { filledIn(it) }

    val filledDimensions: Int
        get() = Dimensions.list.indices.count { filledIn(it) > 0 }

    /** 记录列表里的标题：优先用推广标的，其次投放主体，都没有就按时间命名 */
    fun deriveTitle(): String {
        val product = value(0, 1).trim()
        val advertiser = value(0, 0).trim()
        val base = when {
            product.isNotBlank() -> product
            advertiser.isNotBlank() -> advertiser
            else -> "未命名广告"
        }
        return base.replace(Regex("\\s+"), " ").take(40)
    }
}

/** 进程级草稿仓库：内存里一份，磁盘上一份 */
class DraftStore(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gson = Gson()
    private val file = File(context.filesDir, "analysis_draft.json")
    private val mutex = Mutex()
    private var loaded = false
    private var persistJob: Job? = null

    private val _draft = MutableStateFlow(AnalysisDraft())
    val draft: StateFlow<AnalysisDraft> = _draft.asStateFlow()

    /** 只在第一次调用时读盘；两个 Activity 同时启动也不会读两次 */
    suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (loaded) return
            loaded = true
            runCatching {
                if (!file.exists()) return@runCatching
                val text = file.readText()
                if (text.isBlank()) return@runCatching
                val type = object : TypeToken<Persisted>() {}.type
                val p: Persisted = gson.fromJson(text, type) ?: return@runCatching
                _draft.value = AnalysisDraft(
                    startedAt = p.startedAt,
                    page = p.page.coerceIn(0, Dimensions.count - 1),
                    values = p.values.orEmpty()
                )
            }
        }
    }

    /** 开一次新的分析；已经有一份没写完的草稿就直接沿用 */
    fun start() {
        if (_draft.value.active) return
        _draft.value = AnalysisDraft(startedAt = System.currentTimeMillis())
        persist()
    }

    fun setValue(dimIndex: Int, fieldIndex: Int, text: String) {
        val cur = _draft.value
        if (!cur.active) return
        if (cur.value(dimIndex, fieldIndex) == text) return
        _draft.value = cur.with(dimIndex, fieldIndex, text)
        persist()
    }

    fun setPage(page: Int) {
        val cur = _draft.value
        if (!cur.active) return
        val p = page.coerceIn(0, Dimensions.count - 1)
        if (cur.page == p) return
        _draft.value = cur.copy(page = p)
        persist()
    }

    fun clear() {
        persistJob?.cancel()
        _draft.value = AnalysisDraft()
        scope.launch { runCatching { file.delete() } }
    }

    private fun persist() {
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(250)
            val snapshot = _draft.value
            runCatching {
                val p = Persisted(snapshot.startedAt, snapshot.page, snapshot.values)
                file.writeText(gson.toJson(p))
            }
        }
    }

    private data class Persisted(
        val startedAt: Long = 0L,
        val page: Int = 0,
        val values: Map<String, String>? = null
    )
}
