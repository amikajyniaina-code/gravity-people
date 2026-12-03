package com.gravitypeople.android

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/** Barre d'outils et indicateurs dessinés par programmation (aucune image). Coordonnées en pixels. */
class Hud {
    companion object { const val RESTART = 0; const val ADD = 1; const val CALIBRATE = 2; const val SOUND = 3; const val SENS = 4; const val COUNT = 5 }

    var density = 1f
    var barHeight = 0f; private set
    private val cx = FloatArray(COUNT); private var cy = 0f; private var rad = 0f
    private val ink = Color.parseColor("#2D2A3E")
    private val bar = Paint().apply { color = Color.parseColor("#F3EDDC") }
    private val btn = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FFFFFF"); style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) }
    private val path = Path()
    var pressed = -1

    fun layout(w: Int, d: Float) {
        density = d
        barHeight = 56f * d; rad = 18f * d; cy = barHeight / 2f
        val gap = 6f * d
        for (i in 0 until COUNT) cx[i] = w - (COUNT - i) * (2 * rad + gap) + rad
    }

    fun hit(x: Float, y: Float): Int {
        if (y > barHeight) return -1
        for (i in 0 until COUNT) if (Math.abs(x - cx[i]) < rad + 6f * density) return i
        return -1
    }

    fun draw(canvas: Canvas, w: Int, h: Int, count: Int, sens: Float, soundOn: Boolean, gx: Float, gy: Float, fps: Int, hint: String?, hintAlpha: Float) {
        canvas.drawRect(0f, 0f, w.toFloat(), barHeight, bar)
        stroke.strokeWidth = 2f * density; canvas.drawLine(0f, barHeight, w.toFloat(), barHeight, stroke)
        text.textSize = 15f * density; text.textAlign = Paint.Align.LEFT
        canvas.drawText("GRAVITY PEOPLE", 12f * density, cy - 2f * density, text)
        text.textSize = 11f * density
        canvas.drawText("$count pers.  ·  $fps fps", 12f * density, cy + 14f * density, text)
        for (i in 0 until COUNT) {
            val r = if (pressed == i) rad * 0.9f else rad
            btn.color = if (pressed == i) Color.parseColor("#FFE9A8") else Color.WHITE
            canvas.drawCircle(cx[i], cy, r, btn)
            stroke.strokeWidth = 2f * density; canvas.drawCircle(cx[i], cy, r, stroke)
            icon(canvas, i, cx[i], cy, r * 0.5f, soundOn, sens)
        }
        compass(canvas, w - 34f * density, h - 34f * density, 22f * density, gx, gy)
        if (hint != null && hintAlpha > 0f) {
            text.textAlign = Paint.Align.CENTER; text.textSize = 14f * density; text.alpha = (hintAlpha * 255).toInt()
            canvas.drawText(hint, w / 2f, barHeight + 28f * density, text); text.alpha = 255
        }
    }

    private fun icon(canvas: Canvas, id: Int, x: Float, y: Float, r: Float, soundOn: Boolean, sens: Float) {
        stroke.strokeWidth = 2.2f * density
        path.reset()
        when (id) {
            RESTART -> {
                canvas.drawArc(x - r, y - r, x + r, y + r, -60f, 280f, false, stroke)
                path.moveTo(x + r * 0.9f, y - r * 1.15f); path.lineTo(x + r * 0.55f, y - r * 0.35f); path.lineTo(x + r * 1.35f, y - r * 0.45f); canvas.drawPath(path, stroke)
            }
            ADD -> { canvas.drawLine(x - r, y, x + r, y, stroke); canvas.drawLine(x, y - r, x, y + r, stroke) }
            CALIBRATE -> {
                canvas.drawCircle(x, y, r * 0.55f, stroke)
                canvas.drawLine(x - r * 1.3f, y, x - r * 0.8f, y, stroke); canvas.drawLine(x + r * 0.8f, y, x + r * 1.3f, y, stroke)
                canvas.drawLine(x, y - r * 1.3f, x, y - r * 0.8f, stroke); canvas.drawLine(x, y + r * 0.8f, x, y + r * 1.3f, stroke)
            }
            SOUND -> {
                path.moveTo(x - r, y - r * 0.4f); path.lineTo(x - r * 0.4f, y - r * 0.4f); path.lineTo(x + r * 0.2f, y - r); path.lineTo(x + r * 0.2f, y + r)
                path.lineTo(x - r * 0.4f, y + r * 0.4f); path.lineTo(x - r, y + r * 0.4f); path.close(); canvas.drawPath(path, stroke)
                if (soundOn) { canvas.drawArc(x - r * 0.2f, y - r * 0.6f, x + r * 0.9f, y + r * 0.6f, -50f, 100f, false, stroke) }
                else { canvas.drawLine(x + r * 0.5f, y - r * 0.5f, x + r * 1.2f, y + r * 0.5f, stroke); canvas.drawLine(x + r * 1.2f, y - r * 0.5f, x + r * 0.5f, y + r * 0.5f, stroke) }
            }
            else -> {
                val n = if (sens < 0.85f) 1 else if (sens < 1.2f) 2 else 3
                for (k in 0 until 3) {
                    val bx = x - r + k * r; val bh = r * (0.7f + 0.6f * k)
                    stroke.alpha = if (k < n) 255 else 70
                    canvas.drawLine(bx, y + r, bx, y + r - bh * 1.6f, stroke)
                }
                stroke.alpha = 255
            }
        }
    }

    /** Boussole de gravité : la flèche indique la direction de la gravité courante. */
    private fun compass(canvas: Canvas, x: Float, y: Float, r: Float, gx: Float, gy: Float) {
        stroke.strokeWidth = 1.5f * density; stroke.alpha = 120
        canvas.drawCircle(x, y, r, stroke)
        stroke.alpha = 255; stroke.strokeWidth = 2.5f * density
        val ex = x + gx * r * 0.8f; val ey = y + gy * r * 0.8f
        canvas.drawLine(x, y, ex, ey, stroke)
        val a = Math.atan2(gy.toDouble(), gx.toDouble()).toFloat()
        val s = r * 0.35f
        canvas.drawLine(ex, ey, ex - s * Math.cos((a - 0.5f).toDouble()).toFloat(), ey - s * Math.sin((a - 0.5f).toDouble()).toFloat(), stroke)
        canvas.drawLine(ex, ey, ex - s * Math.cos((a + 0.5f).toDouble()).toFloat(), ey - s * Math.sin((a + 0.5f).toDouble()).toFloat(), stroke)
    }
}
