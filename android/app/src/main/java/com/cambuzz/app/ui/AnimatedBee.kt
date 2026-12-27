package com.cambuzz.app.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.min

// Native drawing of static/bee-animated.svg. It uses the same shapes, colours
// and the same CSS motion: hover (bob), wing flutter, eye blink, moving dashed
// trail and sparkle. The outer page "float" bob is added in BeeImage.

internal val CssEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private val BeeInk = Color(0xFF1E1C19)
private val BeeCloud = Color(0xFFFFFDF4)
private val BeeWing = Color(0xFFFAFAF4)
private val BeeStar = Color(0xFFFF9067)
private val BeeBody = Color(0xFFFFCE35)
private val BeeCheek = Color(0xFFFF8E79)
private val BeeBand = Color(0xFFA796EF)
private val BeeCushion = Color(0xFFCEC4FF)
private val BeeHand = Color(0xFFFFFDF5)

private val beePaths: BeePaths by lazy { BeePaths() }

private class BeePaths {
    private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()
    private fun oval(cx: Float, cy: Float, rx: Float, ry: Float): Path = Path().apply { addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry)) }
    private fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float): Path = Path().apply {
        addRoundRect(RoundRect(Rect(x, y, x + w, y + h), CornerRadius(r, r)))
    }

    val trail = svg("M5 174Q67 223 116 163C156 112 80 103 91 150S182 214 239 159")
    val cloud1 = svg("M141 73q-14-11 4-17 6-29 31-14 16-4 19 14 22 4 14 14Z")
    val cloud2 = svg("M415 185q-7-14 9-16 9-26 28-10 21-2 20 14 18 2 12 12Z")
    val orangeStar = svg("m83 53 5 15 16 3-15 7-2 17-6-16-16-3 15-7Z")
    val whiteStars = svg("m425 15 6 21 19 3-17 8-3 18-7-17-17-4 16-8ZM170 177l5 17 17 3-16 6-2 17-7-16-15-3 14-6Z")
    val speedLines = svg("m464 80 15-8m-12 19 18-1M198 99l-13-5m17-7-8-12m193 122 7 15m-20-10 1 12")
    val wings = svg("M256 127C172 129 188 75 214 78Q239 79 256 127C210 116 194 153 221 160Q239 164 256 127Z")
    val stripe = svg("m244 154-28 10 36 6")
    val rearLegs = svg("M279 178q-3 34-41 28m78-31q10 28 46 18")
    val feet = svg("M244 200q-30-26-30 5 5 28 32 10Z M353 189q18-31 29-4 2 22-28 18Z")
    val body = oval(300f, 125f, 74f, 64f)
    val bodyStripes = svg("M250 78q-16 59 19 105l-21-13q-22-37-11-78ZM280 65q-25 76 14 123l-18-3q-37-55-12-115Z")
    val antennae = svg("M294 69q-1-36-18-36m51 33q11-32 29-30")
    val cheeks = svg("M293 134a12 7 0 1 0 24 0 12 7 0 1 0-24 0M348 134a10 6 0 1 0 20 0 10 6 0 1 0-20 0")
    val mouth = svg("M318 134q13 24 27 0")
    val band = svg("M251 125C228 30 351 26 369 100Q344 49 294 70Q259 81 265 126Z")
    val arm = svg("M365 150q41 15 49-25M284 151q-16 32-58 22")
    val hands = svg("M399 132q-21-16-7-21l9 4q-9-34 2-32 6-1 10 26 10-29 18-22 5 4-6 27 16 5 1 21-10 9-27-3ZM231 166q-12-17-22-8-13 2-9 14-6 15 16 14l16-5Z")
    val fingers = svg("M425 114q-20-8-15 6l9 3m-18-8 7 8m-202 45 6 7")
    val padOuter = roundRect(242f, 102f, 36f, 49f, 16f)
    val padInner = roundRect(240f, 108f, 22f, 37f, 10f)
    val eyeLeft = oval(313f, 115f, 4f, 10f)
    val eyeRight = oval(350f, 115f, 4f, 10f)
}

private fun DrawScope.strokeBee(path: Path, color: Color, width: Float, effect: PathEffect? = null) {
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect))
}

private fun DrawScope.shapeBee(path: Path, fill: Color, strokeWidth: Float, strokeColor: Color = BeeInk) {
    drawPath(path, fill, style = Fill)
    strokeBee(path, strokeColor, strokeWidth)
}

