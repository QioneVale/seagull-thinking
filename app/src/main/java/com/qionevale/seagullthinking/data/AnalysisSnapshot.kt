package com.qionevale.seagullthinking.data

/**
 * 一条记录里的一个维度快照（用于详情页和导出）。
 *
 * 名字优先用记录里存下来的；早期版本没有快照，就按默认十二维度还原 ——
 * 不能用「当前设置里的维度」，因为用户可能早就把它删了。
 */
data class DimSnapshot(
    val dimIndex: Int,
    val title: String,
    val subtitle: String,
    val items: List<AnalysisAnswer>
) {
    val heading: String get() = "${dimIndex + 1}. $title"
    val caption: String get() = subtitle.takeIf { it.isNotBlank() }?.let { "（$it）" }.orEmpty()
}

/** 按维度分组，顺序按保存时的 dimIndex */
fun List<AnalysisAnswer>.toDimSnapshots(): List<DimSnapshot> =
    groupBy { it.dimIndex }
        .toSortedMap()
        .map { (index, list) ->
            val sorted = list.sortedBy { it.fieldIndex }
            val first = sorted.first()
            val fallback = AnalysisSchema.DEFAULT.dimensions.getOrNull(index)
            DimSnapshot(
                dimIndex = index,
                title = first.dimTitle.ifBlank { fallback?.title ?: "维度 ${index + 1}" },
                subtitle = first.dimSubtitle.ifBlank { fallback?.subtitle.orEmpty() },
                items = sorted
            )
        }

/** 维度显示名：先看快照，再退回默认十二维度 */
fun AnalysisAnswer.displayDimTitle(): String =
    dimTitle.ifBlank {
        AnalysisSchema.DEFAULT.dimensions.getOrNull(dimIndex)?.title ?: "维度 ${dimIndex + 1}"
    }

/** 字段显示名：先看快照，再退回默认十二维度 */
fun AnalysisAnswer.displayFieldName(): String =
    fieldName.ifBlank {
        AnalysisSchema.DEFAULT.dimensions.getOrNull(dimIndex)
            ?.fields?.getOrNull(fieldIndex)?.name
            ?: "字段 ${fieldIndex + 1}"
    }
