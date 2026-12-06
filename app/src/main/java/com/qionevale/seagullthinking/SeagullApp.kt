package com.qionevale.seagullthinking

import android.app.Application
import android.content.Context
import com.qionevale.seagullthinking.data.AppDatabase
import com.qionevale.seagullthinking.data.BiliImporter
import com.qionevale.seagullthinking.data.DraftStore
import com.qionevale.seagullthinking.data.Exporter
import com.qionevale.seagullthinking.data.PlayerController
import com.qionevale.seagullthinking.data.SettingsRepository
import com.qionevale.seagullthinking.overlay.AppPresence

class AppContainer(context: Context) {
    val db: AppDatabase = AppDatabase.get(context)
    val settings = SettingsRepository(context)
    val player = PlayerController(context, db.trackDao())
    val bili = BiliImporter(context)
    val exporter = Exporter(context, db)
    /** 广告分析草稿：App 内分析页和悬浮窗分析页共用 */
    val draft = DraftStore(context)
}

class SeagullApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // 悬浮窗要知道 App 什么时候退到后台
        AppPresence.install(this)
    }
}
