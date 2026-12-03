package com.gravitypeople.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val G9 = 9.81f
private const val DT = 1f / 120f

private fun newWorld(n: Int = 5, seed: Long = 7): PhysicsWorld {
    val lvl = LevelFactory.sandbox(10f, 18f)
    val w = PhysicsWorld(lvl, seed)
    for (i in 0 until n) w.addCharacter(Personalities.preset(i), lvl.spawnX[i % lvl.spawnX.size], lvl.spawnY, if (i % 2 == 0) 1f else -1f)
    return w
}

private fun run(w: PhysicsWorld, sec: Float) { for (i in 0 until (sec / DT).toInt()) w.step(DT) }
private fun count(w: PhysicsWorld, s: CState) = w.chars.count { it.state == s }
private fun finite(w: PhysicsWorld) = w.chars.all { !it.x.isNaN() && !it.y.isNaN() && !it.phi.isNaN() && !it.vx.isNaN() }
private fun inside(w: PhysicsWorld) = w.chars.all { it.x > 0f && it.x < w.level.width && it.y > 0f && it.y < w.level.height }

class MathTest {
    @Test fun wrapAngle() {
        assertEquals(0.5f, MathUtil.wrapAngle(0.5f + TWO_PI_F), 1e-4f)
        assertEquals(-0.5f, MathUtil.wrapAngle(-0.5f - 4 * TWO_PI_F), 1e-3f)
    }
    @Test fun rngIsDeterministicAndInRange() {
        val a = Rng(42); val b = Rng(42)
        for (i in 0 until 100) { val v = a.nextFloat(); assertEquals(v, b.nextFloat(), 0f); assertTrue(v >= 0f && v < 1f) }
    }
}

class TiltMapperTest {
    private fun accel(roll: Float, pitch: Float): FloatArray =
        floatArrayOf(-sin(roll) * G9, cos(roll) * cos(pitch) * G9, cos(roll) * sin(pitch) * G9)

    @Test fun neutralGivesGravityDown() {
        val m = TiltMapper(); val a = accel(0f, m.neutralPitch)
        m.map(a[0], a[1], a[2])
        assertEquals(0f, m.outX, 1e-3f); assertEquals(1f, m.outY, 1e-3f); assertEquals(1f, m.outStrength, 1e-3f)
    }
    @Test fun rollRightGivesGravityRightAndLeftGivesLeft() {
        val m = TiltMapper()
        var a = accel(0.5f, m.neutralPitch); m.map(a[0], a[1], a[2]); assertTrue(m.outX > 0.5f)
        a = accel(-0.5f, m.neutralPitch); m.map(a[0], a[1], a[2]); assertTrue(m.outX < -0.5f)
    }
    @Test fun deadZoneIgnoresTinyTilt() {
        val m = TiltMapper(); val a = accel(0.02f, m.neutralPitch + 0.02f)
        m.map(a[0], a[1], a[2]); assertEquals(0f, m.outX, 1e-4f)
    }
    @Test fun calibrationMakesCurrentPoseNeutral() {
        val m = TiltMapper(); val a = accel(0.2f, 1.0f)
        m.calibrate(a[0], a[1], a[2]); m.map(a[0], a[1], a[2])
        assertEquals(0f, m.outX, 1e-3f); assertEquals(1f, m.outY, 1e-3f)
    }
    @Test fun strongPitchFlipsGravityUp() {
        val m = TiltMapper(); val a = accel(0f, m.neutralPitch + 1.4f)
        m.map(a[0], a[1], a[2]); assertTrue(m.outY < 0f)
    }
    @Test fun sensitivityScalesResponse() {
        val lo = TiltMapper().apply { sensitivity = 0.5f }; val hi = TiltMapper().apply { sensitivity = 1.5f }
        val a = accel(0.3f, lo.neutralPitch)
        lo.map(a[0], a[1], a[2]); hi.map(a[0], a[1], a[2]); assertTrue(hi.outX > lo.outX)
    }
    @Test fun lowPassConvergesAndSmooths() {
        val f = LowPass3(0.05f); f.update(0f, 0f, 0f, DT)
        f.update(10f, 0f, 0f, DT); assertTrue(f.x < 2f)
        for (i in 0 until 240) f.update(10f, 0f, 0f, DT); assertEquals(10f, f.x, 0.05f)
    }
}

