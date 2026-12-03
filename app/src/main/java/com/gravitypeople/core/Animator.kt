package com.gravitypeople.core

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

object Eyes { const val OPEN = 0; const val WIDE = 1; const val CLOSED = 2; const val DIZZY = 3 }
object Mouth { const val SMILE = 0; const val O = 1; const val FLAT = 2; const val WAVY = 3; const val OPEN = 4; const val GRIT = 5 }

/** Points du squelette en coordonnées monde, prêts à être dessinés. Index 0 = membre proche, 1 = lointain. */
class Rig {
    var hipX = 0f; var hipY = 0f
    var shX = 0f; var shY = 0f
    var headX = 0f; var headY = 0f
    val kneeX = FloatArray(2); val kneeY = FloatArray(2)
    val footX = FloatArray(2); val footY = FloatArray(2)
    val elbX = FloatArray(2); val elbY = FloatArray(2)
    val handX = FloatArray(2); val handY = FloatArray(2)
    /** Axes de la tête en monde : (fx,fy) = avant (miroir inclus), (ux,uy) = haut. */
    var headFX = 1f; var headFY = 0f; var headUX = 0f; var headUY = -1f
    var eyes = Eyes.OPEN; var mouth = Mouth.SMILE
    var lookX = 0f
    var blink = false
}

/**
 * Animation procédurale : à partir de l'état physique (phi, phase de marche, état...) calcule
 * un squelette articulé. Les pieds/mains sont plaqués sur le plan de contact et les membres résolus par IK 2 os.
 * Repère local : lx vers l'avant, ly vers le haut ; angle θ = 0 pend vers le bas, >0 vers l'avant.
 */
class CharacterAnimator {
    val rig = Rig()
    private var hx = 0f; private var hy = 0f
    private var ax = 0f; private var ay = 0f
    private var sx = 0f; private var sy = 0f
    private val ua = FloatArray(2); private val fa = FloatArray(2)
    private val fx = FloatArray(2); private val fy = FloatArray(2); private val plant = FloatArray(2)
    private var psi = 0f; private var headTilt = 0f; private var bob = 0f
    private var cx = 0f; private var cy = 0f
    private var ikKX = 0f; private var ikKY = 0f; private var ikTX = 0f; private var ikTY = 0f

    private fun wx(lx: Float, ly: Float) = hx + ax * ly + sx * lx
    private fun wy(lx: Float, ly: Float) = hy + ay * ly + sy * lx

    private fun plane(c: Character, px: Float, py: Float, off: Float, pull: Float) {
        cx = px; cy = py
        if (!c.hasGround) return
        val sd = (px - c.gqx) * c.gnx + (py - c.gqy) * c.gny - off
        if (sd < 0f) { cx = px - c.gnx * sd; cy = py - c.gny * sd }
        else if (pull > 0f) { cx = px - c.gnx * sd * pull; cy = py - c.gny * sd * pull }
    }

    /** IK 2 os : choisit le coude/genou le plus proche de (prefX, prefY). */
    private fun ik(sx0: Float, sy0: Float, tx0: Float, ty0: Float, l1: Float, l2: Float, prefX: Float, prefY: Float) {
        var dx = tx0 - sx0; var dy = ty0 - sy0
        var d = sqrt(dx * dx + dy * dy)
        val maxR = l1 + l2 - 0.002f; val minR = abs(l1 - l2) + 0.01f
        if (d < 1e-5f) { dx = 0f; dy = 1f; d = 1e-5f }
        val dd = MathUtil.clamp(d, minR, maxR)
        val ux = dx / d; val uy = dy / d
        ikTX = sx0 + ux * dd; ikTY = sy0 + uy * dd
        val base = atan2(uy, ux)
        val cosA = MathUtil.clamp((l1 * l1 + dd * dd - l2 * l2) / (2f * l1 * dd), -1f, 1f)
        val a = acos(cosA)
        val k1x = sx0 + cos(base + a) * l1; val k1y = sy0 + sin(base + a) * l1
        val k2x = sx0 + cos(base - a) * l1; val k2y = sy0 + sin(base - a) * l1
        val d1 = (k1x - prefX) * (k1x - prefX) + (k1y - prefY) * (k1y - prefY)
        val d2 = (k2x - prefX) * (k2x - prefX) + (k2y - prefY) * (k2y - prefY)
        if (d1 <= d2) { ikKX = k1x; ikKY = k1y } else { ikKX = k2x; ikKY = k2y }
    }

