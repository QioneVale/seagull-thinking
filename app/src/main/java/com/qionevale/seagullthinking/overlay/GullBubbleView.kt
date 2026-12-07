package com.qionevale.seagullthinking.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.TypedValue
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

/**
 * 悬浮在别的 App 之上的海鸥按钮。
 *
 * 画风和首页那只海鸥一致：粗描边、平涂、圆头小眼、黄色喙带红点。
 * 外圈一圈进度弧表示这次分析填了多少。
 */
class GullBubbleView(context: Context) : View(context) {

    /** 已填比例 0..1，画成外圈进度弧 */
    var progress: Float = 0f
        set(value) {
            val v = value.coerceIn(0f, 1f)
            if (abs(v - field) > 0.001f) {
                field = v
                invalidate()
            }
        }

    /** 角标上的数字，0 表示不画 */
    var badge: Int = 0
        set(value) {
            if (value != field) {
                field = value
                invalidate()
            }
        }

    /** 主题色，用在进度弧和角标上 */
    var accent: Int = 0xFF1F6FEB.toInt()
        set(value) {
            if (value != field) {
                field = value
                invalidate()
            }
        }

    /** 手指拖动时回调，参数是相对按下位置的偏移（px） */
    var onDrag: ((Float, Float) -> Unit)? = null
    var onTap: (() -> Unit)? = null

    private val dp = { v: Float -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics) }
    private val radius = dp(27f)
    private val touchSlop = dp(8f)

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    private val ink = 0xFF2B2A33.toInt()
    private val white = 0xFFFDFEFF.toInt()
    private val beakYellow = 0xFFF2B33D.toInt()
    private val beakRed = 0xFFD9482B.toInt()
    private val fryGold = 0xFFF6C453.toInt()
    private val fryEdge = 0xFFD99A2B.toInt()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = (radius * 2 + dp(16f)).toInt()
        setMeasuredDimension(size, size)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.rawX
                downY = event.rawY
                lastX = downX
                lastY = downY
                dragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - lastX
                val dy = event.rawY - lastY
                if (!dragging && (abs(event.rawX - downX) > touchSlop || abs(event.rawY - downY) > touchSlop)) {
                    dragging = true
                }
                if (dragging) {
                    lastX = event.rawX
                    lastY = event.rawY
                    onDrag?.invoke(dx, dy)
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                if (!dragging) onTap?.invoke()
                dragging = false
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                dragging = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f

        // 底：白圆 + 墨线
        fill.color = white
        canvas.drawCircle(cx, cy, radius, fill)
        stroke.color = ink
        stroke.strokeWidth = dp(2.6f)
        canvas.drawCircle(cx, cy, radius, stroke)

        // 外圈进度弧
        if (progress > 0f) {
            stroke.color = accent
            stroke.strokeWidth = dp(4f)
            val r = radius + dp(5f)
            canvas.drawArc(RectF(cx - r, cy - r, cx + r, cy + r), -90f, 360f * progress, false, stroke)
        }

        // 海鸥脑袋
        val headR = radius * 0.52f
        val hx = cx - radius * 0.12f
        val hy = cy + radius * 0.02f
        fill.color = white
        canvas.drawCircle(hx, hy, headR, fill)
        stroke.color = ink
        stroke.strokeWidth = dp(2f)
        canvas.drawCircle(hx, hy, headR, stroke)

        // 喙
        val beak = Path().apply {
            moveTo(hx + headR * 0.72f, hy - headR * 0.34f)
            lineTo(hx + headR * 1.72f, hy + headR * 0.06f)
            lineTo(hx + headR * 0.70f, hy + headR * 0.34f)
            close()
        }
        fill.color = beakYellow
        canvas.drawPath(beak, fill)
        stroke.strokeWidth = dp(1.6f)
        canvas.drawPath(beak, stroke)
        fill.color = beakRed
        canvas.drawCircle(hx + headR * 1.05f, hy + headR * 0.14f, headR * 0.11f, fill)

        // 薯条
        val fry = Path().apply {
            moveTo(hx + headR * 1.35f, hy - headR * 0.42f)
            lineTo(hx + headR * 2.25f, hy - headR * 0.16f)
            lineTo(hx + headR * 2.16f, hy + headR * 0.10f)
            lineTo(hx + headR * 1.28f, hy - headR * 0.16f)
            close()
        }
        fill.color = fryGold
        canvas.drawPath(fry, fill)
        stroke.color = fryEdge
        stroke.strokeWidth = dp(1.2f)
        canvas.drawPath(fry, stroke)

        // 眼睛
        fill.color = ink
        canvas.drawCircle(hx + headR * 0.22f, hy - headR * 0.20f, headR * 0.16f, fill)

        // 角标：已填字段数
        if (badge > 0) {
            val br = dp(10f)
            val bx = cx + radius * 0.72f
            val by = cy - radius * 0.72f
            fill.color = accent
            canvas.drawCircle(bx, by, br, fill)
            stroke.color = white
            stroke.strokeWidth = dp(1.5f)
            canvas.drawCircle(bx, by, br, stroke)
            val text = if (badge > 99) "99+" else badge.toString()
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = white
                textSize = dp(10f)
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }
            canvas.drawText(text, bx, by + dp(3.6f), tp)
        }
    }
}