@Composable
fun AnimatedBee(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "bee")
    // CSS hover: 0%/100% translateY(2px), 50% translateY(-6px), 3.8s ease-in-out.
    val hover by transition.animateFloat(
        2f,
        -6f,
        infiniteRepeatable(tween(1900, easing = CssEaseInOut), RepeatMode.Reverse),
        label = "beeHover",
    )
    // CSS flutter: .24s alternate, rotate(-6deg) scaleX(.94) to rotate(8deg) scaleX(1.03).
    val wingsAngle by transition.animateFloat(
        -6f,
        8f,
        infiniteRepeatable(tween(240, easing = CssEaseInOut), RepeatMode.Reverse),
        label = "beeWingsAngle",
    )
    val wingsScale by transition.animateFloat(
        0.94f,
        1.03f,
        infiniteRepeatable(tween(240, easing = CssEaseInOut), RepeatMode.Reverse),
        label = "beeWingsScale",
    )
    // CSS blink: 6s loop, scaleY 1 at 43% and 47%, .12 at 45%.
    val blink by transition.animateFloat(
        1f,
        1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 6000
                1f at 0
                1f at 2580
                0.12f at 2700
                1f at 2820
                1f at 6000
            },
            RepeatMode.Restart,
        ),
        label = "beeBlink",
    )
    // CSS trail: stroke-dashoffset 0 to -80 over 5s linear.
    val trailPhase by transition.animateFloat(
        0f,
        -80f,
        infiniteRepeatable(tween(5000, easing = LinearEasing), RepeatMode.Restart),
        label = "beeTrail",
    )
    // CSS sparkle: 3.2s ease-in-out, scale .93 to 1.04 and opacity .65 to 1.
    val sparkleScale by transition.animateFloat(
        0.93f,
        1.04f,
        infiniteRepeatable(tween(1600, easing = CssEaseInOut), RepeatMode.Reverse),
        label = "beeSparkleScale",
    )
    val sparkleAlpha by transition.animateFloat(
        0.65f,
        1f,
        infiniteRepeatable(tween(1600, easing = CssEaseInOut), RepeatMode.Reverse),
        label = "beeSparkleAlpha",
    )

    Canvas(modifier) {
        val p = beePaths
        val s = min(size.width / 520f, size.height / 250f)
        if (s <= 0f) return@Canvas
        val dx = (size.width - 520f * s) / 2f
        val dy = (size.height - 250f * s) / 2f

        withTransform({
            translate(dx, dy)
            scale(s, s, pivot = Offset.Zero)
        }) {
            // Root group: stroke #1e1c19, round caps and joins.
            strokeBee(p.trail, BeeInk, 3f, PathEffect.dashPathEffect(floatArrayOf(7f, 9f), trailPhase))
            shapeBee(p.cloud1, BeeCloud, 3f)
            shapeBee(p.cloud2, BeeCloud, 3f)

            // Sparkling orange star (pivot is the centre of its fill box).
            withTransform({ scale(sparkleScale, sparkleScale, pivot = Offset(84.5f, 74f)) }) {
                drawPath(p.orangeStar, BeeStar.copy(alpha = sparkleAlpha), style = Fill)
                strokeBee(p.orangeStar, BeeInk.copy(alpha = sparkleAlpha), 3f)
            }
            shapeBee(p.whiteStars, Color.White, 3f)
            strokeBee(p.speedLines, BeeInk, 4f)

            // Bee flight group: hover bob, tilt -12deg around (301,125).
            withTransform({ translate(0f, hover) }) {
                withTransform({ rotate(-12f, pivot = Offset(301f, 125f)) }) {
                    withTransform({
                        rotate(wingsAngle, pivot = Offset(256f, 127f))
                        scale(wingsScale, 1f, pivot = Offset(256f, 127f))
                    }) {
                        shapeBee(p.wings, BeeWing, 4f)
                    }
                    shapeBee(p.stripe, BeeInk, 4f)
                    strokeBee(p.rearLegs, BeeInk, 8f)
                    shapeBee(p.feet, Color.White, 4f)
                    shapeBee(p.body, BeeBody, 4f)
                    shapeBee(p.bodyStripes, BeeInk, 4f)
                    strokeBee(p.antennae, BeeInk, 4f)
                    // Antenna tips: filled and stroked with ink.
                    drawCircle(BeeInk, radius = 6f, center = Offset(273f, 32f))
                    drawCircle(BeeInk, radius = 6f, center = Offset(357f, 35f))
                    // Blinking eyes: scaleY around the centre of the eye pair.
                    withTransform({ scale(1f, blink, pivot = Offset(331.5f, 115f)) }) {
                        shapeBee(p.eyeLeft, BeeInk, 4f)
                        shapeBee(p.eyeRight, BeeInk, 4f)
                    }
                    drawPath(p.cheeks, BeeCheek, style = Fill)
                    strokeBee(p.mouth, BeeInk, 4f)
                    shapeBee(p.band, BeeBand, 4f)
                    shapeBee(p.padOuter, BeeBand, 4f)
                    shapeBee(p.padInner, BeeCushion, 4f)
                    strokeBee(p.arm, BeeInk, 8f)
                    shapeBee(p.hands, BeeHand, 4f)
                    strokeBee(p.fingers, BeeInk, 4f)
                }
            }
        }
    }
}
