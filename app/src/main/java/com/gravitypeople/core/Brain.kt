package com.gravitypeople.core

import kotlin.math.abs

/**
 * Comportements autonomes : chaque personnage décide de marcher, s'arrêter, se retourner,
 * sauter un obstacle bas, éviter un bord, saluer un voisin ou contourner un groupe.
 * Le cerveau ne produit que des *intentions* ; la physique décide de ce qui arrive vraiment.
 */
class Brain(private val w: PhysicsWorld) {

    fun think(c: Character, dt: Float) {
        c.modeTimer -= dt; c.socialCooldown -= dt; c.turnCooldown -= dt
        val st = c.state
        val standing = st == CState.IDLE || st == CState.WALK || st == CState.RUN || st == CState.GREET
        if (!standing || !c.grounded) { c.intentJump = false; return }
        if (c.greetTimer > 0f) { c.intentDir = 0f; c.intentRun = false; return }

        val rng = w.rng
        val lvl = w.level
        val ux = w.upX; val uy = w.upY; val tx = w.tanX; val ty = w.tanY
        val dir = if (c.intentDir != 0f) c.intentDir else c.facing

        // --- Capteurs d'obstacles ---
        val fx = c.x + tx * dir * 0.46f; val fy = c.y + ty * dir * 0.46f
        val kneeBlocked = lvl.isSolid(fx - ux * 0.28f, fy - uy * 0.28f)
        val hipBlocked = lvl.isSolid(fx, fy)
        val headBlocked = lvl.isSolid(fx + ux * 0.45f, fy + uy * 0.45f)
        val clearAbove = !lvl.isSolid(fx + ux * 0.30f, fy + uy * 0.30f)
        val canHop = (kneeBlocked || hipBlocked) && clearAbove && !headBlocked
        val wall = headBlocked || (hipBlocked && !canHop)
        val gx = c.x + tx * dir * 0.5f - ux * 0.66f; val gy = c.y + ty * dir * 0.5f - uy * 0.66f
        val edge = !lvl.isSolid(gx, gy) && !kneeBlocked

        // --- Voisins devant ---
        var ahead: Character? = null
        var aheadDist = 9f
        var crowd = 0
        for (i in w.chars.indices) {
            val o = w.chars[i]
            if (o === c) continue
            val rx = o.x - c.x; val ry = o.y - c.y
            val along = (rx * tx + ry * ty) * dir
            val lat = rx * ux + ry * uy
            if (abs(lat) < 0.8f && along > 0f && along < 1.6f) {
                crowd++
                if (along < aheadDist) { aheadDist = along; ahead = o }
            }
        }

        if (c.intentDir != 0f || st != CState.GREET) {
            if (wall || (kneeBlocked && !canHop)) {
                if (canHop && rng.chance(0.55f + 0.4f * c.p.impulsivity)) c.intentJump = true
                else if (c.turnCooldown <= 0f) turnAround(c, dir)
                return
            }
            if (canHop && rng.chance(0.5f + 0.4f * c.p.impulsivity)) { c.intentJump = true; return }
            if (edge && rng.chance(c.p.caution) && c.turnCooldown <= 0f) {
                if (rng.chance(0.5f)) { c.intentDir = 0f; c.modeTimer = rng.range(0.6f, 1.4f) } else turnAround(c, dir)
                return
            }
            val o = ahead
            if (o != null && aheadDist < 1.1f) {
                val down = o.state == CState.LYING || o.state == CState.FALLING
                if (down) {
                    c.surprise = 0.7f
                    if (rng.chance(0.6f + 0.3f * c.p.agility * 0.5f)) c.intentJump = true
                    else if (c.p.caution > 0.4f) { c.intentDir = 0f; c.modeTimer = 0.8f }
                    return
                }
                val oFacingMe = o.facing != dir
                if (c.socialCooldown <= 0f && o.socialCooldown <= 0f && o.greetTimer <= 0f && oFacingMe &&
                    rng.chance(0.15f + 0.75f * c.p.sociability)) {
                    greet(c, o, dir); return
                }
                if (crowd >= 2 || rng.chance(0.4f)) { if (c.turnCooldown <= 0f) turnAround(c, dir); return }
            }
        }

        // --- Choix d'une nouvelle activité ---
        if (c.modeTimer <= 0f) {
            val r = rng.nextFloat()
            val idleP = 0.16f + 0.12f * (1f - minOf(c.p.speed, 1.2f))
            if (r < idleP) {
                c.intentDir = 0f; c.intentRun = false; c.modeTimer = rng.range(0.8f, 2.4f)
                if (rng.chance(0.4f)) c.turnTo(-c.facing)
            } else if (r < idleP + 0.10f) {
                turnAround(c, dir)
            } else {
                val d = if (c.intentDir == 0f) (if (rng.chance(0.6f)) c.facing else -c.facing) else c.intentDir
                c.intentDir = d; c.turnTo(d)
                c.intentRun = rng.chance(c.p.impulsivity * 0.3f)
                c.modeTimer = if (c.intentRun) rng.range(0.9f, 1.8f) else rng.range(1.5f, 5f)
            }
            if (rng.chance(c.p.impulsivity * 0.08f)) c.intentJump = true
        }
    }

    private fun turnAround(c: Character, dir: Float) {
        c.intentDir = -dir; c.turnTo(-dir); c.turnCooldown = 0.8f
        c.modeTimer = w.rng.range(1.5f, 4f); c.intentRun = false
    }

    private fun greet(c: Character, o: Character, dir: Float) {
        c.greetTimer = 1.4f; c.intentDir = 0f; c.socialCooldown = 6f; c.turnTo(dir)
        o.greetTimer = 1.3f; o.intentDir = 0f; o.socialCooldown = 6f; o.turnTo(-dir)
        c.modeTimer = 2f; o.modeTimer = 2f
        w.events.add(Ev.GREET, c.x, c.y, 0.5f)
    }
}
