package com.gravitypeople.core

import kotlin.math.exp

const val PI_F: Float = 3.14159274f
const val TWO_PI_F: Float = 6.28318548f
const val HALF_PI_F: Float = 1.57079637f

/** Petites fonctions mathématiques sans allocation. */
object MathUtil {
    fun clamp(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v
    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI_F) r -= TWO_PI_F
        while (r < -PI_F) r += TWO_PI_F
        return r
    }
    fun smoothstep(t: Float): Float {
        val x = clamp(t, 0f, 1f)
        return x * x * (3f - 2f * x)
    }
    fun approach(cur: Float, target: Float, maxDelta: Float): Float =
        if (cur < target) minOf(cur + maxDelta, target) else maxOf(cur - maxDelta, target)
    /** Coefficient de lissage exponentiel indépendant du pas de temps. */
    fun expSmooth(dt: Float, tau: Float): Float = 1f - exp(-dt / tau)
    fun sign(v: Float): Float = if (v < 0f) -1f else 1f
}

/** Générateur pseudo-aléatoire déterministe (xorshift64), reproductible pour les tests. */
class Rng(seed: Long) {
    private var s: Long = if (seed == 0L) 0x2545F4914F6CDD1DL else seed
    fun nextLong(): Long {
        s = s xor (s shl 13); s = s xor (s ushr 7); s = s xor (s shl 17)
        return s
    }
    fun nextFloat(): Float = (nextLong() ushr 40).toInt() / 16777216f
    fun range(lo: Float, hi: Float): Float = lo + (hi - lo) * nextFloat()
    fun chance(p: Float): Boolean = nextFloat() < p
    fun sign(): Float = if ((nextLong() and 1L) == 0L) 1f else -1f
    fun nextInt(n: Int): Int = minOf((nextFloat() * n).toInt(), n - 1)
}
