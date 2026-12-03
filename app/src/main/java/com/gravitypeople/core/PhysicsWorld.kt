package com.gravitypeople.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Monde physique 2D des personnages.
 *
 * Chaque personnage est un corps rigide *position seule* (4 cercles le long de son axe) +
 * un pendule inversé pour l'équilibre (phi, omega) mesuré par rapport à la direction « haut » de la gravité.
 * Quand la gravité tourne, le corps ne tourne pas instantanément : phi est perturbé et le personnage
 * doit se rattraper (STUMBLE) ou tombe (FALLING -> LYING -> GETUP).
 *
 * Repère : x vers la droite, y vers le bas (écran). up = -gravité, tan = rot90(up).
 */
class PhysicsWorld(val level: Level, seed: Long = 12345L) {
    val chars = ArrayList<Character>()
    val gravity = GravityField()
    val events = EventQueue()
    val rng = Rng(seed)
    private val brain = Brain(this)
    var time = 0f; private set

    var upX = 0f; private set
    var upY = -1f; private set
    var tanX = 1f; private set
    var tanY = 0f; private set
    private var gAcc = G
    private var uAng = -HALF_PI_F

    fun addCharacter(p: Personality, x: Float, y: Float, facing: Float = 1f): Character {
        val c = Character(chars.size, p)
        c.x = x; c.y = y; c.facing = facing
        c.brainTimer = rng.nextFloat() * 0.1f
        c.modeTimer = rng.range(0.2f, 2f)
        c.intentDir = if (rng.chance(0.6f)) facing else 0f
        c.axx = 0f; c.axy = -1f
        chars.add(c)
        return c
    }

    fun clearCharacters() { chars.clear() }

    /** Pichenette : impulsion + déséquilibre (interaction tactile). */
    fun poke(c: Character, ix: Float, iy: Float) {
        c.vx += ix; c.vy += iy
        c.omega += rng.sign() * 2.5f
        c.surprise = 1f
        c.grounded = false
    }

    fun step(dt: Float) {
        time += dt
        gravity.update(dt)
        gAcc = G * gravity.strength
        upX = -gravity.dirX; upY = -gravity.dirY
        tanX = -upY; tanY = upX
        uAng = atan2(upY, upX)
        val n = chars.size
        for (i in 0 until n) preStep(chars[i], dt)
        for (it in 0 until 3) {
            for (i in 0 until n) collideEnv(chars[i])
            collideChars()
        }
        for (i in 0 until n) postStep(chars[i], dt)
    }

    // ------------------------------------------------------------------ pré-étape

    private fun updateAxes(c: Character) {
        val cp = cos(c.phi); val sp = sin(c.phi)
        c.axx = upX * cp - upY * sp
        c.axy = upX * sp + upY * cp
    }

    private fun isStanding(s: CState) = s == CState.IDLE || s == CState.WALK || s == CState.RUN || s == CState.GREET
    private fun isControllable(s: CState) = isStanding(s) || s == CState.STUMBLE

