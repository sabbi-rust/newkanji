package com.example.kanjiunlock

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** Holds the strokes drawn so far. */
class Strokes {
    val done = mutableStateListOf<List<Offset>>()
    var active by mutableStateOf<List<Offset>>(emptyList())

    fun undo() {
        if (done.isNotEmpty()) done.removeAt(done.lastIndex)
    }

    fun clear() {
        done.clear()
        active = emptyList()
    }
}

@Composable
fun DrawingPad(strokes: Strokes, enabled: Boolean, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val guide = MaterialTheme.colorScheme.outlineVariant
    val shape = RoundedCornerShape(16.dp)

    Canvas(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            .border(1.dp, guide, shape)
            .pointerInput(enabled) {
                if (enabled) {
                    detectDragGestures(
                        onDragStart = { strokes.active = listOf(it) },
                        onDrag = { change, _ ->
                            change.consume()
                            strokes.active = strokes.active + change.position
                        },
                        onDragEnd = {
                            if (strokes.active.isNotEmpty()) strokes.done.add(strokes.active)
                            strokes.active = emptyList()
                        },
                        onDragCancel = {
                            if (strokes.active.isNotEmpty()) strokes.done.add(strokes.active)
                            strokes.active = emptyList()
                        },
                    )
                }
            },
    ) {
        // Dashed centre cross, like a practice sheet
        val dash = PathEffect.dashPathEffect(floatArrayOf(16f, 16f))
        drawLine(guide, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 2f, pathEffect = dash)
        drawLine(guide, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 2f, pathEffect = dash)

        val width = 10.dp.toPx()
        strokes.done.forEach { drawStroke(it, ink, width) }
        drawStroke(strokes.active, ink, width)
    }
}

private fun DrawScope.drawStroke(points: List<Offset>, color: Color, width: Float) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(color, radius = width / 2f, center = points[0])
        return
    }
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            quadraticTo(prev.x, prev.y, (prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
        }
        lineTo(points.last().x, points.last().y)
    }
    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
