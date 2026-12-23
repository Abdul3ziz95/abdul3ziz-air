package com.abdul3ziz.aircontrol.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import com.abdul3ziz.aircontrol.gestures.HandArt

/** Looping drawing of how a gesture is performed. */
@Composable
fun GestureAnim(key: String, modifier: Modifier = Modifier) {
  val p by rememberInfiniteTransition(label = "g").animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "p")
  val base = MaterialTheme.colorScheme.primary
  val accent = MaterialTheme.colorScheme.secondary
  val gap = MaterialTheme.colorScheme.surface
  Canvas(modifier) {
    val k = size.minDimension / 100f
    val art = HandArt.frame(key, p)
    scale(k, k, pivot = Offset.Zero) {
      for (l in art.lines) {
        val path = Path().apply {
          moveTo(l.pts[0], l.pts[1])
          for (i in 2 until l.pts.size step 2) lineTo(l.pts[i], l.pts[i + 1])
          if (l.fill) close()
        }
        // A thin gap around each finger keeps overlapping fingers readable.
        if (!l.fill) drawPath(path, gap, style = Stroke(l.width + 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        val color = if (l.accent) accent else base
        if (l.fill) drawPath(path, color)
        drawPath(path, color, style = Stroke(l.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
      }
      for (d in art.dots) {
        val c = accent.copy(alpha = d.alpha.coerceIn(0f, 1f))
        if (d.ring) drawArc(c, -90f, d.sweep, false, Offset(d.x - d.r, d.y - d.r), Size(d.r * 2, d.r * 2), style = Stroke(2.5f, cap = StrokeCap.Round))
        else drawCircle(c, d.r, Offset(d.x, d.y))
      }
    }
  }
}