    private fun preStep(c: Character, dt: Float) {
        if (c.hasPrevU) c.phi = MathUtil.wrapAngle(c.phi - MathUtil.wrapAngle(uAng - c.prevUAng)) else c.hasPrevU = true
        c.prevUAng = uAng
        c.stateTime += dt
        c.greetTimer = maxOf(0f, c.greetTimer - dt)
        c.surprise = maxOf(0f, c.surprise - dt)
        c.jumpCooldown -= dt; c.landSquash = maxOf(0f, c.landSquash - dt * 0.8f)
        c.faceRel = minOf(1f, c.faceRel + 6f * dt)
        c.brainTimer -= dt
        if (c.brainTimer <= 0f) { brain.think(c, 0.07f); c.brainTimer = 0.05f + rng.nextFloat() * 0.04f }
        updateAxes(c)

        val controllable = isControllable(c.state)
        c.vtBefore = c.vx * tanX + c.vy * tanY
        c.vx += gravity.dirX * gAcc * dt
        c.vy += gravity.dirY * gAcc * dt

        c.driveActive = false; c.driveDvT = 0f
        if (c.grounded && controllable) {
            var tnx = -c.gny; var tny = c.gnx
            if (tnx * tanX + tny * tanY < 0f) { tnx = -tnx; tny = -tny }
            var dir = c.intentDir
            var spd = BASE_WALK * c.p.speed * (if (c.intentRun) 1.9f else 1f)
            var accel = 20f
            if (c.state == CState.STUMBLE) {
                dir = if (abs(c.phi) > 0.08f) MathUtil.sign(c.phi) else 0f
                spd = MathUtil.clamp(abs(c.phi) * 6f + abs(c.omega) * 0.5f, 0f, 3.2f); accel = 30f
            } else if (c.state == CState.GREET) dir = 0f
            if (dir != 0f) {
                c.driveActive = true
                val vt = c.vx * tnx + c.vy * tny
                val dv = MathUtil.clamp(dir * spd - vt, -accel * dt, accel * dt)
                c.vx += tnx * dv; c.vy += tny * dv
                c.driveDvT = dv * (tnx * tanX + tny * tanY)
            }
            if (c.intentJump && c.jumpCooldown <= 0f && c.state != CState.STUMBLE) {
                val jv = JUMP_V * (0.9f + 0.1f * c.p.agility)
                c.vx += upX * jv + tanX * c.facing * 1.0f; c.vy += upY * jv + tanY * c.facing * 1.0f
                c.jumpCooldown = 0.7f; c.grounded = false; c.airTime = 0f
                events.add(Ev.HOP, c.x, c.y, 0.5f)
            }
        }
        c.intentJump = false
        // Contrôle aérien léger : permet de franchir un rebord après un saut.
        if (!c.grounded && c.state == CState.AIR && c.intentDir != 0f) {
            val vt = c.vx * tanX + c.vy * tanY
            val dv = MathUtil.clamp(c.intentDir * BASE_WALK * c.p.speed * 1.2f - vt, -9f * dt, 9f * dt)
            c.vx += tanX * dv; c.vy += tanY * dv
        }
        val sp2 = c.vx * c.vx + c.vy * c.vy
        if (sp2 > MAX_SPEED * MAX_SPEED) { val k = MAX_SPEED / sqrt(sp2); c.vx *= k; c.vy *= k }
        c.x += c.vx * dt; c.y += c.vy * dt
        c.bestNU = -1f; c.impact = 0f
    }

    // ------------------------------------------------------------------ collisions

    private fun frictionFor(c: Character, nu: Float): Float {
        if (nu < 0.3f) return 0.25f
        if (c.driveActive && nu > 0.55f) return 0.06f
        return when (c.state) {
            CState.LYING, CState.FALLING, CState.GETUP -> 0.55f
            CState.STUMBLE -> 0.6f
            else -> 0.8f
        }
    }

    private fun contactResponse(c: Character, nx: Float, ny: Float, qx: Float, qy: Float) {
        val nu = nx * upX + ny * upY
        if (nu > c.bestNU) { c.bestNU = nu; c.gnx = nx; c.gny = ny; c.gqx = qx; c.gqy = qy }
        val vn = c.vx * nx + c.vy * ny
        if (vn < 0f) {
            val e = if (-vn > 3.5f) 0.12f else 0f
            c.vx -= (1f + e) * vn * nx; c.vy -= (1f + e) * vn * ny
            if (-vn > c.impact) c.impact = -vn
            val vtx = c.vx - (c.vx * nx + c.vy * ny) * nx
            val vty = c.vy - (c.vx * nx + c.vy * ny) * ny
            val vt = sqrt(vtx * vtx + vty * vty)
            if (vt > 1e-5f) {
                val jf = minOf(vt, frictionFor(c, nu) * (-vn) * (1f + e))
                c.vx -= jf * vtx / vt; c.vy -= jf * vty / vt
            }
        }
    }

    private fun collideEnv(c: Character) {
        val boxes = level.boxes
        for (i in 0 until 4) {
            for (bi in boxes.indices) {
                val b = boxes[bi]
                val cx = c.x + c.axx * CIRCLE_H[i]; val cy = c.y + c.axy * CIRCLE_H[i]
                val qx = MathUtil.clamp(cx, b.x, b.x + b.w); val qy = MathUtil.clamp(cy, b.y, b.y + b.h)
                var dx = cx - qx; var dy = cy - qy
                val d2 = dx * dx + dy * dy
                if (d2 >= (CIRCLE_R + SKIN) * (CIRCLE_R + SKIN)) continue
                var nx: Float; var ny: Float; var pen: Float; var px = qx; var py = qy
                if (d2 > 1e-8f) {
                    val d = sqrt(d2); nx = dx / d; ny = dy / d; pen = CIRCLE_R - d
                } else {
                    val l = cx - b.x; val r = b.x + b.w - cx; val t = cy - b.y; val bt = b.y + b.h - cy
                    val m = minOf(minOf(l, r), minOf(t, bt))
                    nx = 0f; ny = 0f
                    if (m == l) { nx = -1f; px = b.x } else if (m == r) { nx = 1f; px = b.x + b.w }
                    else if (m == t) { ny = -1f; py = b.y } else { ny = 1f; py = b.y + b.h }
                    pen = CIRCLE_R + m
                }
                if (pen > 0f) { c.x += nx * pen; c.y += ny * pen }
                contactResponse(c, nx, ny, px, py)
            }
        }
    }

