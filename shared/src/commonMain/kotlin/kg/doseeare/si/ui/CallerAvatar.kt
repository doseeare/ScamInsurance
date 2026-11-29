package kg.doseeare.si.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.semantics.*
import kg.doseeare.si.game.*

private val Skins = listOf(0xFFFFDDC4, 0xFFECC19B, 0xFFD49B74, 0xFFB87955, 0xFF925E43, 0xFF684633).map { Color(it) }
private val Shirts = listOf(0xFF5169A8, 0xFF3A8273, 0xFFAA6274, 0xFF9A6E35, 0xFF785AA0, 0xFF427B95).map { Color(it) }
private val Hairs = listOf(0xFF28252B, 0xFF644232, 0xFFD4AC66, 0xFFB4B6BE, 0xFF9E5035).map { Color(it) }
private val Backdrops = listOf(0xFFDFE7F5, 0xFFD9EBE4, 0xFFF1E0E8, 0xFFE8E1F2).map { Color(it) }

/** Pure vector parts, stable appearance; expressions and motion never change the saved seed. */
@Composable
internal fun CallerAvatar(spec: AvatarSpec, reaction: Reaction, modifier: Modifier = Modifier) {
    val expression by animateFloatAsState(when (reaction) { Reaction.POSITIVE -> 1f; Reaction.NEGATIVE -> -1f; else -> 0f }, tween(450))
    val motion = rememberInfiniteTransition()
    val breath by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(2800, easing = FastOutSlowInEasing), RepeatMode.Reverse))
    val blink by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(4700, easing = LinearEasing)))
    Canvas(modifier.semantics {
        contentDescription = "Illustrated caller. " + when (reaction) { Reaction.POSITIVE -> "Smiling"; Reaction.NEGATIVE -> "Concerned"; else -> "Calm" }
    }) {
        val w = size.width; val h = size.height
        val skin = Skins[spec.skin]; val hair = Hairs[spec.hair]
        drawRect(Backdrops[spec.backdrop])
        drawCircle(Color.White.copy(alpha = .35f), w * .36f, Offset(w * .82f, h * .18f))
        drawRoundRect(Color.White.copy(alpha = .25f), Offset(w * .08f, h * .13f), Size(w * .19f, h * .42f), CornerRadius(w * .04f))
        val body = Path().apply {
            moveTo(w * .08f, h); cubicTo(w * .12f, h * .75f, w * .29f, h * .76f, w * .5f, h * .77f)
            cubicTo(w * .71f, h * .76f, w * .88f, h * .75f, w * .92f, h); close()
        }
        drawPath(body, Shirts[spec.clothing])
        drawRoundRect(skin, Offset(w * .425f, h * .66f), Size(w * .15f, h * .17f), CornerRadius(w * .04f))
        withTransform({ translate(0f, -breath * h * .006f); rotate(expression * 1.5f, Offset(w * .5f, h * .48f)) }) {
            if (spec.hairstyle == 2) drawRoundRect(hair, Offset(w * .255f, h * .16f), Size(w * .49f, h * .61f), CornerRadius(w * .2f))
            drawOval(skin, Offset(w * .265f, h * .43f), Size(w * .09f, h * .14f))
            drawOval(skin, Offset(w * .645f, h * .43f), Size(w * .09f, h * .14f))
            drawOval(skin, Offset(w * .30f, h * .20f), Size(w * .40f, h * .53f))
            when (spec.hairstyle) {
                0 -> { // swept fringe
                    val fringe = Path().apply { moveTo(w * .29f, h * .41f); cubicTo(w * .23f, h * .12f, w * .69f, h * .07f, w * .72f, h * .38f); cubicTo(w * .58f, h * .23f, w * .39f, h * .34f, w * .29f, h * .41f); close() }
                    drawPath(fringe, hair)
                }
                1 -> { // curls
                    repeat(7) { i -> drawCircle(hair, w * .065f, Offset(w * (.30f + i * .067f), h * (.24f - if (i in 1..5) .04f else 0f))) }
                }
                2 -> drawArc(hair, 180f, 180f, true, Offset(w * .28f, h * .15f), Size(w * .44f, h * .39f))
                3 -> { // high bun
                    drawCircle(hair, w * .10f, Offset(w * .53f, h * .15f))
                    drawArc(hair, 180f, 180f, true, Offset(w * .29f, h * .19f), Size(w * .42f, h * .28f))
                }
                else -> { // close crop
                    drawArc(hair, 190f, 160f, false, Offset(w * .31f, h * .20f), Size(w * .38f, h * .25f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * .025f))
                }
            }
            val ink = Color(0xFF302C36)
            val eyes = if (blink > .965f) .007f else .031f
            drawOval(ink, Offset(w * .394f, h * .455f), Size(w * .028f, h * eyes))
            drawOval(ink, Offset(w * .578f, h * .455f), Size(w * .028f, h * eyes))
            drawLine(hair, Offset(w * .37f, h * (.414f + expression * .008f)), Offset(w * .44f, h * (.414f - expression * .014f)), w * .012f, StrokeCap.Round)
            drawLine(hair, Offset(w * .56f, h * (.414f - expression * .014f)), Offset(w * .63f, h * (.414f + expression * .008f)), w * .012f, StrokeCap.Round)
            drawLine(Color(0xFF885A48).copy(alpha = .5f), Offset(w * .50f, h * .48f), Offset(w * .486f, h * .55f), w * .009f, StrokeCap.Round)
            val mouth = Path().apply { moveTo(w * .425f, h * .615f); quadraticTo(w * .50f, h * (.615f + expression * .075f), w * .575f, h * .615f) }
            drawPath(mouth, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(w * .012f, cap = StrokeCap.Round))
        }
        drawLine(Color.White.copy(alpha = .3f), Offset(w * .37f, h * .83f), Offset(w * .50f, h * .89f), w * .013f, StrokeCap.Round)
        drawLine(Color.White.copy(alpha = .3f), Offset(w * .63f, h * .83f), Offset(w * .50f, h * .89f), w * .013f, StrokeCap.Round)
    }
}
