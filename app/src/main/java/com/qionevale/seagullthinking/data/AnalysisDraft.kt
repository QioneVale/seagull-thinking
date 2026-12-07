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
 * 内容按「维度 id / 字段 id」存，而不是按第几个维度、第几个字段。
 * 这样用户在设置里删掉别的维度、调整顺序、改名字，已经填的东西都不会串位。
 * App 内的分析页和悬浮窗共用这一份，落盘之后进程被杀也不丢。
 */
data class AnalysisDraft(
    /** 开始这次分析的时刻（点海鸥 / 点悬浮窗的那一刻）；0 表示当前没有进行中的分析 */
    val startedAt: Long = 0L,
    /** 停在哪一页，0 起 */
    val page: Int = 0,
    /** key = "dimId/fieldId" */
    val values: Map<String, String> = emptyMap()
) {
    val active: Boolean get() = startedAt > 0L

    fun value(dim: Dimension, field: DimField): String = value(dim.id, field.id)

    fun value(dimId: String, fieldId: String): String =
        values[key(dimId, fieldId)].orEmpty()

    fun with(dimId: String, fieldId: String, text: String): AnalysisDraft =
        copy(values = values + (key(dimId, fieldId) to text))

    /** 这一维填了几个字段 */
    fun filledIn(dim: Dimension): Int =
        dim.fields.count { value(dim, it).isNotBlank() }

    /** 整套维度一共填了多少个字段 */
    fun filledFields(schema: AnalysisSchema): Int =
        schema.dimensions.sumOf { filledIn(it) }

    /** 有几个维度动过笔 */
    fun filledDimensions(schema: AnalysisSchema): Int =
        schema.dimensions.count { filledIn(it) > 0 }

    /** 记录列表里的标题：取第一个写了内容的字段，太长就截断 */
    fun deriveTitle(schema: AnalysisSchema): String {
        val first = schema.dimensions.asSequence()
            .flatMap { d -> d.fields.asSequence().map { f -> value(d, f).trim() } }
            .firstOrNull { it.isNotBlank() }
        return (first ?: "未命名广告").replace(Regex("\\s+"), " ").take(40)
    }

    companion object {
        fun key(dimId: String, fieldId: String): String = "$dimId/$fieldId"

        /** 旧版本按 d0.f1 这种下标存，读盘时转成 id */
        private val LEGACY_KEY = Regex("^d(\\d+)\\.f(\\d+)$")

        fun migrateKey(key: String): String {
            val m = LEGACY_KEY.find(key) ?: return key
            // 老数据一定是按默认十二维度存的，用默认表还原 id
            val dim = AnalysisSchema.DEFAULT.dimensions.getOrNull(m.groupValues[1].toInt())
                ?: return ""
            val field = dim.fields.getOrNull(m.groupValues[2].toInt()) ?: return ""
            return key(dim.id, field.id)
        }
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

    /** 只在第一次调用时读盘；两个入口同时启动也不会读两次 */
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
                val values = p.values.orEmpty()
                    .mapKeys { AnalysisDraft.migrateKey(it.key) }
                    .filterKeys { it.isNotBlank() }
                _draft.value = AnalysisDraft(
                    startedAt = p.startedAt,
                    page = p.page.coerceAtLeast(0),
                    values = values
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

    fun setValue(dimId: String, fieldId: String, text: String) {
        val cur = _draft.value
        if (!cur.active) return
        if (cur.value(dimId, fieldId) == text) return
        _draft.value = cur.with(dimId, fieldId, text)
        persist()
    }

    fun setPage(page: Int) {
        val cur = _draft.value
        if (!cur.active) return
        val p = page.coerceAtLeast(0)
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