    private fun collideChars() {
        val n = chars.size
        for (a in 0 until n) {
            val A = chars[a]
            for (b in a + 1 until n) {
                val B = chars[b]
                val ddx = B.x - A.x; val ddy = B.y - A.y
                if (ddx * ddx + ddy * ddy > 1.7f * 1.7f) continue
                for (ia in 0 until 4) for (ib in 0 until 4) {
                    val ax = A.x + A.axx * CIRCLE_H[ia]; val ay = A.y + A.axy * CIRCLE_H[ia]
                    val bx = B.x + B.axx * CIRCLE_H[ib]; val by = B.y + B.axy * CIRCLE_H[ib]
                    var dx = bx - ax; var dy = by - ay
                    val rr = 2f * CIRCLE_R * 0.92f
                    val d2 = dx * dx + dy * dy
                    if (d2 >= (rr + SKIN) * (rr + SKIN)) continue
                    var d = sqrt(d2)
                    if (d < 1e-5f) { dx = 0f; dy = -1f; d = 1f }
                    val nx = dx / d; val ny = dy / d
                    val pen = rr - d
                    if (pen > 0f) {
                        A.x -= nx * pen * 0.5f; A.y -= ny * pen * 0.5f
                        B.x += nx * pen * 0.5f; B.y += ny * pen * 0.5f
                    }
                    val vn = (B.vx - A.vx) * nx + (B.vy - A.vy) * ny
                    if (vn < 0f) {
                        val j = -(1f + 0.25f) * vn * 0.5f
                        A.vx -= j * nx; A.vy -= j * ny; B.vx += j * nx; B.vy += j * ny
                        if (-vn > 1.3f && A.bumpOk() && B.bumpOk()) {
                            events.add(Ev.BUMP, (A.x + B.x) * 0.5f, (A.y + B.y) * 0.5f, minOf(1f, -vn / 5f))
                            A.surprise = maxOf(A.surprise, 0.5f); B.surprise = maxOf(B.surprise, 0.5f)
                            A.lastBump = time; B.lastBump = time
                        }
                    }
                    // B s'appuie sur A (normale pour B = n), A sur B (normale = -n)
                    if (nx * upX + ny * upY > B.bestNU) { B.bestNU = nx * upX + ny * upY; B.gnx = nx; B.gny = ny; B.gqx = bx - nx * CIRCLE_R; B.gqy = by - ny * CIRCLE_R }
                    if (-nx * upX - ny * upY > A.bestNU) { A.bestNU = -nx * upX - ny * upY; A.gnx = -nx; A.gny = -ny; A.gqx = ax + nx * CIRCLE_R; A.gqy = ay + ny * CIRCLE_R }
                }
            }
        }
    }

    private fun Character.bumpOk() = time - lastBump > 0.25f

    // ------------------------------------------------------------------ post-étape : équilibre et états

    private fun alertNear(x: Float, y: Float, except: Character) {
        for (i in chars.indices) {
            val o = chars[i]
            if (o === except) continue
            val dx = o.x - x; val dy = o.y - y
            if (dx * dx + dy * dy < 9f) o.surprise = maxOf(o.surprise, 0.9f)
        }
    }

    private fun lyingTarget(c: Character): Float {
        if (!c.hasGround) return c.fallSide * HALF_PI_F
        var tnx = -c.gny; var tny = c.gnx
        if (tnx * tanX + tny * tanY < 0f) { tnx = -tnx; tny = -tny }
        return MathUtil.wrapAngle(atan2(c.fallSide * tny, c.fallSide * tnx) - uAng)
    }

