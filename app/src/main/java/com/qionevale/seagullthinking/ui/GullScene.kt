package com.qionevale.seagullthinking.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.cos
import kotlin.math.sin

/**
 * 首页的海鸥场景。
 *
 * 画风参考乔舒亚·巴克曼（Joshua Barkman）《我能有什么坏心思呢》：
 * 粗墨线、平涂、低饱和的海岸色、圆头大眼、黄色喙上带一个红点。
 *
 * 场景：远处是码头，码头尽头有个薯条摊；近处是海岸的石头，石头上摆着鸟窝，
 * 鸟窝里放着一个薯条盒——海鸥叼回来的薯条就存在这儿。
 *
 * 动画：
 *  - 进首页：从码头飞来，落在石头旁，嘴里是空的；
 *  - 看完一条广告回来：叼着一根薯条飞回石头，把薯条放进鸟窝；
 *  - 再点它：扑棱着翅膀飞回码头去搞薯条。
 */

// ---- 设计坐标系：所有元素都画在 360 × 320 的虚拟画布上，再整体缩放到实际尺寸 ----
private const val DW = 360f
private const val DH = 320f
private const val HORIZON = 168f

/** 码头尽头（薯条摊）上空：海鸥飞走 / 飞来的起点 */
private const val DOCK_X = 102f
private const val DOCK_Y = 150f
private const val DOCK_SCALE = 0.42f

/** 石头上的落脚点：身体中心 */
private const val PERCH_X = 208f
private const val PERCH_Y = 195f

/** 鸟窝（薯条窝）中心 */
private const val NEST_X = 306f
private const val NEST_Y = 204f

private val INK = Color(0xFF2B2A33)
private val SKY_TOP = Color(0xFFF5EDDD)
private val SKY_BOTTOM = Color(0xFFDCE7EA)
private val SEA_TOP = Color(0xFFAFC6CE)
private val SEA_BOTTOM = Color(0xFF88A7B3)
private val SUN = Color(0xFFF7E0A6)
private val CLOUD = Color(0xFFFFFFFF)
private val WOOD = Color(0xFFB98E64)
private val WOOD_DARK = Color(0xFF8C694B)
private val WOOD_LIGHT = Color(0xFFD3AA80)
private val ROCK_A = Color(0xFFA39C91)
private val ROCK_B = Color(0xFF857F76)
private val ROCK_C = Color(0xFFBDB6AA)
private val ROCK_SHADE = Color(0xFF6E6860)
private val NEST = Color(0xFF9C7748)
private val NEST_DARK = Color(0xFF6D5232)
private val STRAW = Color(0xFFCBA66C)
private val CARTON = Color(0xFFD9482B)
private val GULL_WHITE = Color(0xFFFDFEFF)
private val WING_GREY = Color(0xFFB5BFC9)
private val WING_FAR = Color(0xFF9DA8B3)
private val WING_DARK = Color(0xFF3A3E45)
private val BEAK = Color(0xFFF2B33D)
private val BEAK_RED = Color(0xFFD9482B)
private val LEG = Color(0xFFE79A7B)
private val FRY = Color(0xFFF6C453)
private val FRY_EDGE = Color(0xFFD2942A)

private enum class Act { FlyIn, Perch, FlyToDock, FlyBack, DropFry }

