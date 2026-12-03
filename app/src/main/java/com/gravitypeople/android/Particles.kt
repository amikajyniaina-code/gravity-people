package com.gravitypeople.android

import android.graphics.Canvas
import android.graphics.Paint

/** Petit système de particules à pool fixe (poussière, étincelles). Aucune allocation pendant le jeu. */
class Particles(private val cap: Int = 160) {
    private val x = FloatArray(cap); private val y = FloatArray(cap)
    private val vx = FloatArray(cap); private val vy = FloatArray(cap)
    private val life = FloatArray(cap); private val maxLife = FloatArray(cap)
    private val size = FloatArray(cap); private val color = IntArray(cap)
    private var next = 0
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun emit(px: Float, py: Float, pvx: Float, pvy: Float, l: Float, s: Float, c: Int) {
        val i = next; next = (next + 1) % cap
        x[i] = px; y[i] = py; vx[i] = pvx; vy[i] = pvy; life[i] = l; maxLife[i] = l; size[i] = s; color[i] = c
    }

    fun update(dt: Float) {
        for (i in 0 until cap) if (life[i] > 0f) {
            life[i] -= dt; x[i] += vx[i] * dt; y[i] += vy[i] * dt
            vx[i] *= 0.96f; vy[i] *= 0.96f
        }
    }

    fun draw(canvas: Canvas) {
        for (i in 0 until cap) if (life[i] > 0f) {
            val k = life[i] / maxLife[i]
            paint.color = color[i]; paint.alpha = (k * 160f).toInt()
            canvas.drawCircle(x[i], y[i], size[i] * (1.6f - k * 0.6f), paint)
        }
    }
}
