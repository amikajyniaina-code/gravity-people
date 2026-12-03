package com.gravitypeople.android

import android.content.Context
import android.graphics.Canvas
import android.view.MotionEvent
import com.gravitypeople.core.Character
import com.gravitypeople.core.Ev
import com.gravitypeople.core.LevelFactory
import com.gravitypeople.core.LowPass3
import com.gravitypeople.core.Personalities
import com.gravitypeople.core.PhysicsWorld
import com.gravitypeople.core.Rng
import com.gravitypeople.core.Synth
import com.gravitypeople.core.TiltMapper
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Orchestre le jeu : capteur -> gravité -> physique à pas fixe -> événements (son/particules) -> rendu.
 * [update] et [render] sont appelés depuis le thread de jeu ; les entrées tactiles passent par une file de commandes.
 */
class GameEngine(private val ctx: Context) {
    companion object {
        const val STEP = 1f / 120f
        const val WORLD_W = 10f
        const val MAX_CHARS = 40
        val SENS_LEVELS = floatArrayOf(0.7f, 1.0f, 1.4f)
    }

    private val settings = Settings(ctx)
    private val tilt = TiltMapper()
    private val sensors = SensorGravitySource(ctx)
    private val sound = SoundManager(ctx)
    private val lowpass = LowPass3(0.05f)
    private val charR = CharacterRenderer()
    private val worldR = WorldRenderer()
    private val hud = Hud()
    private val particles = Particles()
    private val commands = ConcurrentLinkedQueue<Runnable>()
    private val rng = Rng(System.nanoTime())

    private var world: PhysicsWorld? = null
    private var w = 0; private var h = 0; private var density = 1f
    private var scale = 1f
    private var acc = 0f
    private var clock = 0f
    private var fps = 0; private var fpsFrames = 0; private var fpsTime = 0f
    private var hint: String? = null; private var hintTime = 0f

    private var touchActive = false; private var touchGx = 0f; private var touchGy = 1f
    private var running = false

    init {
        tilt.sensitivity = settings.sensitivity
        if (settings.calibrated) { tilt.neutralPitch = settings.neutralPitch; tilt.neutralRoll = settings.neutralRoll }
        sound.enabled = settings.soundOn
    }

    // ------------------------------------------------------------- cycle de vie

    fun onResume() {
        sensors.start(); sound.init(); running = true
        showHint(if (!sensors.available) "Pas d'accéléromètre : faites glisser le doigt pour incliner"
                 else if (!settings.calibrated) "Inclinez le téléphone ! (⌖ pour calibrer la position neutre)" else "Inclinez le téléphone !", 6f)
    }

    fun onPause() { running = false; sensors.stop(); sound.release() }

    fun onSizeChanged(width: Int, height: Int, d: Float) {
        commands.add(Runnable {
            w = width; h = height; density = d
            hud.layout(w, d)
            scale = w / WORLD_W
            val worldH = (h - hud.barHeight) / scale
            val lvl = LevelFactory.sandbox(WORLD_W, worldH)
            worldR.setLevel(lvl)
            world = PhysicsWorld(lvl, System.nanoTime()).also { spawnInitial(it) }
        })
    }

    private fun spawnInitial(pw: PhysicsWorld) {
        val lvl = pw.level
        for (i in 0 until 5) pw.addCharacter(Personalities.preset(i), lvl.spawnX[i], lvl.spawnY, if (i % 2 == 0) 1f else -1f)
    }

    private fun showHint(s: String, sec: Float) { hint = s; hintTime = sec }

    // ------------------------------------------------------------- entrées

    fun onTouch(e: MotionEvent) {
        val x = e.x; val y = e.y; val action = e.actionMasked
        commands.add(Runnable { handleTouch(action, x, y) })
    }

