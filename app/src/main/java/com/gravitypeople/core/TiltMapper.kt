package com.gravitypeople.core

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Convertit les valeurs brutes de l'accéléromètre (repère appareil, portrait : x droite, y haut, z hors écran,
 * force spécifique = −gravité) en vecteur de gravité *écran* (x droite, y bas).
 *
 * - roll  = inclinaison latérale (bord droit vers le bas > 0) -> gravité gauche/droite
 * - pitch = bascule avant/arrière par rapport à la position neutre calibrée
 *   -> réduit la composante verticale, puis l'inverse au-delà de ±90°/gain (gravité vers le haut de l'écran).
 * Une zone morte et la calibration évitent la dérive ; la sensibilité règle le gain.
 */
class TiltMapper {
    var sensitivity = 1f
    /** Position neutre par défaut : téléphone tenu incliné d'environ 25° vers l'arrière. */
    var neutralPitch = 0.45f
    var neutralRoll = 0f
    var deadZone = 0.035f
    /** Sortie : gx, gy (écran, normalisé, unité = direction) et strength (0..1). */
    var outX = 0f; private set
    var outY = 1f; private set
    var outStrength = 1f; private set

    fun calibrate(ax: Float, ay: Float, az: Float) {
        if (norm(ax, ay, az) < 1f) return
        neutralPitch = pitchOf(ay, az)
        neutralRoll = rollOf(ax, ay, az)
    }

    fun map(ax: Float, ay: Float, az: Float) {
        val n = norm(ax, ay, az)
        if (n < 1f) { outX = 0f; outY = 1f; outStrength = 0.1f; return } // chute libre : quasi apesanteur
        val dp = dz(MathUtil.wrapAngle(pitchOf(ay, az) - neutralPitch))
        val dr = dz(MathUtil.wrapAngle(rollOf(ax, ay, az) - neutralRoll))
        val rr = dr * 1.6f * sensitivity
        val pp = dp * 1.2f * sensitivity
        val vx = sin(rr)
        val vy = cos(rr) * cos(pp)
        val m = sqrt(vx * vx + vy * vy)
        if (m < 1e-3f) { outStrength = 0f; return }
        outX = vx / m; outY = vy / m
        outStrength = MathUtil.smoothstep((m - 0.05f) / 0.4f)
    }

    private fun dz(a: Float): Float { val v = abs(a) - deadZone; return if (v <= 0f) 0f else if (a < 0f) -v else v }
    private fun norm(x: Float, y: Float, z: Float) = sqrt(x * x + y * y + z * z)
    private fun pitchOf(ay: Float, az: Float) = atan2(az, ay)
    private fun rollOf(ax: Float, ay: Float, az: Float): Float {
        val n = norm(ax, ay, az)
        return asin(MathUtil.clamp(-ax / n, -1f, 1f))
    }
}

/** Filtre passe-bas exponentiel (filtre les vibrations de la main). */
class LowPass3(private val tau: Float = 0.05f) {
    var x = 0f; var y = 0f; var z = 0f
    private var init = false
    fun update(ax: Float, ay: Float, az: Float, dt: Float) {
        if (!init) { x = ax; y = ay; z = az; init = true; return }
        val k = MathUtil.expSmooth(dt, tau)
        x += (ax - x) * k; y += (ay - y) * k; z += (az - z) * k
    }
}
