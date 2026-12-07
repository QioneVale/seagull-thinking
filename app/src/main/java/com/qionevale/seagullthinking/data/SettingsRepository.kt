package com.qionevale.seagullthinking.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "seagull_settings")

enum class Accent(val id: String, val label: String, val argb: Long) {
    OCEAN("ocean", "海蓝", 0xFF1F6FEB),
    AMBER("amber", "琥珀", 0xFFB4801B),
    MOSS("moss", "苔绿", 0xFF3E7C59),
    PLUM("plum", "酒红", 0xFF9E3B52),
    INK("ink", "藏青", 0xFF2B3A67),
    CLAY("clay", "暮橙", 0xFFC85F35);

    companion object {
        fun of(id: String?): Accent = entries.firstOrNull { it.id == id } ?: OCEAN
    }
}

enum class DarkPref(val id: String, val label: String) {
    LIGHT("light", "浅色"), DARK("dark", "深色"), SYSTEM("system", "跟随系统");

    companion object {
        fun of(id: String?): DarkPref = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

enum class FontPref(val id: String, val label: String) {
    SYSTEM("system", "系统"), SERIF("serif", "衬线"), MONO("mono", "等宽");

    companion object {
        fun of(id: String?): FontPref = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

data class AppSettings(
    val accent: Accent = Accent.OCEAN,
    val dark: DarkPref = DarkPref.SYSTEM,
    val font: FontPref = FontPref.SYSTEM,
    val fontScale: Float = 1.0f,
    val backgroundPath: String? = null,
    val cardRound: Boolean = true,
    val dailyTarget: Int = 3,
    val biliCookie: String = "",
    val exportTreeUri: String? = null,
    val autoNext: Boolean = true,
    /** 离开 App 后是否自动弹出广告分析悬浮窗 */
    val overlayEnabled: Boolean = true,
    /** 已经"叼回窝里"过的最后一条记录 id；比它新的记录还没在首页表演过 */
    val celebratedRecord: Long = 0L,
    /** 广告分析要填的维度，用户可以在设置里改 */
    val schema: AnalysisSchema = AnalysisSchema.DEFAULT
)

class SettingsRepository(private val context: Context) {
    private val gson = Gson()

    private object Keys {
        val ACCENT = stringPreferencesKey("accent")
        val DARK = stringPreferencesKey("dark")
        val FONT = stringPreferencesKey("font")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val BACKGROUND = stringPreferencesKey("background")
        val CARD_ROUND = booleanPreferencesKey("card_round")
        val DAILY_TARGET = intPreferencesKey("daily_target")
        val BILI_COOKIE = stringPreferencesKey("bili_cookie")
        val EXPORT_TREE = stringPreferencesKey("export_tree")
        val AUTO_NEXT = booleanPreferencesKey("auto_next")
        val OVERLAY = booleanPreferencesKey("overlay_enabled")
        val CELEBRATED = longPreferencesKey("celebrated_record")
        val SCHEMA = stringPreferencesKey("analysis_schema")
    }

    val flow: Flow<AppSettings> = context.settingsStore.data.map { p ->
        AppSettings(
            accent = Accent.of(p[Keys.ACCENT]),
            dark = DarkPref.of(p[Keys.DARK]),
            font = FontPref.of(p[Keys.FONT]),
            fontScale = p[Keys.FONT_SCALE] ?: 1.0f,
            backgroundPath = p[Keys.BACKGROUND]?.takeIf { it.isNotBlank() },
            cardRound = p[Keys.CARD_ROUND] ?: true,
            dailyTarget = (p[Keys.DAILY_TARGET] ?: 3).coerceIn(1, 50),
            biliCookie = p[Keys.BILI_COOKIE] ?: "",
            exportTreeUri = p[Keys.EXPORT_TREE]?.takeIf { it.isNotBlank() },
            autoNext = p[Keys.AUTO_NEXT] ?: true,
            overlayEnabled = p[Keys.OVERLAY] ?: true,
            celebratedRecord = p[Keys.CELEBRATED] ?: 0L,
            schema = decodeSchema(p[Keys.SCHEMA])
        )
    }

    suspend fun setAccent(a: Accent) = edit { it[Keys.ACCENT] = a.id }
    suspend fun setDark(d: DarkPref) = edit { it[Keys.DARK] = d.id }
    suspend fun setFont(f: FontPref) = edit { it[Keys.FONT] = f.id }
    suspend fun setFontScale(v: Float) = edit { it[Keys.FONT_SCALE] = v }
    suspend fun setBackground(path: String?) = edit {
        if (path == null) it.remove(Keys.BACKGROUND) else it[Keys.BACKGROUND] = path
    }
    suspend fun setCardRound(v: Boolean) = edit { it[Keys.CARD_ROUND] = v }
    suspend fun setDailyTarget(v: Int) = edit { it[Keys.DAILY_TARGET] = v.coerceIn(1, 50) }
    suspend fun setBiliCookie(v: String) = edit { it[Keys.BILI_COOKIE] = v }
    suspend fun setExportTree(uri: String?) = edit {
        if (uri == null) it.remove(Keys.EXPORT_TREE) else it[Keys.EXPORT_TREE] = uri
    }
    suspend fun setAutoNext(v: Boolean) = edit { it[Keys.AUTO_NEXT] = v }
    suspend fun setOverlayEnabled(v: Boolean) = edit { it[Keys.OVERLAY] = v }
    suspend fun setCelebratedRecord(id: Long) = edit { it[Keys.CELEBRATED] = id }

    suspend fun setSchema(schema: AnalysisSchema) = edit {
        it[Keys.SCHEMA] = gson.toJson(schema.toDto())
    }

    /** 存的是精简化 JSON：只留 id / 名称 / 提示，序号每次读出来重排 */
    private fun decodeSchema(raw: String?): AnalysisSchema {
        if (raw.isNullOrBlank()) return AnalysisSchema.DEFAULT
        return runCatching {
            val dto = gson.fromJson(raw, SchemaDto::class.java)
                ?: return@runCatching AnalysisSchema.DEFAULT
            AnalysisSchema.normalize(dto.toSchema())
        }.getOrDefault(AnalysisSchema.DEFAULT)
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsStore.edit { block(it) }
    }

    // ---------------- schema <-> json ----------------

    private data class SchemaDto(val dimensions: List<DimDto>? = null)

    private data class DimDto(
        val id: String? = null,
        val title: String? = null,
        val subtitle: String? = null,
        val fields: List<FieldDto>? = null
    )

    private data class FieldDto(
        val id: String? = null,
        val name: String? = null,
        val placeholder: String? = null
    )

    private fun AnalysisSchema.toDto() = SchemaDto(
        dimensions = dimensions.map { d ->
            DimDto(
                id = d.id,
                title = d.title,
                subtitle = d.subtitle,
                fields = d.fields.map { f -> FieldDto(f.id, f.name, f.placeholder) }
            )
        }
    )

    private fun SchemaDto.toSchema(): AnalysisSchema = AnalysisSchema(
        dimensions = dimensions.orEmpty().mapIndexed { i, d ->
            Dimension(
                id = d.id.orEmpty(),
                number = i + 1,
                title = d.title.orEmpty(),
                subtitle = d.subtitle.orEmpty(),
                fields = d.fields.orEmpty().mapIndexed { j, f ->
                    DimField(
                        id = f.id.orEmpty(),
                        name = f.name.orEmpty(),
                        placeholder = f.placeholder.orEmpty()
                    )
                }
            )
        }
    )
}
