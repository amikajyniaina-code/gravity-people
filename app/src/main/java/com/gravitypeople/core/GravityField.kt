package com.gravitypeople.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Gravité 2D dynamique. La direction cible est lissée et sa vitesse angulaire limitée :
 * la transition est progressive, jamais instantanée.
 */
class GravityField {
    var dirX = 0f; private set
    var dirY = 1f; private set
    var strength = 1f; private set
    private var ang = HALF_PI_F
    private var tAng = HALF_PI_F
    private var tStrength = 1f

    fun setTarget(gx: Float, gy: Float, s: Float) {
        if (sqrt(gx * gx + gy * gy) > 1e-4f) tAng = atan2(gy, gx)
        tStrength = MathUtil.clamp(s, 0f, 1f)
    }

    fun snap(gx: Float, gy: Float, s: Float) {
        setTarget(gx, gy, s); ang = tAng; strength = tStrength; apply()
    }

    fun update(dt: Float) {
        val d = MathUtil.wrapAngle(tAng - ang)
        var step = d * MathUtil.expSmooth(dt, TAU_DIR)
        val maxStep = MAX_RATE * dt
        step = MathUtil.clamp(step, -maxStep, maxStep)
        ang = MathUtil.wrapAngle(ang + step)
        strength += (tStrength - strength) * MathUtil.expSmooth(dt, TAU_STR)
        apply()
    }

    private fun apply() { dirX = cos(ang); dirY = sin(ang) }

    companion object {
        const val TAU_DIR = 0.10f
        const val TAU_STR = 0.15f
        const val MAX_RATE = 9f // rad/s
    }
}

/** File d'événements sans allocation (sons, particules). */
object Ev { const val STEP = 0; const val THUD = 1; const val BUMP = 2; const val HOP = 3; const val GETUP = 4; const val STUMBLE = 5; const val GREET = 6 }

class EventQueue(val capacity: Int = 128) {
    val type = IntArray(capacity)
    val x = FloatArray(capacity)
    val y = FloatArray(capacity)
    val power = FloatArray(capacity)
    var count = 0; private set
    fun add(t: Int, px: Float, py: Float, p: Float) {
        if (count >= capacity) return
        type[count] = t; x[count] = px; y[count] = py; power[count] = p; count++
    }
    fun clear() { count = 0 }
}
