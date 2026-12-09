package com.sakura.agent

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.max

private val SkinTone = Color(0xFFF8D8C9)
private val Lash = Color(0xFF7A3B3B)
private val MouthIn = Color(0xFF8E3B4A)

/**
 * Animated eyelids and lip-sync drawn exactly over the face of the 1024x576 garden art
 * (same Crop + CenterEnd mapping as the image), so the illustrated assistant blinks and talks.
 */
@Composable
internal fun FaceOverlay(modifier: Modifier, motion: Boolean, speaking: Boolean, event: String = "Saludo", thinking: Boolean = false) {
    val t = rememberInfiniteTransition(label = "cara")
    val slow by t.animateFloat(0f, 1f, infiniteRepeatable(tween(5600, easing = LinearEasing), RepeatMode.Restart), label = "parpadeo")
    val talk by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart), label = "boca")
    val blink = motion && MascotExpressions.blinkWithDouble(slow)
    val mouth = if (speaking && motion) MascotExpressions.mouthOpen(talk, true) else 0f
    val happy = motion && MascotExpressions.happy(event)
    val worried = motion && event == "Error"
    val extra = happy || worried || (motion && thinking)
    if (!blink && mouth == 0f && !extra) return
    Canvas(modifier) {
        val s = max(size.width / 1024f, size.height / 576f)
        val ox = size.width - 1024f * s
        val oy = (size.height - 576f * s) / 2f
        fun p(x: Float, y: Float) = Offset(ox + x * s, oy + y * s)
        fun oval(cx: Float, cy: Float, rx: Float, ry: Float, deg: Float, color: Color) {
            val c = p(cx, cy)
            rotate(deg, c) { drawOval(color, Offset(c.x - rx * s, c.y - ry * s), Size(2 * rx * s, 2 * ry * s)) }
        }
        if (happy) {
            val a = 0.22f + 0.10f * kotlin.math.abs(kotlin.math.sin(slow * 6.2831853f * 2f))
            oval(718f, 237f, 17f, 9f, 8f, Color(0xFFFF7FA8).copy(alpha = a))
            oval(773f, 228f, 17f, 9f, -10f, Color(0xFFFF7FA8).copy(alpha = a))
        }
        if (worried) oval(805f, 172f, 5f, 8f, 0f, Color(0xFF7FD6FF).copy(alpha = 0.85f))
        if (motion && thinking) {
            val dots = (slow * 3f).toInt().coerceIn(0, 2) + 1
            val spots = listOf(Triple(842f, 125f, 4f), Triple(862f, 103f, 6f), Triple(889f, 76f, 9f))
            for (i in 0 until dots) { val (x, y, r) = spots[i]; oval(x, y, r, r, 0f, Color.White.copy(alpha = 0.85f)) }
        }
        if (blink) {
            oval(709f, 209f, 19f, 14f, 8f, SkinTone)
            oval(777f, 198f, 21f, 13f, -10f, SkinTone)
            rotate(8f, p(709f, 213f)) { drawLine(Lash, p(692f, 213f), p(727f, 213f), strokeWidth = 2.4f * s) }
            rotate(-10f, p(777f, 202f)) { drawLine(Lash, p(756f, 202f), p(798f, 202f), strokeWidth = 2.4f * s) }
        }
        if (mouth > 0f) {
            oval(751f, 249f, 21f, 7f, -10f, SkinTone)
            oval(751f, 249f, 8f, 2f + 6f * mouth, -10f, MouthIn)
        }
    }
}