@Composable
fun GullScene(
    modifier: Modifier = Modifier,
    /** 今日已经存进记录的广告分析条数，也就是窝里该有的薯条数 */
    done: Int,
    /** 有没有还没在首页"叼回窝"过的记录 */
    pendingReward: Boolean,
    /** 点海鸥：去分析下一条广告 */
    onGullClick: () -> Unit,
    /** 一根薯条已经放进窝里 */
    onRewardShown: () -> Unit
) {
    var act by remember { mutableStateOf(if (pendingReward) Act.FlyBack else Act.FlyIn) }
    val t = remember { Animatable(0f) }

    val infinite = rememberInfiniteTransition(label = "scene")
    val flap by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "flap"
    )
    val bob by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "bob"
    )
    val wave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "wave"
    )

    // 每个动作跑完就切到下一个状态
    LaunchedEffect(act) {
        when (act) {
            Act.FlyIn -> {
                t.snapTo(0f)
                t.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
                act = Act.Perch
            }

            Act.FlyBack -> {
                t.snapTo(0f)
                t.animateTo(1f, tween(1600, easing = FastOutSlowInEasing))
                act = Act.DropFry
            }

            Act.DropFry -> {
                t.snapTo(0f)
                t.animateTo(1f, tween(1300, easing = LinearEasing))
                onRewardShown()
                act = Act.Perch
            }

            Act.FlyToDock -> {
                t.snapTo(0f)
                t.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
                onGullClick()
            }

            Act.Perch -> t.snapTo(0f)
        }
    }

    val flying = act == Act.FlyIn || act == Act.FlyBack || act == Act.FlyToDock
    val rewardAnimating = act == Act.FlyBack || act == Act.DropFry
    val nestFries = (done - if (rewardAnimating) 1 else 0).coerceAtLeast(0)

    Canvas(
        modifier = modifier.pointerInput(act) {
            detectTapGestures {
                // 只有站在石头上（或刚落地）时点它才起飞
                if (act == Act.Perch || act == Act.FlyIn) act = Act.FlyToDock
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val s = minOf(w / DW, h / DH)
        val ox = (w - DW * s) / 2f
        val oy = (h - DH * s) / 2f

        withTransform({
            translate(ox, oy)
            scale(s, s, Offset.Zero)
        }) {
            drawSkyAndSea(wave)
            drawPier()
            drawFriesStand()
            drawRocks()
            drawNest(nestFries)
            drawRocksFront()

            val pose = poseFor(act, t.value, flap, bob)
            if (flying) drawGullFlying(pose) else drawGullStanding(pose)

            if (act == Act.DropFry && t.value > 0.35f) {
                // 薯条从喙尖落进鸟窝（画在海鸥上面，才不会被嘴挡住）
                val fall = ((t.value - 0.35f) / 0.45f).coerceIn(0f, 1f)
                val from = beakTipScene(pose)
                val to = Offset(NEST_X, NEST_Y - 16f)
                val p = Offset(
                    from.x + (to.x - from.x) * fall,
                    from.y + (to.y - from.y) * fall * fall
                )
                drawFry(
                    cx = p.x,
                    baseY = p.y + 12f,
                    length = 30f,
                    width = 9f,
                    angle = -80f + 70f * fall
                )
            }
        }
    }
}

private data class GullPose(
    val x: Float,
    val y: Float,
    val scale: Float,
    /** 1 朝右，-1 朝左 */
    val facing: Int,
    val flap: Float,
    val hasFry: Boolean,
    /** 0..1，弯腰把薯条往窝里送 */
    val bend: Float
)

private fun poseFor(act: Act, t: Float, flap: Float, bob: Float): GullPose {
    val ease = FastOutSlowInEasing.transform(t)
    return when (act) {
        Act.FlyIn -> flightPose(fromDock = true, p = ease, hasFry = false, flap = flap)
        Act.FlyBack -> flightPose(fromDock = true, p = ease, hasFry = true, flap = flap)
        Act.FlyToDock -> flightPose(fromDock = false, p = ease, hasFry = false, flap = flap)
        Act.DropFry -> {
            // 0~0.4 弯腰，0.35~0.8 薯条落进窝，0.8~1 起身
            val bend = when {
                t < 0.4f -> t / 0.4f
                t < 0.8f -> 1f
                else -> 1f - (t - 0.8f) / 0.2f
            }.coerceIn(0f, 1f)
            GullPose(
                x = PERCH_X,
                y = PERCH_Y + bob * 1.2f,
                scale = 1f,
                facing = 1,
                flap = 0f,
                hasFry = t < 0.35f,
                bend = bend
            )
        }

        Act.Perch -> GullPose(
            x = PERCH_X,
            y = PERCH_Y + bob * 1.2f,
            scale = 1f,
            facing = 1,
            flap = 0f,
            hasFry = false,
            bend = 0f
        )
    }
}

/** 码头 ⇄ 石头之间的一条弧线，越靠近码头越小 */
private fun flightPose(fromDock: Boolean, p: Float, hasFry: Boolean, flap: Float): GullPose {
    val startX = if (fromDock) DOCK_X else PERCH_X
    val startY = if (fromDock) DOCK_Y else PERCH_Y
    val startS = if (fromDock) DOCK_SCALE else 1f
    val endX = if (fromDock) PERCH_X else DOCK_X
    val endY = if (fromDock) PERCH_Y else DOCK_Y
    val endS = if (fromDock) 1f else DOCK_SCALE

    val ctrlX = (startX + endX) / 2f
    val ctrlY = minOf(startY, endY) - 56f
    val u = 1f - p
    val x = u * u * startX + 2f * u * p * ctrlX + p * p * endX
    val y = u * u * startY + 2f * u * p * ctrlY + p * p * endY
    val scale = startS + (endS - startS) * p
    val facing = if (fromDock) 1 else -1
    return GullPose(x, y, scale, facing, flap, hasFry, bend = 0f)
}

// ------------------------------------------------------------------ 场景

private fun DrawScope.drawSkyAndSea(wave: Float) {
    drawRect(
        Brush.verticalGradient(listOf(SKY_TOP, SKY_BOTTOM), startY = -300f, endY = HORIZON),
        topLeft = Offset(-400f, -300f),
        size = Size(DW + 800f, HORIZON + 300f)
    )
    drawRect(
        Brush.verticalGradient(listOf(SEA_TOP, SEA_BOTTOM), startY = HORIZON, endY = DH),
        topLeft = Offset(-400f, HORIZON),
        size = Size(DW + 800f, DH - HORIZON + 400f)
    )

    // 太阳
    drawCircle(SUN, radius = 19f, center = Offset(298f, 56f))

    // 云
    drawCloud(96f, 46f, 62f)
    drawCloud(232f, 92f, 46f)
    drawCloud(330f, 128f, 38f)

    // 海平线
    drawLine(
        Color(0xFF7E9AA6),
        Offset(-400f, HORIZON),
        Offset(DW + 400f, HORIZON),
        strokeWidth = 1.4f
    )

    // 浪：几道短横线，缓慢平移
    val shift = (wave * 26f) % 26f
    listOf(
        Triple(30f, 186f, 34f),
        Triple(150f, 196f, 44f),
        Triple(40f, 214f, 52f),
        Triple(170f, 226f, 38f),
        Triple(20f, 244f, 46f)
    ).forEach { (x, y, len) ->
        drawLine(
            Color.White.copy(alpha = 0.55f),
            Offset(x + shift, y),
            Offset(x + shift + len, y),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawCloud(cx: Float, cy: Float, w: Float) {
    val p = Path().apply {
        addRoundRect(
            androidx.compose.ui.geometry.RoundRect(
                androidx.compose.ui.geometry.Rect(
                    Offset(cx - w / 2f, cy - w * 0.09f),
                    Size(w, w * 0.2f)
                ),
                CornerRadius(w * 0.1f)
            )
        )
        circle(Offset(cx - w * 0.16f, cy - w * 0.06f), w * 0.16f)
        circle(Offset(cx + w * 0.12f, cy - w * 0.02f), w * 0.12f)
    }
    drawPath(p, CLOUD.copy(alpha = 0.86f))
}

/** 远处的木码头：一块块木板 + 桩子 + 一道绳栏 */
private fun DrawScope.drawPier() {
    val deckY = 196f
    // 桩子
    listOf(16f, 58f, 100f).forEach { x ->
        drawRect(WOOD_DARK, topLeft = Offset(x, deckY + 6f), size = Size(7f, 34f))
        strokeRect(Offset(x, deckY + 6f), Size(7f, 34f))
    }
    // 桩子上的绳栏
    val rope = Path().apply {
        moveTo(-20f, deckY - 15f)
        quadraticTo(37f, deckY - 6f, 58f, deckY - 15f)
        quadraticTo(79f, deckY - 6f, 100f, deckY - 15f)
    }
    drawPath(rope, WOOD_DARK, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
    listOf(16f, 58f, 100f).forEach { x ->
        drawLine(WOOD_DARK, Offset(x + 3.5f, deckY - 16f), Offset(x + 3.5f, deckY), strokeWidth = 2.4f, cap = StrokeCap.Round)
    }
    // 桥面
    drawRect(WOOD, topLeft = Offset(-40f, deckY), size = Size(166f, 8f))
    strokeRect(Offset(-40f, deckY), Size(166f, 8f))
    // 木板缝
    var px = -30f
    while (px < 124f) {
        drawLine(WOOD_DARK.copy(alpha = 0.7f), Offset(px, deckY + 1f), Offset(px, deckY + 7f), strokeWidth = 1.2f)
        px += 13f
    }
    // 水面的倒影
    drawLine(
        Color.White.copy(alpha = 0.4f),
        Offset(-10f, deckY + 24f),
        Offset(120f, deckY + 24f),
        strokeWidth = 1.6f,
        cap = StrokeCap.Round
    )
}

/** 码头尽头的薯条摊：红白条纹雨棚 + 台面 + 顶上一盒薯条 */
private fun DrawScope.drawFriesStand() {
    val baseY = 196f
    val left = 80f
    val right = 122f
    val counterTop = 176f

    // 台面
    drawRect(Color(0xFFF7F1E6), topLeft = Offset(left, counterTop), size = Size(right - left, baseY - counterTop))
    strokeRect(Offset(left, counterTop), Size(right - left, baseY - counterTop))

    // 雨棚
    val awning = Path().apply {
        moveTo(left - 7f, counterTop)
        lineTo(left - 1f, counterTop - 15f)
        lineTo(right + 1f, counterTop - 15f)
        lineTo(right + 7f, counterTop)
        close()
    }
    drawPath(awning, CARTON)
    // 白条纹
    val stripes = 4
    val step = (right - left + 8f) / stripes
    for (i in 0 until stripes step 2) {
        val x0 = left - 5f + i * step
        val stripe = Path().apply {
            moveTo(x0, counterTop)
            lineTo(x0 + 2.5f, counterTop - 15f)
            lineTo(x0 + step * 0.8f, counterTop - 15f)
            lineTo(x0 + step * 0.8f - 2.5f, counterTop)
            close()
        }
        drawPath(stripe, Color(0xFFFBF6EC))
    }
    drawPath(
        awning,
        INK,
        style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // 顶上的薯条盒招牌
    val sx = 101f
    val sy = counterTop - 15f
    listOf(-1, 0, 1).forEach { i ->
        drawFry(
            cx = sx + i * 5f,
            baseY = sy - 12f,
            length = 15f,
            width = 4.4f,
            angle = i * 11f
        )
    }
    val box = Path().apply {
        moveTo(sx - 10f, sy - 14f)
        lineTo(sx + 10f, sy - 14f)
        lineTo(sx + 7f, sy)
        lineTo(sx - 7f, sy)
        close()
    }
    drawPath(box, CARTON)
    drawPath(box, INK, style = Stroke(width = 1.8f, join = StrokeJoin.Round))
}

/** 海岸的石头：三层叠在一起，缝里长着几根草 */
private fun DrawScope.drawRocks() {
    val effect = PathEffect.cornerPathEffect(9f)

    val rockA = Path().apply {
        moveTo(232f, 252f)
        lineTo(252f, 222f)
        lineTo(306f, 210f)
        lineTo(362f, 220f)
        lineTo(392f, 256f)
        lineTo(386f, 360f)
        lineTo(220f, 360f)
        close()
    }
    drawPath(rockA, ROCK_A)
    // 受光的一面
    val lightA = Path().apply {
        moveTo(252f, 222f)
        lineTo(306f, 210f)
        lineTo(362f, 220f)
        lineTo(340f, 236f)
        lineTo(288f, 232f)
        close()
    }
    drawPath(lightA, ROCK_C.copy(alpha = 0.55f))
    drawPath(rockA, INK, style = Stroke(width = 2.4f, join = StrokeJoin.Round, pathEffect = effect))

    // 石头上的裂纹
    drawLine(ROCK_SHADE, Offset(276f, 250f), Offset(292f, 268f), strokeWidth = 1.8f, cap = StrokeCap.Round)
    drawLine(ROCK_SHADE, Offset(334f, 246f), Offset(350f, 262f), strokeWidth = 1.8f, cap = StrokeCap.Round)
    drawLine(ROCK_SHADE, Offset(308f, 282f), Offset(320f, 294f), strokeWidth = 1.6f, cap = StrokeCap.Round)
}

private fun DrawScope.drawRocksFront() {
    val effect = PathEffect.cornerPathEffect(9f)
    val rockB = Path().apply {
        moveTo(138f, 284f)
        lineTo(156f, 250f)
        lineTo(196f, 232f)
        lineTo(244f, 234f)
        lineTo(276f, 256f)
        lineTo(284f, 300f)
        lineTo(272f, 360f)
        lineTo(128f, 360f)
        close()
    }
    drawPath(rockB, ROCK_B)
    val lightB = Path().apply {
        moveTo(156f, 250f)
        lineTo(196f, 232f)
        lineTo(244f, 234f)
        lineTo(226f, 250f)
        lineTo(182f, 256f)
        close()
    }
    drawPath(lightB, ROCK_A.copy(alpha = 0.5f))
    drawPath(rockB, INK, style = Stroke(width = 2.4f, join = StrokeJoin.Round, pathEffect = effect))

    val rockC = Path().apply {
        moveTo(296f, 296f)
        lineTo(316f, 268f)
        lineTo(360f, 260f)
        lineTo(396f, 282f)
        lineTo(390f, 360f)
        lineTo(286f, 360f)
        close()
    }
    drawPath(rockC, ROCK_C)
    drawPath(rockC, INK, style = Stroke(width = 2.4f, join = StrokeJoin.Round, pathEffect = effect))
    drawLine(ROCK_SHADE, Offset(336f, 284f), Offset(348f, 300f), strokeWidth = 1.6f, cap = StrokeCap.Round)

    // 石缝里的草
    listOf(
        Triple(160f, 252f, -14f),
        Triple(167f, 249f, 6f),
        Triple(318f, 268f, -8f)
    ).forEach { (x, y, deg) ->
        rotate(degrees = deg, pivot = Offset(x, y)) {
            drawLine(Color(0xFF7C9A6E), Offset(x, y), Offset(x, y - 13f), strokeWidth = 2f, cap = StrokeCap.Round)
        }
    }
}

/** 鸟窝 + 窝里的薯条盒，薯条根数就是今天攒下的条数 */
private fun DrawScope.drawNest(fries: Int) {
    val cx = NEST_X
    val cy = NEST_Y

    // 窝身：一只浅碗
    val bowl = Path().apply {
        moveTo(cx - 36f, cy - 8f)
        cubicTo(cx - 36f, cy + 20f, cx + 36f, cy + 20f, cx + 36f, cy - 8f)
        close()
    }
    drawPath(bowl, NEST)
    drawPath(bowl, INK, style = Stroke(width = 2.2f, join = StrokeJoin.Round))

    // 窝口
    val rim = Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(Offset(cx - 36f, cy - 15f), Size(72f, 15f)))
    }
    drawPath(rim, NEST_DARK)
    drawPath(rim, INK, style = Stroke(width = 2f))

    // 草茎
    val straws = listOf(
        Triple(-34f, -4f, 26f), Triple(-26f, 8f, -20f), Triple(-12f, 13f, 14f),
        Triple(4f, 14f, -12f), Triple(20f, 10f, 22f), Triple(32f, -2f, -26f),
        Triple(-18f, -13f, -16f), Triple(18f, -13f, 18f), Triple(0f, -14f, 10f)
    )
    straws.forEach { (dx, dy, len) ->
        drawLine(
            STRAW,
            Offset(cx + dx, cy + dy),
            Offset(cx + dx + len * 0.5f, cy + dy - len * 0.25f),
            strokeWidth = 1.8f,
            cap = StrokeCap.Round
        )
    }

    // 薯条盒
    val shown = fries.coerceIn(0, 12)
    repeat(shown) { i ->
        val k = i - (shown - 1) / 2f
        drawFry(
            cx = cx + k * 4.2f,
            baseY = cy - 16f,
            length = 20f + (i % 3) * 3f,
            width = 5f,
            angle = k * 7f
        )
    }
    val carton = Path().apply {
        moveTo(cx - 14f, cy - 18f)
        lineTo(cx + 14f, cy - 18f)
        lineTo(cx + 11f, cy - 2f)
        lineTo(cx - 11f, cy - 2f)
        close()
    }
    drawPath(carton, CARTON)
    // 盒子上的白条
    listOf(-6f, 0f, 6f).forEach { dx ->
        drawLine(
            Color(0xFFFBF6EC),
            Offset(cx + dx * 1.1f, cy - 17f),
            Offset(cx + dx, cy - 3f),
            strokeWidth = 2.2f
        )
    }
    drawPath(carton, INK, style = Stroke(width = 2f, join = StrokeJoin.Round))
}

/** 一根薯条：从 (cx, baseY) 往上长 angle 度 */
private fun DrawScope.drawFry(cx: Float, baseY: Float, length: Float, width: Float, angle: Float) {
    rotate(degrees = angle, pivot = Offset(cx, baseY)) {
        drawRoundRect(
            FRY,
            topLeft = Offset(cx - width / 2f, baseY - length),
            size = Size(width, length),
            cornerRadius = CornerRadius(width * 0.35f)
        )
        drawRoundRect(
            FRY_EDGE,
            topLeft = Offset(cx - width / 2f, baseY - length),
            size = Size(width, length),
            cornerRadius = CornerRadius(width * 0.35f),
            style = Stroke(width = 1.3f)
        )
    }
}

/** Compose 的 Path 没有 addCircle，用椭圆顶一下 */
private fun Path.circle(center: Offset, radius: Float) {
    addOval(
        androidx.compose.ui.geometry.Rect(
            Offset(center.x - radius, center.y - radius),
            Size(radius * 2f, radius * 2f)
        )
    )
}

private fun DrawScope.strokeRect(topLeft: Offset, size: Size) {
    drawRect(INK, topLeft = topLeft, size = size, style = Stroke(width = 1.8f))
}

// ------------------------------------------------------------------ 海鸥

/** 站在石头上的海鸥 */
private fun DrawScope.drawGullStanding(pose: GullPose) {
    withTransform({
        translate(pose.x, pose.y)
        scale(pose.scale * pose.facing, pose.scale, Offset.Zero)
    }) {
        // 脚下的影子
        drawOval(
            Color.Black.copy(alpha = 0.10f),
            topLeft = Offset(-26f, 34f),
            size = Size(56f, 10f)
        )

        // 弯腰时整只鸟绕脚掌前倾，头自然就低到窝边
        rotate(degrees = pose.bend * 32f, pivot = Offset(0f, 38f)) {
            // 腿
            listOf(-7f, 7f).forEach { x ->
                drawLine(LEG, Offset(x, 14f), Offset(x, 36f), strokeWidth = 4f, cap = StrokeCap.Round)
                val foot = Path().apply {
                    moveTo(x - 4f, 36f)
                    lineTo(x + 13f, 37f)
                    lineTo(x + 1f, 42f)
                    close()
                }
                drawPath(foot, LEG)
                drawPath(foot, INK, style = Stroke(width = 1.3f, join = StrokeJoin.Round))
            }

            // 尾羽
            val tail = Path().apply {
                moveTo(-22f, -6f)
                lineTo(-52f, -14f)
                lineTo(-50f, 2f)
                lineTo(-24f, 10f)
                close()
            }
            drawPath(tail, GULL_WHITE)
            drawPath(tail, INK, style = Stroke(width = 2f, join = StrokeJoin.Round))
            val tailTip = Path().apply {
                moveTo(-52f, -14f)
                lineTo(-42f, -11f)
                lineTo(-41f, 0f)
                lineTo(-50f, 2f)
                close()
            }
            drawPath(tailTip, WING_DARK)

            // 身体 + 脖子 + 头 合成一个轮廓，线条才连贯
            val body = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(-30f, -21f), Size(60f, 42f))) }
            val neck = Path().apply { circle(Offset(14f, -17f), 14f) }
            val head = Path().apply { circle(Offset(26f, -33f), 18f) }
            val upper = Path().apply { op(body, neck, PathOperation.Union) }
            val silhouette = Path().apply { op(upper, head, PathOperation.Union) }
            drawPath(silhouette, GULL_WHITE)
            drawPath(silhouette, INK, style = Stroke(width = 2.2f, join = StrokeJoin.Round))

            // 收起来的翅膀
            val wing = Path().apply {
                moveTo(12f, -10f)
                cubicTo(-8f, -15f, -30f, -10f, -42f, 2f)
                cubicTo(-30f, 13f, -6f, 13f, 12f, 7f)
                close()
            }
            drawPath(wing, WING_GREY)
            clipPath(wing) {
                drawCircle(WING_DARK, radius = 13f, center = Offset(-40f, 2f))
            }
            drawPath(wing, INK, style = Stroke(width = 2f, join = StrokeJoin.Round))

            drawBeak(40f, -33f)
            if (pose.hasFry) drawFryInBeak(58f, -30f)
            drawEye(34f, -38f)
        }
    }
}

/** 飞行中的海鸥：翅膀随 flap 上下扇 */
private fun DrawScope.drawGullFlying(pose: GullPose) {
    withTransform({
        translate(pose.x, pose.y)
        scale(pose.scale * pose.facing, pose.scale, Offset.Zero)
        rotate(degrees = -8f, Offset.Zero)
    }) {
        // 尾羽
        val tail = Path().apply {
            moveTo(-22f, -3f)
            lineTo(-52f, -9f)
            lineTo(-54f, 5f)
            lineTo(-24f, 7f)
            close()
        }
        drawPath(tail, GULL_WHITE)
        drawPath(tail, INK, style = Stroke(width = 2f, join = StrokeJoin.Round))
        val tailTip = Path().apply {
            moveTo(-52f, -9f)
            lineTo(-42f, -6f)
            lineTo(-43f, 3f)
            lineTo(-54f, 5f)
            close()
        }
        drawPath(tailTip, WING_DARK)

        // 收在身下的腿
        drawLine(LEG, Offset(-14f, 12f), Offset(-28f, 15f), strokeWidth = 3.4f, cap = StrokeCap.Round)
        drawLine(LEG, Offset(-10f, 14f), Offset(-24f, 18f), strokeWidth = 3.4f, cap = StrokeCap.Round)

        // 远侧的翅膀：错开一点，两只翅膀都看得见
        val farWing = wingPath(pose.flap * 0.82f, shiftX = -12f, shiftY = -4f)
        drawPath(farWing, WING_FAR)
        drawPath(farWing, INK, style = Stroke(width = 2f, join = StrokeJoin.Round))

        // 身体 + 脖子 + 头
        val body = Path().apply { addOval(androidx.compose.ui.geometry.Rect(Offset(-30f, -15f), Size(62f, 30f))) }
        val neck = Path().apply { circle(Offset(20f, -10f), 13f) }
        val head = Path().apply { circle(Offset(30f, -14f), 16f) }
        val upper = Path().apply { op(body, neck, PathOperation.Union) }
        val silhouette = Path().apply { op(upper, head, PathOperation.Union) }
        drawPath(silhouette, GULL_WHITE)
        drawPath(silhouette, INK, style = Stroke(width = 2.2f, join = StrokeJoin.Round))

        drawBeak(42f, -14f)
        if (pose.hasFry) drawFryInBeak(60f, -11f)
        drawEye(37f, -19f)

        // 近侧的翅膀
        val nearWing = wingPath(pose.flap, shiftX = 0f, shiftY = 0f)
        drawPath(nearWing, WING_GREY)
        clipPath(nearWing) {
            drawCircle(
                WING_DARK,
                radius = 17f,
                center = Offset(-16f - 8f * pose.flap, -56f + 84f * pose.flap)
            )
        }
        drawPath(nearWing, INK, style = Stroke(width = 2f, join = StrokeJoin.Round))
    }
}

private fun wingPath(flap: Float, shiftX: Float, shiftY: Float): Path {
    val tipX = -16f - 8f * flap + shiftX
    val tipY = -56f + 84f * flap + shiftY
    return Path().apply {
        moveTo(12f + shiftX, -8f + shiftY)
        quadraticTo(10f + shiftX, tipY * 0.55f, tipX, tipY)
        quadraticTo(-16f + shiftX, tipY * 0.45f, -24f + shiftX, -2f + shiftY)
        close()
    }
}

/** 喙：上喙带钩，下喙上有一个红点 */
private fun DrawScope.drawBeak(x: Float, y: Float) {
    val upper = Path().apply {
        moveTo(x, y - 6f)
        lineTo(x + 25f, y - 1f)
        lineTo(x + 22f, y + 3f)
        lineTo(x, y + 2f)
        close()
    }
    val lower = Path().apply {
        moveTo(x, y + 2f)
        lineTo(x + 20f, y + 3f)
        lineTo(x, y + 8f)
        close()
    }
    drawPath(lower, BEAK)
    drawPath(lower, INK, style = Stroke(width = 1.6f, join = StrokeJoin.Round))
    drawPath(upper, BEAK)
    drawPath(upper, INK, style = Stroke(width = 1.6f, join = StrokeJoin.Round))
    drawCircle(BEAK_RED, radius = 2.3f, center = Offset(x + 8f, y + 4.6f))
}

private fun DrawScope.drawFryInBeak(x: Float, y: Float) {
    rotate(degrees = -12f, pivot = Offset(x, y)) {
        drawRoundRect(
            FRY,
            topLeft = Offset(x - 3f, y - 4f),
            size = Size(27f, 8f),
            cornerRadius = CornerRadius(3f)
        )
        drawRoundRect(
            FRY_EDGE,
            topLeft = Offset(x - 3f, y - 4f),
            size = Size(27f, 8f),
            cornerRadius = CornerRadius(3f),
            style = Stroke(width = 1.4f)
        )
    }
}

private fun DrawScope.drawEye(x: Float, y: Float) {
    drawCircle(INK, radius = 2.6f, center = Offset(x, y))
    drawCircle(Color.White, radius = 0.9f, center = Offset(x + 0.8f, y - 0.8f))
}

/** 弯着腰时喙尖在场景里的位置，用来算薯条从哪儿落进窝 */
private fun beakTipScene(pose: GullPose): Offset {
    val feet = Offset(0f, 38f)
    val p = rotateAround(Offset(58f, -30f), feet, pose.bend * 32f)
    return Offset(
        pose.x + pose.facing * pose.scale * p.x,
        pose.y + pose.scale * p.y
    )
}

private fun rotateAround(p: Offset, pivot: Offset, degrees: Float): Offset {
    val rad = Math.toRadians(degrees.toDouble())
    val dx = p.x - pivot.x
    val dy = p.y - pivot.y
    val c = cos(rad).toFloat()
    val s = sin(rad).toFloat()
    return Offset(pivot.x + dx * c - dy * s, pivot.y + dx * s + dy * c)
}