    private fun postStep(c: Character, dt: Float) {
        val was = c.grounded
        c.hasGround = c.bestNU > 0.3f
        val now = c.bestNU > 0.55f
        c.grounded = now
        if (now) { c.groundTime += dt; c.airTime = 0f } else { c.airTime += dt; c.groundTime = 0f }
        val agility = c.p.agility

        if (now) {
            val d = MathUtil.clamp((c.vx * tanX + c.vy * tanY) - c.vtBefore - c.driveDvT, -6f, 6f)
            c.omega -= d * REACT * cos(c.phi) / (0.6f + 0.4f * agility)
        }
        if (!was && now) onLand(c)
        if (now && c.state == CState.AIR) { c.state = CState.IDLE; c.stateTime = 0f }
        if (!now && c.airTime > 0.12f && (isControllable(c.state))) setState(c, CState.AIR)

        if (isStanding(c.state)) {
            val ns = if (c.greetTimer > 0f) CState.GREET else if (c.intentDir == 0f) CState.IDLE else if (c.intentRun) CState.RUN else CState.WALK
            if (ns != c.state) setState(c, ns)
        }
        c.faceFix()

        val gp = maxOf(gAcc, 3f) / LP
        when (c.state) {
            CState.IDLE, CState.WALK, CState.RUN, CState.GREET, CState.STUMBLE -> standingUpdate(c, dt, gp)
            CState.AIR -> {
                c.omega += (-5f * c.phi - 2f * c.omega) * dt
                c.phi = MathUtil.wrapAngle(c.phi + c.omega * dt)
            }
            CState.FALLING -> {
                c.omega += (gp * 1.3f * sin(c.phi) - 0.6f * c.omega) * dt
                c.phi = MathUtil.wrapAngle(c.phi + c.omega * dt)
                if (abs(c.phi) >= LIE_ANGLE) {
                    c.fallSide = MathUtil.sign(c.phi)
                    setState(c, CState.LYING)
                    c.lyingTime = 0f; c.recoverTime = (0.9f + rng.nextFloat() * 1.2f) * c.p.recovery
                    events.add(Ev.THUD, c.x, c.y, MathUtil.clamp(abs(c.omega) / 5f + 0.3f, 0.3f, 1f))
                    c.landSquash = 0.2f; c.omega = 0f
                    alertNear(c.x, c.y, c)
                } else if (c.grounded && abs(c.phi) < 0.3f && abs(c.omega) < 1f) setState(c, CState.STUMBLE)
            }
            CState.LYING -> {
                c.lyingTime += dt; c.omega = 0f
                val diff = MathUtil.wrapAngle(lyingTarget(c) - c.phi)
                c.phi = MathUtil.wrapAngle(c.phi + diff * minOf(1f, 9f * dt))
                if (c.grounded && c.lyingTime > c.recoverTime && c.bestNU > 0.8f && gravity.strength > 0.4f) {
                    c.getupProgress = 0f; setState(c, CState.GETUP)
                }
            }
            CState.GETUP -> {
                c.getupProgress += dt / (1.25f / (0.7f + 0.6f * agility))
                c.omega = 0f
                if ((!c.grounded && c.airTime > 0.25f) || c.bestNU < 0.7f) {
                    setState(c, CState.LYING); c.lyingTime = c.recoverTime * 0.5f
                } else {
                    c.phi = lyingTarget(c) * (1f - MathUtil.smoothstep(c.getupProgress))
                    if (c.getupProgress >= 1f) {
                        c.phi = 0f; c.omega = (rng.nextFloat() - 0.5f) * 0.8f
                        setState(c, CState.IDLE); c.modeTimer = rng.range(0.3f, 1.2f)
                        events.add(Ev.GETUP, c.x, c.y, 0.4f)
                    }
                }
            }
        }
        advanceWalk(c, dt)
    }

    private fun Character.faceFix() { if (faceRel > 1f) faceRel = 1f }

    private fun setState(c: Character, s: CState) { c.state = s; c.stateTime = 0f }