    private fun idlePose(c: Character, t: Float, grav: Float) {
        for (i in 0..1) {
            val side = if (i == 0) 1f else -1f
            ua[i] = grav + 0.06f * sin(t * 1.6f + i * 2.3f + c.seed * 6f) + 0.10f * side
            fa[i] = ua[i] + 0.22f + 0.05f * sin(t * 1.3f + i)
            fx[i] = 0.05f * side; fy[i] = -Dim.STAND; plant[i] = 1f
        }
        psi = 0.03f; headTilt = 0.08f * sin(t * 0.7f + c.seed * 9f); bob = sin(t * 2.4f + c.seed * 5f) * 0.008f
    }

    private fun walkPose(c: Character, t: Float, grav: Float, w: Float, run: Float) {
        val ph = c.walkPhase
        val amp = 0.15f + 0.07f * run; val lift = 0.085f + 0.07f * run
        for (i in 0..1) {
            val p = ph + i * PI_F
            val lx = amp * cos(p)
            val l = lift * max(0f, -sin(p))
            fx[i] = MathUtil.lerp(fx[i], lx, w)
            fy[i] = fy[i] + (-Dim.STAND + l - fy[i]) * w
            plant[i] = MathUtil.lerp(1f, 1f - MathUtil.clamp(l / 0.03f, 0f, 1f), w)
            val sw = (0.45f + 0.35f * run) * cos(p + PI_F)
            val a = grav * 0.7f + sw
            ua[i] = MathUtil.lerp(ua[i], a, w)
            fa[i] = MathUtil.lerp(fa[i], a + 0.3f + 0.6f * run + 0.25f * max(0f, sw), w)
        }
        psi = MathUtil.lerp(psi, 0.04f + 0.14f * run, w)
        bob = MathUtil.lerp(bob, -cos(2f * ph) * (0.012f + 0.02f * run), w)
    }

