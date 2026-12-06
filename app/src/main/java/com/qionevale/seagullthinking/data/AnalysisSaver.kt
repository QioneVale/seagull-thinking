package com.qionevale.seagullthinking.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 把一份草稿落成一条记录。
 *
 * App 内的分析页和悬浮窗里的小面板都走这里，保证「草稿 → 记录」只有一份实现。
 */
object AnalysisSaver {

    suspend fun save(db: AppDatabase, d: AnalysisDraft): Long = withContext(Dispatchers.IO) {
        require(d.active) { "当前没有进行中的分析" }
        val now = System.currentTimeMillis()
        val watchedAt = d.startedAt
        val id = db.adRecordDao().insert(
            AdRecord(
                title = d.deriveTitle(),
                source = "MANUAL",
                ref = "",
                watchedAt = watchedAt,
                analysisDoneAt = now,
                dayKey = Fmt.dayKey(watchedAt)
            )
        )
        val rows = mutableListOf<AnalysisAnswer>()
        Dimensions.list.forEachIndexed { dimIndex, dim ->
            dim.fields.forEachIndexed { fieldIndex, _ ->
                val text = d.value(dimIndex, fieldIndex).trim()
                if (text.isNotBlank()) {
                    rows += AnalysisAnswer(
                        recordId = id,
                        dimIndex = dimIndex,
                        fieldIndex = fieldIndex,
                        content = text,
                        updatedAt = now
                    )
                }
            }
        }
        if (rows.isNotEmpty()) db.analysisAnswerDao().insertAll(rows)
        id
    }
}