class GravityFieldTest {
    @Test fun transitionIsProgressiveAndRateLimited() {
        val g = GravityField(); g.setTarget(-1f, 0f, 1f)
        g.update(DT)
        assertTrue("direction must not jump", g.dirX > -0.2f)
        var prevAng = Math.atan2(g.dirY.toDouble(), g.dirX.toDouble())
        for (i in 0 until 400) {
            g.update(DT)
            val ang = Math.atan2(g.dirY.toDouble(), g.dirX.toDouble())
            var d = abs(ang - prevAng); if (d > Math.PI) d = 2 * Math.PI - d
            assertTrue(d <= GravityField.MAX_RATE * DT + 1e-4); prevAng = ang
        }
        assertEquals(-1f, g.dirX, 0.02f)
    }
}

class PhysicsTest {
    @Test fun charactersStandAndWalkOnNeutralGravity() {
        val w = newWorld(); run(w, 15f)
        assertTrue(finite(w)); assertTrue(inside(w))
        assertTrue("most characters upright", count(w, CState.LYING) + count(w, CState.GETUP) <= 2)
    }
    @Test fun noSpontaneousFallingThroughFloor() {
        val w = newWorld(); run(w, 20f)
        val floorTop = w.level.height - LevelFactory.WALL
        for (c in w.chars) assertTrue(c.y < floorTop)
    }
    @Test fun suddenTiltDestabilizesThenCharactersRecover() {
        val w = newWorld(); run(w, 3f)
        var sawTrouble = false
        w.gravity.setTarget(-1f, 0.2f, 1f)
        for (i in 0 until (1.5f / DT).toInt()) { w.step(DT); if (w.chars.any { it.state == CState.STUMBLE || it.state == CState.FALLING || it.state == CState.LYING }) sawTrouble = true }
        assertTrue("a sudden tilt must destabilize someone", sawTrouble)
        w.gravity.setTarget(0f, 1f, 1f); run(w, 25f)
        assertTrue(finite(w)); assertTrue(inside(w))
        assertTrue("characters get back up", count(w, CState.LYING) + count(w, CState.FALLING) <= 1)
    }
    @Test fun fallenCharactersGetUpThroughAllPhases() {
        val w = newWorld(5, 11); val seen = HashSet<CState>()
        run(w, 2f); w.gravity.setTarget(-1f, 0.1f, 1f)
        for (k in 0 until 120 * 40) {
            if (k == 120 * 2) w.gravity.setTarget(0f, 1f, 1f)
            w.step(DT); for (c in w.chars) seen.add(c.state)
        }
        assertTrue(seen.toString(), seen.contains(CState.FALLING) && seen.contains(CState.LYING) && seen.contains(CState.GETUP))
    }
    @Test fun randomGravitySwingsKeepEveryoneInsideTheLevel() {
        val lvl = LevelFactory.sandbox(10f, 18f); val w = PhysicsWorld(lvl, 3); val r = Rng(9)
        for (i in 0 until 20) w.addCharacter(Personalities.random(r, i), r.range(1f, 9f), 1.5f)
        for (k in 0 until 120 * 40) {
            if (k % 240 == 0) { val a = r.range(0f, TWO_PI_F); w.gravity.setTarget(cos(a), sin(a), r.range(0.2f, 1f)) }
            w.step(DT)
            assertTrue("NaN at step $k", finite(w))
        }
        assertTrue(inside(w))
    }
    @Test fun gravityPullsTowardTilt() {
        val w = newWorld(1); w.chars[0].intentDir = 0f
        w.gravity.snap(1f, 0f, 1f); run(w, 4f)
        assertTrue("should end up against the right wall", w.chars[0].x > w.level.width - 1.2f)
    }
    @Test fun charactersCollideAndDoNotOverlapDeeply() {
        val lvl = LevelFactory.sandbox(10f, 18f); val w = PhysicsWorld(lvl, 5)
        val a = w.addCharacter(Personalities.preset(0), 5f, lvl.spawnY, 1f); val b = w.addCharacter(Personalities.preset(1), 5.2f, lvl.spawnY, -1f)
        a.intentDir = 0f; b.intentDir = 0f; a.modeTimer = 99f; b.modeTimer = 99f
        run(w, 3f)
        val d = sqrt((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y))
        assertTrue("distance $d", d > 0.25f)
    }
    @Test fun performanceWithFortyCharacters() {
        val lvl = LevelFactory.sandbox(10f, 18f); val w = PhysicsWorld(lvl, 3); val r = Rng(5)
        for (i in 0 until 40) w.addCharacter(Personalities.random(r, i), r.range(1f, 9f), 1.5f)
        run(w, 1f)
        val t0 = System.nanoTime(); for (i in 0 until 600) w.step(DT)
        val us = (System.nanoTime() - t0) / 600 / 1000
        println("40 chars: $us us/step")
        assertTrue("too slow: $us us per step", us < 4000)
    }
}