    /** Calcule le squelette de [c] à l'instant [t] (secondes) dans [rig]. */
    fun build(c: Character, t: Float): Rig {
        val fs = c.facing * c.faceRel
        hx = c.x; hy = c.y
        ax = c.axx; ay = c.axy
        sx = -ay * fs; sy = ax * fs
        val grav = c.phi * c.facing
        val st = c.state
        var eyes = Eyes.OPEN; var mouth = Mouth.SMILE

        idlePose(c, t, grav)
        when (st) {
            CState.IDLE, CState.WALK, CState.RUN, CState.GREET -> {
                walkPose(c, t, grav, c.walkBlend, c.runBlend)
                if (st == CState.RUN) mouth = Mouth.OPEN
                if (st == CState.GREET) {
                    ua[0] = 2.6f + 0.25f * sin(t * 11f); fa[0] = ua[0] + 0.5f * sin(t * 11f + 1f) + 0.3f
                    headTilt = 0.15f
                }
                if (c.surprise > 0f) { eyes = Eyes.WIDE; mouth = Mouth.O }
            }
            CState.STUMBLE -> {
                walkPose(c, t, grav, 1f, 0.5f)
                val ar = MathUtil.clamp(abs(c.phi) * 1.5f + abs(c.omega) * 0.35f, 0.3f, 1f)
                for (i in 0..1) {
                    ua[i] = grav * 0.5f + 2.2f + sin(t * 16f + i * 2.4f) * 0.7f * ar
                    fa[i] = ua[i] + 0.6f * sin(t * 20f + i)
                }
                eyes = Eyes.WIDE; mouth = Mouth.O
            }
            CState.AIR -> {
                for (i in 0..1) {
                    ua[i] = grav + 2.45f + 0.3f * sin(t * 9f + i * 1.9f)
                    fa[i] = ua[i] + 0.4f * sin(t * 11f + i)
                }
                fx[0] = 0.16f; fy[0] = -0.30f; fx[1] = -0.04f; fy[1] = -0.34f; plant[0] = 0f; plant[1] = 0f
                psi = 0.05f
                eyes = if (c.vx * c.vx + c.vy * c.vy > 36f) Eyes.WIDE else Eyes.OPEN
                mouth = Mouth.OPEN
            }
            CState.FALLING -> {
                val belly = c.fallSide * c.facing > 0f
                for (i in 0..1) {
                    if (belly) { ua[i] = grav * 0.85f + 0.15f * sin(t * 13f + i * 2f); fa[i] = ua[i] + 0.15f }
                    else { ua[i] = 2.5f + 0.2f * grav + 0.5f * sin(t * 14f + i * 2.2f); fa[i] = ua[i] + 0.4f * sin(t * 16f) }
                }
                if (belly) { fx[0] = -0.12f; fy[0] = -0.36f; fx[1] = -0.04f; fy[1] = -0.40f }
                else { fx[0] = 0.14f; fy[0] = -0.34f; fx[1] = 0.07f; fy[1] = -0.40f }
                plant[0] = 0f; plant[1] = 0f
                psi = if (belly) 0.15f else -0.1f
                eyes = Eyes.WIDE; mouth = Mouth.O
            }
            CState.LYING -> {
                val belly = c.fallSide * c.facing > 0f
                val struggle = MathUtil.smoothstep((c.lyingTime - (c.recoverTime - 0.6f)) / 0.6f)
                for (i in 0..1) {
                    val side = if (i == 0) 1f else -1f
                    val tw = 0.06f * sin(t * 9f + i * 2f) * (0.3f + struggle)
                    if (belly) { ua[i] = grav * 0.7f + 0.2f * side + tw; fa[i] = ua[i] + 0.2f }
                    else { ua[i] = grav + 0.5f * side + tw; fa[i] = ua[i] + 0.2f }
                    fx[i] = 0.06f * side; fy[i] = -0.40f; plant[i] = 0f
                }
                psi = 0f; headTilt = 0.1f * sin(t * 3f)
                eyes = if (c.lyingTime < 1.2f) Eyes.DIZZY else Eyes.CLOSED
                mouth = if (struggle > 0.5f) Mouth.GRIT else Mouth.WAVY
            }
            CState.GETUP -> {
                val p = c.getupProgress; val e = MathUtil.smoothstep(p)
                val toIdle = MathUtil.smoothstep((p - 0.6f) / 0.4f)
                for (i in 0..1) {
                    val side = if (i == 0) 1f else -1f
                    ua[i] = MathUtil.lerp(grav, ua[i], toIdle); fa[i] = MathUtil.lerp(grav, fa[i], toIdle)
                    fx[i] = 0.07f * side; fy[i] = -(0.20f + 0.22f * e); plant[i] = 1f
                }
                psi = 0.3f * (1f - e); mouth = Mouth.GRIT
            }
        }
        if (st != CState.LYING && st != CState.FALLING && c.surprise > 0.3f && eyes == Eyes.OPEN) eyes = Eyes.WIDE

        // Haut du corps
        val sq = 1f - c.landSquash * 0.4f
        val shLX = sin(psi) * Dim.TORSO * sq
        val shLY = cos(psi) * Dim.TORSO * sq + bob
        val hdx = sin(psi + headTilt); val hdy = cos(psi + headTilt)
        val hcLX = shLX + hdx * (Dim.NECK + Dim.HEAD_R)
        val hcLY = shLY + hdy * (Dim.NECK + Dim.HEAD_R) - c.landSquash * 0.1f

        val r = rig
        r.hipX = hx; r.hipY = hy
        r.shX = wx(shLX, shLY); r.shY = wy(shLX, shLY)
        r.headX = wx(hcLX, hcLY); r.headY = wy(hcLX, hcLY)
        // axes de la tête : avant = s*(cos tilt) + a*(...) ; on réutilise hdx/hdy (haut local de la tête)
        val hupX = ax * hdy + sx * hdx; val hupY = ay * hdy + sy * hdx
        val hfX = sx * hdy - ax * hdx; val hfY = sy * hdy - ay * hdx
        r.headUX = hupX; r.headUY = hupY; r.headFX = hfX; r.headFY = hfY

        // Jambes
        for (i in 0..1) {
            val tx = wx(fx[i], fy[i]); val ty = wy(fx[i], fy[i])
            plane(c, tx, ty, 0.04f, plant[i])
            ik(hx, hy, cx, cy, Dim.LEG1, Dim.LEG2, (hx + cx) * 0.5f + sx * c.facing * 0.2f, (hy + cy) * 0.5f + sy * c.facing * 0.2f)
            r.kneeX[i] = ikKX; r.kneeY[i] = ikKY; r.footX[i] = ikTX; r.footY[i] = ikTY
        }
        // Bras (cinématique directe puis plaquage des mains)
        for (i in 0..1) {
            val ex = shLX + sin(ua[i]) * Dim.ARM1; val ey = shLY - cos(ua[i]) * Dim.ARM1
            val hxl = ex + sin(fa[i]) * Dim.ARM2; val hyl = ey - cos(fa[i]) * Dim.ARM2
            val wex = wx(ex, ey); val wey = wy(ex, ey)
            plane(c, wx(hxl, hyl), wy(hxl, hyl), 0.045f, 0f)
            ik(r.shX, r.shY, cx, cy, Dim.ARM1, Dim.ARM2, wex, wey)
            r.elbX[i] = ikKX; r.elbY[i] = ikKY; r.handX[i] = ikTX; r.handY[i] = ikTY
        }
        r.eyes = eyes; r.mouth = mouth
        r.lookX = if (st == CState.IDLE) 0.4f * sin(t * 0.5f + c.seed * 7f) + 0.6f else 1f
        r.blink = ((t * 0.37f + c.seed * 13.1f) % 1f) < 0.03f
        return r
    }
}
