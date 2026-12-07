package com.qionevale.seagullthinking.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AdRecord::class,
        AnalysisAnswer::class,
        AnalysisItem::class,
        Quote::class,
        MusicMode::class,
        Track::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun adRecordDao(): AdRecordDao
    abstract fun analysisAnswerDao(): AnalysisAnswerDao
    abstract fun analysisItemDao(): AnalysisItemDao
    abstract fun quoteDao(): QuoteDao
    abstract fun musicModeDao(): MusicModeDao
    abstract fun trackDao(): TrackDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * 1 → 2：广告改成"素材库"直连，新增 ad_assets；
         * 语录支持字体/加粗/斜体，三列可空，旧数据不受影响。
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ad_assets` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`ref` TEXT NOT NULL, " +
                        "`addedAt` INTEGER NOT NULL, " +
                        "`lastPlayedAt` INTEGER NOT NULL, " +
                        "`playCount` INTEGER NOT NULL)"
                )
                db.execSQL("ALTER TABLE `quotes` ADD COLUMN `fontKey` TEXT")
                db.execSQL("ALTER TABLE `quotes` ADD COLUMN `bold` INTEGER")
                db.execSQL("ALTER TABLE `quotes` ADD COLUMN `italic` INTEGER")
            }
        }

        /**
         * 2 → 3：广告不再在 App 里播，改成十二维度分析。
         * 新增 analysis_answers；ad_assets（广告素材库）整套下线；analysis_items 留着放老记录。
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `analysis_answers` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`recordId` INTEGER NOT NULL, " +
                        "`dimIndex` INTEGER NOT NULL, " +
                        "`fieldIndex` INTEGER NOT NULL, " +
                        "`content` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_analysis_answers_recordId` " +
                        "ON `analysis_answers` (`recordId`)"
                )
                db.execSQL("DROP TABLE IF EXISTS `ad_assets`")
            }
        }

        /**
         * 3 → 4：维度可以自定义了。给 analysis_answers 补上保存时的名字快照，
         * 老数据留空串，读的时候按默认十二维度还原。
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf("dimId", "dimTitle", "dimSubtitle", "fieldId", "fieldName").forEach { col ->
                    db.execSQL(
                        "ALTER TABLE `analysis_answers` ADD COLUMN `$col` TEXT NOT NULL DEFAULT ''"
                    )
                }
            }
        }

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "seagull.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
