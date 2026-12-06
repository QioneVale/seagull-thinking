package com.qionevale.seagullthinking.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.qionevale.seagullthinking.R
import com.qionevale.seagullthinking.SeagullApp
import com.qionevale.seagullthinking.data.Dimensions
import com.qionevale.seagullthinking.ui.MainActivity
import com.qionevale.seagullthinking.ui.OverlayAnalysisActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
 * 气泡一直挂在 WindowManager 上，但只在我们的 App 退到后台时才显示出来——
 * 用户切到有广告的 App 就看到它，点一下拉起分析页。
 */
class OverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wm: WindowManager? = null
    private var bubble: GullBubbleView? = null
    private var params: WindowManager.LayoutParams? = null
    private var shown = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startAsForeground()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        attach()
        observeState()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        detach()
        scope.cancel()
        super.onDestroy()
    }

    private fun observeState() {
        val container = (applicationContext as SeagullApp).container
        scope.launch {
            AppPresence.foreground.collect { fg ->
                setShown(!fg)
            }
        }
        scope.launch {
            container.draft.draft.collect { draft ->
                val view = bubble ?: return@collect
                view.progress = draft.filledFields.toFloat() / Dimensions.fieldCount
                view.badge = draft.filledFields
            }
        }
        scope.launch {
            container.settings.flow.collect { s ->
                bubble?.accent = s.accent.argb.toInt()
            }
        }
    }

    private fun attach() {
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
            onTap = { openAnalysis() }
            onDrag = { dx, dy ->
                val lp = params
                if (lp != null) {
                    lp.x = (lp.x + dx.toInt()).coerceIn(0, resources.displayMetrics.widthPixels - dp(60))
                    lp.y = (lp.y + dy.toInt()).coerceIn(0, resources.displayMetrics.heightPixels - dp(90))
                    runCatching { wm?.updateViewLayout(this, lp) }
                }
            }
        }
        params = p
        bubble = view
        runCatching { wm?.addView(view, p) }
    }

    private fun detach() {
        val view = bubble ?: return
        runCatching { wm?.removeView(view) }
        bubble = null
        params = null
        shown = false
    }

    private fun setShown(visible: Boolean) {
        val view = bubble ?: return
        if (visible == shown) return
        shown = visible
        view.visibility = if (visible) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun openAnalysis() {
        val intent = Intent(this, OverlayAnalysisActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching { startActivity(intent) }
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun startAsForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL,
                "广告分析悬浮窗",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "分析进行中，切到别的 App 时显示海鸥按钮"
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
            .setContentText("切到有广告的 App，点海鸥按钮回来填")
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
    }
}