    private fun handleTouch(action: Int, x: Float, y: Float) {
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                val b = hud.hit(x, y)
                if (b >= 0) { hud.pressed = b; onButton(b); return }
                if (y > hud.barHeight) { if (!sensors.available) setTouchGravity(x, y) else poke(x, y) }
            }
            MotionEvent.ACTION_MOVE -> if (touchActive) setTouchGravity(x, y)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { hud.pressed = -1; touchActive = false }
        }
    }

    private fun setTouchGravity(x: Float, y: Float) {
        val cx = w / 2f; val cy = hud.barHeight + (h - hud.barHeight) / 2f
        val dx = x - cx; val dy = y - cy
        val d = Math.sqrt((dx * dx + dy * dy).toDouble()).toFloat()
        if (d > 24f * density) { touchGx = dx / d; touchGy = dy / d; touchActive = true }
    }

    private fun poke(px: Float, py: Float) {
        val pw = world ?: return
        val wx = px / scale; val wy = (py - hud.barHeight) / scale
        var best: Character? = null; var bd = 1.2f
        for (c in pw.chars) { val d = Math.hypot((c.x - wx).toDouble(), (c.y - wy).toDouble()).toFloat(); if (d < bd) { bd = d; best = c } }
        best?.let { pw.poke(it, rng.range(-1.5f, 1.5f), -3.5f); sound.play(Synth.HOP, 0.5f, clock) }
    }

    private fun onButton(id: Int) {
        val pw = world ?: return
        when (id) {
            Hud.RESTART -> { pw.clearCharacters(); spawnInitial(pw); pw.gravity.snap(0f, 1f, 1f) }
            Hud.ADD -> if (pw.chars.size < MAX_CHARS) {
                val c = pw.addCharacter(Personalities.random(rng, pw.chars.size), rng.range(1f, pw.level.width - 1f), 1.2f, rng.sign())
                c.vy = 1f
            }
            Hud.CALIBRATE -> {
                tilt.calibrate(lowpass.x, lowpass.y, lowpass.z)
                settings.saveCalibration(tilt.neutralPitch, tilt.neutralRoll)
                showHint("Position neutre calibrée", 2.5f)
            }
            Hud.SOUND -> { sound.enabled = !sound.enabled; settings.soundOn = sound.enabled }
            Hud.SENS -> {
                var idx = 0; for (i in SENS_LEVELS.indices) if (Math.abs(SENS_LEVELS[i] - tilt.sensitivity) < 0.05f) idx = i
                tilt.sensitivity = SENS_LEVELS[(idx + 1) % SENS_LEVELS.size]; settings.sensitivity = tilt.sensitivity
                showHint("Sensibilité ${(tilt.sensitivity * 100).toInt()} %", 2f)
            }
        }
    }

    // ------------------------------------------------------------- boucle

    fun update(dtIn: Float) {
        while (true) { val r = commands.poll() ?: break; r.run() }
        val pw = world ?: return
        val dt = dtIn.coerceIn(0.001f, 0.05f)
        clock += dt; hintTime -= dt
        fpsFrames++; fpsTime += dt; if (fpsTime >= 0.5f) { fps = (fpsFrames / fpsTime).toInt(); fpsFrames = 0; fpsTime = 0f }

        if (touchActive) pw.gravity.setTarget(touchGx, touchGy, 1f)
        else if (sensors.available && sensors.hasData) {
            lowpass.update(sensors.ax, sensors.ay, sensors.az, dt)
            tilt.map(lowpass.x, lowpass.y, lowpass.z)
            pw.gravity.setTarget(tilt.outX, tilt.outY, tilt.outStrength)
        } else pw.gravity.setTarget(0f, 1f, 1f)

        acc += dt
        var n = 0
        while (acc >= STEP && n < 6) { pw.step(STEP); acc -= STEP; n++ }
        if (n == 6) acc = 0f
        consumeEvents(pw)
        particles.update(dt)
    }

    private fun consumeEvents(pw: PhysicsWorld) {
        val ev = pw.events
        for (i in 0 until ev.count) {
            val x = ev.x[i]; val y = ev.y[i]; val p = ev.power[i]
            when (ev.type[i]) {
                Ev.STEP -> sound.play(Synth.STEP, p * 0.5f, clock, 0.05f)
                Ev.THUD -> { sound.play(Synth.THUD, p, clock, 0.08f); dust(x, y, 5, p) }
                Ev.BUMP -> { sound.play(Synth.BUMP, p, clock, 0.08f); dust(x, y, 3, p) }
                Ev.HOP -> { sound.play(Synth.HOP, 0.4f, clock, 0.1f); dust(x, y + 0.4f, 2, 0.4f) }
                Ev.GETUP -> { sound.play(Synth.GETUP, 0.4f, clock, 0.1f); dust(x, y + 0.3f, 3, 0.3f) }
                Ev.GREET -> sound.play(Synth.GREET, 0.4f, clock, 0.3f)
            }
        }
        ev.clear()
    }

    private fun dust(x: Float, y: Float, n: Int, p: Float) {
        for (k in 0 until n) particles.emit(x + rng.range(-0.2f, 0.2f), y + 0.3f, rng.range(-1f, 1f) * (0.8f + p), rng.range(-1.2f, 0f) * (0.6f + p), 0.5f, rng.range(0.04f, 0.09f), 0xFFC9BFA8.toInt())
    }

    fun render(canvas: Canvas) {
        val pw = world
        if (pw == null) { canvas.drawColor(0xFFFBF7EE.toInt()); return }
        canvas.save()
        canvas.translate(0f, hud.barHeight); canvas.scale(scale, scale)
        worldR.draw(canvas)
        for (c in pw.chars) charR.draw(canvas, c, clock)
        particles.draw(canvas)
        canvas.restore()
        val alpha = if (hintTime > 0f) minOf(1f, hintTime) else 0f
        hud.draw(canvas, w, h, pw.chars.size, tilt.sensitivity, sound.enabled, pw.gravity.dirX * pw.gravity.strength, pw.gravity.dirY * pw.gravity.strength, fps, hint, alpha)
    }
}
