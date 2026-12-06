package com.qionevale.seagullthinking.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.qionevale.seagullthinking.R
import com.qionevale.seagullthinking.SeagullApp
import com.qionevale.seagullthinking.data.AnalysisDraft
import com.qionevale.seagullthinking.data.AnalysisSaver
import com.qionevale.seagullthinking.data.AppSettings
import com.qionevale.seagullthinking.data.Dimensions
import com.qionevale.seagullthinking.ui.MainActivity
import com.qionevale.seagullthinking.ui.SeagullTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** 悬浮窗的启停入口 */
object OverlayController {

    fun canDraw(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    /** 有进行中的分析、开关打开、并且拿到了悬浮窗权限，才真正起服务 */
    fun sync(context: Context, sessionActive: Boolean, enabled: Boolean) {
        if (sessionActive && enabled && canDraw(context)) start(context) else stop(context)
    }

    fun start(context: Context) {
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, OverlayService::class.java)
            )
        }
    }

    fun stop(context: Context) {
        runCatching { context.stopService(Intent(context, OverlayService::class.java)) }
    }
}

/**
 * 悬浮窗服务。
 *
 * 状态只有两个：
 * 1. 收着 —— 屏幕上挂一颗海鸥按钮，只在我们的 App 退到后台（也就是你在看别人的广告）时出现；
 * 2. 展开 —— 点海鸥按钮，直接在当前位置铺开一块分析面板。
 *
 * 面板是 WindowManager 上的一个可聚焦窗口，里面是 Compose 写的表单，
 * 所以你可以一边看广告一边在面板里打字，不会切走、不会盖住整个屏幕；
 * 面板外面点一下照样能操作下面的 App（FLAG_NOT_TOUCH_MODAL）。
 * 面板高度只占屏幕上半部分，输入法从下面弹出来不会挡住输入框。
 */
class OverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var app: SeagullApp
    private var wm: WindowManager? = null

    private var bubble: GullBubbleView? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    private var panel: FrameLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var panelHost: OverlayHost? = null

    private val settingsState = MutableStateFlow(AppSettings())
    private val draftState = MutableStateFlow(AnalysisDraft())
    private val savingState = MutableStateFlow(false)

    private var appForeground = false
    private var panelOpen = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        app = applicationContext as SeagullApp
        startAsForeground()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        attachBubble()
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // 屏幕尺寸变了，面板参数跟着失效，先收起来让用户再点一次
        closePanel()
        bubble?.let { v ->
            bubbleParams?.let { lp ->
                lp.x = resources.displayMetrics.widthPixels - dp(72)
                lp.y = dp(160)
                runCatching { wm?.updateViewLayout(v, lp) }
            }
        }
    }

    override fun onDestroy() {
        closePanel()
        detachBubble()
        scope.cancel()
        super.onDestroy()
    }

    // ---------------- 状态 ----------------

    private fun observeState() {
        scope.launch {
            AppPresence.foreground.collect { fg ->
                appForeground = fg
                // 回到我们自己的 App 就用 App 里的分析页，面板收起来
                if (fg) closePanel()
                updateBubbleVisibility()
            }
        }
        scope.launch {
            app.container.draft.draft.collect { draft ->
                draftState.value = draft
                bubble?.apply {
                    progress = draft.filledFields.toFloat() / Dimensions.fieldCount
                    badge = draft.filledFields
                }
                // 在别处保存 / 放弃了这次分析，面板也跟着收
                if (!draft.active && panelOpen) closePanel()
            }
        }
        scope.launch {
            app.container.settings.flow.collect { s ->
                settingsState.value = s
                bubble?.accent = s.accent.argb.toInt()
            }
        }
    }

    // ---------------- 海鸥按钮 ----------------

    private fun attachBubble() {
        if (bubble != null) return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - dp(72)
            y = resources.displayMetrics.heightPixels / 3
        }
        val view = GullBubbleView(this).apply {
            // 点一下就在原地铺开面板，不再跳回 App
            onTap = { openPanel() }
            onDrag = { dx, dy -> moveBubble(dx, dy) }
        }
        bubbleParams = p
        bubble = view
        runCatching { wm?.addView(view, p) }
        updateBubbleVisibility()
    }

    private fun detachBubble() {
        val view = bubble ?: return
        runCatching { wm?.removeView(view) }
        bubble = null
        bubbleParams = null
    }

    private fun moveBubble(dx: Float, dy: Float) {
        val lp = bubbleParams ?: return
        val view = bubble ?: return
        lp.x = (lp.x + dx.toInt()).coerceIn(0, resources.displayMetrics.widthPixels - dp(60))
        lp.y = (lp.y + dy.toInt()).coerceIn(0, resources.displayMetrics.heightPixels - dp(90))
        runCatching { wm?.updateViewLayout(view, lp) }
    }

    private fun updateBubbleVisibility() {
        val visible = !appForeground && !panelOpen
        bubble?.visibility = if (visible) android.view.View.VISIBLE else android.view.View.GONE
    }

    // ---------------- 分析面板 ----------------

    private fun openPanel() {
        if (panelOpen) return
        val store = app.container.draft
        if (!store.draft.value.active) store.start()

        val host = OverlayHost().also {
            runCatching { it.create() }
        }
        val compose = ComposeView(this).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool
            )
            setViewTreeLifecycleOwner(host)
            setViewTreeViewModelStoreOwner(host)
            setViewTreeSavedStateRegistryOwner(host)
            setContent {
                val settings by settingsState.collectAsState()
                val draft by draftState.collectAsState()
                val saving by savingState.collectAsState()
                SeagullTheme(settings) {
                    AnalysisPanelContent(
                        draft = draft,
                        saving = saving,
                        onValue = { d, f, t -> app.container.draft.setValue(d, f, t) },
                        onPage = { p -> app.container.draft.setPage(p) },
                        onSave = { saveFromPanel() },
                        onCollapse = { closePanel() },
                        onDrag = { dx, dy -> movePanel(dx, dy) }
                    )
                }
            }
        }

        val view = PanelContainer(this).apply {
            isFocusable = true
            isFocusableInTouchMode = true
            onBack = { closePanel() }
            addView(
                compose,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        val lp = buildPanelParams()
        panel = view
        panelParams = lp
        panelHost = host
        val added = runCatching { wm?.addView(view, lp) }.isSuccess
        if (!added) {
            panel = null
            panelParams = null
            panelHost = null
            runCatching { host.destroy() }
            toast("悬浮窗没能打开，检查一下「显示在其他应用上层」权限")
            return
        }
        panelOpen = true
        updateBubbleVisibility()
        // 不主动抢焦点：面板先「贴」在广告上面，视频该播还播；
        // 等手指点进某个输入框，窗口才拿焦点弹键盘。
    }

    private fun closePanel() {
        if (!panelOpen && panel == null) return
        panelOpen = false
        panel?.let { v -> runCatching { wm?.removeView(v) } }
        panel = null
        panelParams = null
        runCatching { panelHost?.destroy() }
        panelHost = null
        updateBubbleVisibility()
    }

    private fun buildPanelParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val dm = resources.displayMetrics
        val width = (dm.widthPixels - dp(20)).coerceAtLeast(dp(220))
        // 只占上半屏：输入法从底部弹出时不会盖住输入框
        val height = (dm.heightPixels * PANEL_HEIGHT_RATIO).toInt()
            .coerceIn(dp(260), dp(560))
            .coerceAtMost(dm.heightPixels - dp(120))
        return WindowManager.LayoutParams(
            width,
            height,
            type,
            // 可聚焦（要打字），但面板以外的触摸继续传给下面的 App
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(10)
            y = statusBarHeight() + dp(6)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED
        }
    }

    private fun movePanel(dx: Float, dy: Float) {
        val lp = panelParams ?: return
        val view = panel ?: return
        val dm = resources.displayMetrics
        lp.x = (lp.x + dx).toInt().coerceIn(0, (dm.widthPixels - lp.width).coerceAtLeast(0))
        lp.y = (lp.y + dy).toInt().coerceIn(0, (dm.heightPixels - lp.height).coerceAtLeast(0))
        runCatching { wm?.updateViewLayout(view, lp) }
    }

    private fun saveFromPanel() {
        if (savingState.value) return
        val draft = draftState.value
        if (draft.filledFields == 0) {
            toast("至少写一个字段再保存")
            return
        }
        savingState.value = true
        scope.launch {
            runCatching { AnalysisSaver.save(app.container.db, draft) }
                .onSuccess {
                    savingState.value = false
                    toast("已存入「记录」")
                    closePanel()
                    stopSelf()
                }
                .onFailure {
                    savingState.value = false
                    toast("保存失败：${it.message}")
                }
        }
    }

    // ---------------- 杂项 ----------------

    private fun toast(text: String) {
        runCatching { Toast.makeText(this, text, Toast.LENGTH_SHORT).show() }
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(24)
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun startAsForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL,
                "广告分析悬浮窗",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "分析进行中，切到别的 App 时可以随时打开小面板填"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_gull)
            .setContentTitle("广告分析进行中")
            .setContentText("切到有广告的 App，点海鸥就在当前屏幕上填")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(open)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    companion object {
        const val ACTION_STOP = "com.qionevale.seagullthinking.overlay.STOP"
        private const val CHANNEL = "overlay_analysis"
        private const val NOTIF_ID = 4101

        /** 面板高度占屏幕的比例 */
        private const val PANEL_HEIGHT_RATIO = 0.48f
    }
}

/** 面板窗口不是 Activity，返回键不会有人处理，这里自己吃掉：收起面板 */
private class PanelContainer(context: Context) : FrameLayout(context) {

    var onBack: (() -> Unit)? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            onBack?.invoke()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
