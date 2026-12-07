package com.qionevale.seagullthinking.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** 一条广告记录 */
@Entity(tableName = "ad_records")
data class AdRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** MANUAL=自己在别的 App 里看到广告后回来分析 */
    val source: String,
    /** 旧版本留下的素材引用，新流程里为空 */
    val ref: String,
    /** 看到广告、开始分析的时刻 */
    val watchedAt: Long,
    /** 分析写完的时刻 */
    val analysisDoneAt: Long? = null,
    val note: String = "",
    val noteAt: Long? = null,
    /** yyyy-MM-dd，用于按天分组 */
    val dayKey: String
)

/**
 * 一条分析里某个字段的答案。
 *
 * dimIndex / fieldIndex 是保存那一刻的位置，只用来排序；
 * 真正的名字存在 dimTitle / fieldName 里当快照 —— 用户以后怎么改维度，
 * 旧记录都还按当时的叫法显示，不会串位。
 * 早期版本没有快照列，读出来是空串，按默认十二维度还原。
 */
@Entity(tableName = "analysis_answers", indices = [Index("recordId")])
data class AnalysisAnswer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordId: Long,
    /** 第几维，0 起 */
    val dimIndex: Int,
    /** 该维第几个字段，0 起 */
    val fieldIndex: Int,
    val content: String,
    val updatedAt: Long,
    /** 保存时的维度 id */
    @ColumnInfo(defaultValue = "") val dimId: String = "",
    /** 保存时的维度名，如「投放主体/推广标的」 */
    @ColumnInfo(defaultValue = "") val dimTitle: String = "",
    /** 保存时的维度说明 */
    @ColumnInfo(defaultValue = "") val dimSubtitle: String = "",
    /** 保存时的字段 id */
    @ColumnInfo(defaultValue = "") val fieldId: String = "",
    /** 保存时的字段名，如「投放主体」 */
    @ColumnInfo(defaultValue = "") val fieldName: String = ""
)

/** 旧版本的自由分析点（人群/场景/…），保留只为不丢老记录 */
@Entity(tableName = "analysis_items", indices = [Index("recordId")])
data class AnalysisItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordId: Long,
    val orderIndex: Int,
    val label: String,
    val content: String,
    val updatedAt: Long
)

/**
 * 明志墙上的一句话。
 * 位置用相对比例保存，换机型也不会跑位；字号用 scale 表示相对 18sp 的倍数。
 * fontKey / bold / italic 为后加的可空列，旧数据读出来是 null，按默认样式渲染。
 */
@Entity(tableName = "quotes")
data class Quote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val xRatio: Float,
    val yRatio: Float,
    val scale: Float = 1f,
    /** 0 表示跟随主题色 */
    val colorArgb: Int = 0,
    val createdAt: Long,
    /** system / serif / mono / cursive */
    val fontKey: String? = null,
    val bold: Boolean? = null,
    val italic: Boolean? = null
) {
    val fontFamily: String get() = fontKey ?: "serif"
    val isBold: Boolean get() = bold == true
    val isItalic: Boolean get() = italic == true
    val fontSizeSp: Float get() = 18f * scale
}

@Entity(tableName = "music_modes")
data class MusicMode(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val coverPath: String? = null,
    val createdAt: Long
)

@Entity(tableName = "tracks", indices = [Index("modeId")])
data class Track(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val modeId: Long,
    val title: String,
    /** file:// / content:// */
    val uri: String,
    val durationMs: Long = 0,
    /** 完整听完的次数 */
    val playCount: Int = 0,
    /** 累计收听毫秒 */
    val listenedMs: Long = 0,
    val addedAt: Long
)

/** 记录页展开的一条广告 + 它的分析项 */
data class RecordWithAnalysis(
    val record: AdRecord,
    val items: List<AnalysisItem>
)