class RigTest {
    private fun len(ax: Float, ay: Float, bx: Float, by: Float) = sqrt((ax - bx) * (ax - bx) + (ay - by) * (ay - by))

    @Test fun rigIsFiniteAndBonesKeepTheirLengthInEveryState() {
        val w = newWorld(5, 21); val an = CharacterAnimator(); val seen = HashSet<CState>()
        w.gravity.setTarget(-1f, 0.1f, 1f)
        for (k in 0 until 120 * 30) {
            if (k == 120 * 3) w.gravity.setTarget(0f, 1f, 1f)
            w.step(DT)
            if (k % 6 == 0) for (c in w.chars) {
                seen.add(c.state)
                val r = an.build(c, w.time)
                val vals = floatArrayOf(r.shX, r.shY, r.headX, r.headY, r.kneeX[0], r.footY[1], r.elbX[1], r.handY[0], r.headFX, r.headUY)
                for (v in vals) assertFalse("NaN in rig for ${c.state}", v.isNaN())
                for (i in 0..1) {
                    val l1 = len(r.hipX, r.hipY, r.kneeX[i], r.kneeY[i]); val l2 = len(r.kneeX[i], r.kneeY[i], r.footX[i], r.footY[i])
                    assertEquals(Dim.LEG1, l1, 0.01f); assertEquals(Dim.LEG2, l2, 0.01f)
                    val a1 = len(r.shX, r.shY, r.elbX[i], r.elbY[i]); assertEquals(Dim.ARM1, a1, 0.01f)
                }
            }
        }
        assertTrue(seen.toString(), seen.size >= 5)
    }

    @Test fun feetStayAboveTheGroundPlane() {
        val w = newWorld(5, 4); val an = CharacterAnimator(); run(w, 4f)
        for (c in w.chars) if (c.grounded) {
            val r = an.build(c, w.time)
            for (i in 0..1) {
                val sd = (r.footX[i] - c.gqx) * c.gnx + (r.footY[i] - c.gqy) * c.gny
                assertTrue("foot below ground: $sd", sd > -0.06f)
            }
        }
    }
}

class SynthTest {
    @Test fun everySoundIsAudibleAndWithinRange() {
        for (k in 0 until Synth.COUNT) {
            val pcm = Synth.render(k)
            assertTrue(pcm.size > 500)
            assertTrue("sound $k silent", pcm.any { abs(it.toInt()) > 1000 })
            assertTrue(pcm.all { abs(it.toInt()) <= 30000 })
        }
    }
    @Test fun wavHeaderIsValid() {
        val pcm = Synth.render(Synth.THUD); val b = Wav.encode(pcm, Synth.RATE)
        assertEquals("RIFF", String(b, 0, 4)); assertEquals("WAVE", String(b, 8, 4)); assertEquals("data", String(b, 36, 4))
        assertEquals(44 + pcm.size * 2, b.size)
    }
}
