package com.qionevale.seagullthinking.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 把一份草稿落成一条记录。
 *
 * App 内的分析页和悬浮窗里的小面板都走这里，保证「草稿 → 记录」只有一份实现。
 * 保存时把维度名、字段名一起写进记录当快照：用户以后在设置里改维度，
 * 这条记录还是按当时的样子显示。
 */
object AnalysisSaver {

    suspend fun save(db: AppDatabase, d: AnalysisDraft, schema: AnalysisSchema): Long =
        withContext(Dispatchers.IO) {
            require(d.active) { "当前没有进行中的分析" }
            val now = System.currentTimeMillis()
            val watchedAt = d.startedAt
            val id = db.adRecordDao().insert(
                AdRecord(
                    title = d.deriveTitle(schema),
                    source = "MANUAL",
                    ref = "",
                    watchedAt = watchedAt,
                    analysisDoneAt = now,
                    dayKey = Fmt.dayKey(watchedAt)
                )
            )

            val rows = mutableListOf<AnalysisAnswer>()
            schema.dimensions.forEachIndexed { dimIndex, dim ->
                dim.fields.forEachIndexed { fieldIndex, field ->
                    val text = d.value(dim, field).trim()
                    if (text.isNotBlank()) {
                        rows += AnalysisAnswer(
                            recordId = id,
                            dimIndex = dimIndex,
                            fieldIndex = fieldIndex,
                            content = text,
                            updatedAt = now,
                            dimId = dim.id,
                            dimTitle = dim.title,
                            dimSubtitle = dim.subtitle,
                            fieldId = field.id,
                            fieldName = field.name
                        )
                    }
                }
            }
            if (rows.isNotEmpty()) db.analysisAnswerDao().insertAll(rows)
            id
        }
}
