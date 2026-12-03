package com.gravitypeople.android

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import com.gravitypeople.core.Level
import com.gravitypeople.core.Rng

/** Dessine la feuille (papier quadrillé) et les obstacles « dessinés à la main » (contours légèrement irréguliers + hachures). */
class WorldRenderer {
    private var level: Level? = null
    private var paths = emptyArray<Path>()
    private var gridLines = FloatArray(0)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EFE5CF"); style = Paint.Style.FILL }
    private val hatch = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D8CBB0"); style = Paint.Style.STROKE; strokeWidth = 0.03f }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2D2A3E"); style = Paint.Style.STROKE; strokeWidth = 0.06f; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#EEE8D8"); strokeWidth = 0.02f }
    private val paper = Color.parseColor("#FBF7EE")

    fun setLevel(l: Level) {
        level = l
        val rng = Rng(99)
        paths = Array(l.boxes.size) { i ->
            val b = l.boxes[i]; val p = Path(); val j = 0.035f
            fun jx() = rng.range(-j, j)
            p.moveTo(b.x + jx(), b.y + jx())
            p.quadTo(b.x + b.w / 2, b.y + jx(), b.x + b.w + jx(), b.y + jx())
            p.quadTo(b.x + b.w + jx(), b.y + b.h / 2, b.x + b.w + jx(), b.y + b.h + jx())
            p.quadTo(b.x + b.w / 2, b.y + b.h + jx(), b.x + jx(), b.y + b.h + jx())
            p.quadTo(b.x + jx(), b.y + b.h / 2, b.x + jx(), b.y + jx())
            p.close(); p
        }
        val xs = l.width.toInt() + 1; val ys = l.height.toInt() + 1
        gridLines = FloatArray((xs + ys) * 4)
        var k = 0
        for (x in 0..xs - 1) { gridLines[k++] = x.toFloat(); gridLines[k++] = 0f; gridLines[k++] = x.toFloat(); gridLines[k++] = l.height }
        for (y in 0..ys - 1) { gridLines[k++] = 0f; gridLines[k++] = y.toFloat(); gridLines[k++] = l.width; gridLines[k++] = y.toFloat() }
    }

    fun draw(canvas: Canvas) {
        val l = level ?: return
        canvas.drawColor(paper)
        canvas.drawLines(gridLines, grid)
        for (i in paths.indices) {
            val b = l.boxes[i]; val p = paths[i]
            canvas.drawPath(p, fill)
            canvas.save(); canvas.clipPath(p)
            var d = -b.h
            while (d < b.w) { canvas.drawLine(b.x + d, b.y + b.h, b.x + d + b.h, b.y, hatch); d += 0.25f }
            canvas.restore()
            canvas.drawPath(p, outline)
        }
    }
}