    private fun standingUpdate(c: Character, dt: Float, gp: Float) {
        val skill = c.p.agility
        val stumbling = c.state == CState.STUMBLE
        val vt = c.vx * tanX + c.vy * tanY
        val phiT = if (c.state == CState.WALK || c.state == CState.RUN) MathUtil.clamp(vt * 0.03f, -0.12f, 0.12f) else 0f
        val crit = 0.42f + 0.28f * skill
        var kp = 38f + 70f * skill
        if (stumbling) kp *= 1.25f
        val kd = 2f * 0.75f * sqrt(maxOf(1f, kp - gp))
        var tq = -(kp * (c.phi - phiT) + kd * c.omega)
        val tmax = gp * sin(crit) * (if (stumbling) 1.3f else 1f)
        tq = MathUtil.clamp(tq, -tmax, tmax)
        c.omega += (rng.nextFloat() - 0.5f) * c.p.clumsiness * 10f * dt
        if (c.state == CState.WALK || c.state == CState.RUN) {
            val chance = c.p.clumsiness * 0.03f * (if (c.state == CState.RUN) 2.5f else 1f)
            if (rng.nextFloat() < chance * dt) {
                c.omega += MathUtil.sign(vt) * (2.5f + rng.nextFloat() * 2f)
                events.add(Ev.STUMBLE, c.x, c.y, 0.3f)
            }
        }
        c.omega += (gp * sin(c.phi) + tq) * dt
        c.phi += c.omega * dt
        val a = abs(c.phi)
        if ((a > crit * 1.05f && c.phi * c.omega > 0f) || a > crit * 1.5f) {
            c.fallSide = MathUtil.sign(c.phi); c.surprise = 1.2f
            setState(c, CState.FALLING)
        } else if (!stumbling && (a > 0.24f || abs(c.omega) > 1.8f)) {
            setState(c, CState.STUMBLE); c.calmTimer = 0f
        } else if (stumbling) {
            if (a < 0.14f && abs(c.omega) < 0.9f) { c.calmTimer += dt; if (c.calmTimer > 0.25f) setState(c, CState.IDLE) } else c.calmTimer = 0f
        }
    }

    private fun onLand(c: Character) {
        val imp = c.impact
        if (imp > 2.2f) events.add(Ev.THUD, c.x, c.y, MathUtil.clamp(imp / 9f, 0.1f, 1f))
        c.landSquash = minOf(0.22f, imp * 0.025f)
        if (isControllable(c.state) || c.state == CState.AIR) {
            val hard = 8.5f + 2.5f * c.p.agility
            val sgn = if (abs(c.vtBefore) > 0.3f) MathUtil.sign(c.vtBefore) else rng.sign()
            if (imp > hard) {
                c.omega += sgn * (3f + imp * 0.15f); c.fallSide = sgn; c.surprise = 1.2f
                setState(c, CState.FALLING)
            } else if (imp > 5f) {
                c.omega += sgn * (imp - 4f) * 0.5f * (1.3f - 0.5f * c.p.agility)
            }
        }
    }

    private fun advanceWalk(c: Character, dt: Float) {
        if (!(c.grounded && (isControllable(c.state)))) { c.walkBlend = MathUtil.approach(c.walkBlend, 0f, 6f * dt); c.runBlend = MathUtil.approach(c.runBlend, 0f, 5f * dt); return }
        var tnx = -c.gny; var tny = c.gnx
        if (tnx * tanX + tny * tanY < 0f) { tnx = -tnx; tny = -tny }
        val vtan = c.vx * tnx + c.vy * tny
        val sp = abs(vtan)
        c.walkBlend = MathUtil.approach(c.walkBlend, if (sp > 0.25f) 1f else 0f, 6f * dt)
        c.runBlend = MathUtil.approach(c.runBlend, if (c.state == CState.RUN && sp > 2f) 1f else 0f, 5f * dt)
        if (sp > 0.15f) {
            val dirSign = if (vtan * c.facing * (tnx * tanX + tny * tanY) >= 0f) 1f else -1f
            c.walkPhase += dirSign * TWO_PI_F * sp / 0.78f * dt
            val half = kotlin.math.floor(c.walkPhase / PI_F).toInt()
            if (half != c.stepHalf) {
                c.stepHalf = half
                if (sp > 0.8f) events.add(Ev.STEP, c.x, c.y, MathUtil.clamp(sp / 3f, 0.15f, 0.6f))
            }
        }
    }

    companion object {
        const val G = 14f
        const val LP = 0.5f
        const val SKIN = 0.01f
        const val CIRCLE_R = 0.15f
        val CIRCLE_H = floatArrayOf(-0.27f, 0f, 0.22f, 0.50f)
        const val MAX_SPEED = 22f
        const val BASE_WALK = 1.35f
        const val JUMP_V = 4.6f
        const val REACT = 0.55f
        const val LIE_ANGLE = 1.38f
    }
}
