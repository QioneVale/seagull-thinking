package com.qionevale.seagullthinking.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.view.inputmethod.InputMethodManager
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.qionevale.seagullthinking.data.AnalysisDraft
import com.qionevale.seagullthinking.data.AnalysisSchema
import kotlin.math.abs

/**
 * 悬浮在别人 App 上面的分析小面板。
 *
 * 之前这层是 Compose 写的，但 Compose 挂在 WindowManager 上要靠
 * ViewTreeLifecycleOwner / WindowRecomposer 一整套东西，在部分机型上
 * 组合根本不会启动，结果就是「海鸥按钮没了、面板却一片空白」。
 * 换成原生 View 之后不再依赖任何生命周期桥接，输入框、输入法、
 * 焦点、测量都走系统最常规的路径。
 *
 * 用法：service 建好实例后 addView 到 WindowManager，
 * 之后每次草稿变化调 [render] 就够了。
 */
internal class AnalysisPanelView(context: Context) : FrameLayout(context) {

    var onValue: ((String, String, String) -> Unit)? = null
    var onPage: ((Int) -> Unit)? = null
    var onSave: (() -> Unit)? = null
    var onCollapse: (() -> Unit)? = null
    var onDrag: ((Float, Float) -> Unit)? = null

    /** 第一次按到面板时回调，service 借它把窗口从「不抢焦点」切成「可输入」 */
    var onFirstTouch: (() -> Unit)? = null

    private var firstTouchSent = false

    private val density = resources.displayMetrics.density
    private fun dp(v: Float): Float = v * density
    private fun dpi(v: Float): Int = (v * density).toInt()

    // ---- 主题色（applyTheme 里更新） ----
    private var accent = 0xFF1F6FEB.toInt()
    private var dark = false
    private var cardColor = Color.WHITE
    private var inkColor = 0xFF101828.toInt()
    private var mutedColor = 0xFF667085.toInt()
    private var fieldColor = 0xFFEDEFF4.toInt()
    private var outlineColor = 0xFFD7DBE3.toInt()

    private val card = LinearLayout(context)
    private val header = LinearLayout(context)
    private val titleTv = TextView(context)
    private val captionTv = TextView(context)
    private val pageTv = TextView(context)
    private val filledTv = TextView(context)
    private val collapseBtn = TextView(context)
    private val scroll = ScrollView(context)
    private val content = LinearLayout(context)
    private val divider1 = View(context)
    private val divider2 = View(context)
    private val prevBtn = TextView(context)
    private val nextBtn = TextView(context)
    private val saveBtn = TextView(context)

/** 当前这套维度（用户在设置里改了要跟着变） */
    private var schema: AnalysisSchema = AnalysisSchema.DEFAULT

    /** 当前展示的是第几页；-1 表示还没渲染过 */
    private var page = -1

    /** 字段视图是按哪一页建出来的；与 [page] 不同就得重建 */
    private var builtPage = -1

    /** 主题是否已经刷过一次（默认色可能恰好等于设置色，不能只比颜色） */
    private var themed = false

    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false
    private val touchSlop = dp(8f)

    init {
        // 窗口切到可聚焦后，根 view 得能拿到焦点，返回键才有人收
        isFocusable = true
        isFocusableInTouchMode = true
        build()
        applyTheme(accent, false)
    }

    // ================= 搭结构 =================

    private fun build() {
        card.orientation = LinearLayout.VERTICAL
        card.background = cardBg()
        addView(card, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // ---- 顶栏：标题 / 页数 / 收起，整块可拖动 ----
        header.orientation = LinearLayout.HORIZONTAL
        header.gravity = Gravity.CENTER_VERTICAL
        header.setPadding(dpi(16f), dpi(12f), dpi(10f), dpi(10f))
        header.setOnTouchListener { _, e -> handleHeaderTouch(e) }

        val left = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        titleTv.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(typeface, Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        captionTv.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        left.addView(titleTv)
        left.addView(
            captionTv,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dpi(2f) }
        )
        header.addView(left, LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))

        val right = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
        }
        pageTv.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, Typeface.BOLD)
            gravity = Gravity.END
        }
        filledTv.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            gravity = Gravity.END
        }
        right.addView(pageTv, LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        right.addView(
            filledTv,
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dpi(2f) }
        )
        header.addView(right)

        collapseBtn.apply {
            text = "▼"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            isClickable = true
            setOnClickListener { onCollapse?.invoke() }
        }
        header.addView(
            collapseBtn,
            LinearLayout.LayoutParams(dpi(32f), dpi(32f)).apply { marginStart = dpi(8f) }
        )

        card.addView(header, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        card.addView(divider(divider1))

        // ---- 中间：可滚动的字段区 ----
        scroll.isFillViewport = true
        scroll.overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        content.orientation = LinearLayout.VERTICAL
        content.setPadding(dpi(16f), dpi(12f), dpi(16f), dpi(12f))
        scroll.addView(
            content,
            FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
        )
        card.addView(scroll, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))

        card.addView(divider(divider2))

        // ---- 底栏：上一页 / 下一页 / 保存 ----
        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpi(14f), dpi(10f), dpi(14f), dpi(10f))
        }
        prevBtn.text = "上一页"
        prevBtn.setOnClickListener { if (page > 0) onPage?.invoke(page - 1) }
        nextBtn.text = "下一页"
        nextBtn.setOnClickListener {
            if (page < schema.count - 1) onPage?.invoke(page + 1)
        }
        saveBtn.text = "保存"
        saveBtn.setOnClickListener { onSave?.invoke() }

        listOf(prevBtn, nextBtn, saveBtn).forEach {
            it.gravity = Gravity.CENTER
            it.isClickable = true
            it.setPadding(dpi(16f), dpi(9f), dpi(16f), dpi(9f))
        }
        footer.addView(prevBtn)
        footer.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        footer.addView(nextBtn)
        footer.addView(saveBtn)
        card.addView(footer, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    private fun divider(v: View): View = v.apply {
        layoutParams = LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, maxOf(1, dpi(1f)))
    }

    private fun cardBg(): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(20f)
        setColor(cardColor)
        setStroke(maxOf(1, dpi(1f)), outlineColor)
    }

    private fun pill(fill: Int): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(999f)
        setColor(fill)
    }

    private fun ripple(fill: Int): RippleDrawable = RippleDrawable(
        ColorStateList.valueOf(if (dark) 0x33FFFFFF else 0x1F000000),
        pill(fill),
        null
    )

    private fun fieldBg(): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(12f)
        setColor(fieldColor)
        setStroke(maxOf(1, dpi(1f)), outlineColor)
    }

    // ================= 主题 =================

    fun applyTheme(accentColor: Int, isDark: Boolean) {
        if (themed && accent == accentColor && dark == isDark) return
        themed = true
        accent = accentColor
        dark = isDark
        cardColor = if (isDark) 0xFF161C24.toInt() else Color.WHITE
        inkColor = if (isDark) 0xFFE6EDF3.toInt() else 0xFF101828.toInt()
        mutedColor = if (isDark) 0xFF97A2B0.toInt() else 0xFF667085.toInt()
        fieldColor = if (isDark) 0xFF222A35.toInt() else 0xFFEDEFF4.toInt()
        outlineColor = if (isDark) 0xFF2E3844.toInt() else 0xFFD7DBE3.toInt()

        card.background = cardBg()
        titleTv.setTextColor(inkColor)
        captionTv.setTextColor(mutedColor)
        pageTv.setTextColor(accent)
        filledTv.setTextColor(mutedColor)
        collapseBtn.setTextColor(inkColor)
        collapseBtn.background = ripple(fieldColor)

        prevBtn.background = ripple(fieldColor)
        prevBtn.setTextColor(inkColor)
        nextBtn.background = ripple(accent)
        nextBtn.setTextColor(Color.WHITE)
        saveBtn.background = ripple(accent)
        saveBtn.setTextColor(Color.WHITE)

        divider1.setBackgroundColor(outlineColor)
        divider2.setBackgroundColor(outlineColor)
        // 字段颜色也变了，下次 render 重建
        builtPage = -1
    }

    // ================= 渲染 =================

    fun render(draft: AnalysisDraft, schema: AnalysisSchema, saving: Boolean) {
        if (schema.count == 0) return
        val changed = this.schema !== schema
        this.schema = schema
        if (changed) builtPage = -1

        val lastIndex = (schema.count - 1).coerceAtLeast(0)
        val p = draft.page.coerceIn(0, lastIndex)
        if (p != page || builtPage != p) {
            page = p
            rebuildFields(draft)
        }

        val dim = schema.dimension(page)
        titleTv.text = dim.heading
        captionTv.text = dim.caption
        pageTv.text = "${page + 1}/${schema.count}"
        filledTv.text = "已填 ${draft.filledFields(schema)}/${schema.fieldCount}"

        prevBtn.alpha = if (page > 0) 1f else 0.4f
        prevBtn.isEnabled = page > 0

        val last = page == lastIndex
        nextBtn.visibility = if (last) GONE else VISIBLE
        saveBtn.visibility = if (last) VISIBLE else GONE
        saveBtn.text = if (saving) "保存中…" else "保存"
        saveBtn.isEnabled = !saving
        saveBtn.alpha = if (saving) 0.6f else 1f
    }

    private fun rebuildFields(draft: AnalysisDraft) {
        content.removeAllViews()
        if (schema.count == 0) {
            builtPage = page
            return
        }
        val dim = schema.dimension(page.coerceIn(0, schema.count - 1))

        dim.fields.forEachIndexed { index, field ->
            val label = TextView(context).apply {
                text = field.name
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setTextColor(inkColor)
                setTypeface(typeface, Typeface.BOLD)
            }
            content.addView(
                label,
                LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                    .apply { if (index > 0) topMargin = dpi(14f) }
            )

            val input = EditText(context).apply {
                hint = field.placeholder
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setTextColor(inkColor)
                setHintTextColor(
                    Color.argb(
                        0xB3,
                        Color.red(mutedColor),
                        Color.green(mutedColor),
                        Color.blue(mutedColor)
                    )
                )
                background = fieldBg()
                setPadding(dpi(12f), dpi(10f), dpi(12f), dpi(10f))
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                minLines = 1
                maxLines = 4
                isSingleLine = false
                setText(draft.value(dim, field))
                setSelection(text.length)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        onValue?.invoke(dim.id, field.id, s?.toString().orEmpty())
                    }
                })
            }
            content.addView(
                input,
                LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = dpi(4f) }
            )
        }
        builtPage = page
        scroll.scrollTo(0, 0)
    }

    // ================= 拖动标题栏 =================

    private fun handleHeaderTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = e.rawX
                downY = e.rawY
                lastX = downX
                lastY = downY
                dragging = false
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging && (abs(e.rawX - downX) > touchSlop || abs(e.rawY - downY) > touchSlop)) {
                    dragging = true
                }
                if (dragging) {
                    val dx = e.rawX - lastX
                    val dy = e.rawY - lastY
                    lastX = e.rawX
                    lastY = e.rawY
                    onDrag?.invoke(dx, dy)
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragging = false
                return true
            }
        }
        return false
    }

    /** 窗口刚从不可聚焦切成可聚焦时，输入法不一定自己弹，这里补一脚 */
    fun showKeyboardIfNeeded() {
        val target = findFocusedInput(this) ?: return
        val ime = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        ime?.showSoftInput(target, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun findFocusedInput(v: View): EditText? = when {
        v is EditText && v.hasFocus() -> v
        v is android.view.ViewGroup ->
            (0 until v.childCount).firstNotNullOfOrNull { findFocusedInput(v.getChildAt(it)) }
        else -> null
    }

    // ================= 触摸 =================

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!firstTouchSent && ev.actionMasked == MotionEvent.ACTION_DOWN) {
            firstTouchSent = true
            // 刚展开时窗口是不抢焦点的，广告该怎么播还怎么播；
            // 手指真的按到面板上了，才把窗口切成可聚焦，这时才弹输入法。
            onFirstTouch?.invoke()
        }
        return super.dispatchTouchEvent(ev)
    }

    // ================= 返回键 =================

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            onCollapse?.invoke()
            return true
        }
        return super.dispatchKeyEvent(event)
    }
}
