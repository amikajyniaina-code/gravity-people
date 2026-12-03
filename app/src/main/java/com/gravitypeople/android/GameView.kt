package com.gravitypeople.android

import android.content.Context
import android.graphics.Canvas
import android.os.Build
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView

/** Surface de rendu + thread de jeu (pas fixe pour la physique, rendu plafonné à 60 images/s). */
class GameView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
    private val engine = GameEngine(context)
    private var loop: Loop? = null
    private var surfaceReady = false
    private var resumed = false

    init { holder.addCallback(this); isFocusable = true }

    fun onResume() { resumed = true; engine.onResume(); sync() }
    fun onPause() { resumed = false; sync(); engine.onPause() }

    override fun surfaceCreated(h: SurfaceHolder) { surfaceReady = true; sync() }
    override fun surfaceChanged(h: SurfaceHolder, format: Int, width: Int, height: Int) {
        engine.onSizeChanged(width, height, resources.displayMetrics.density)
    }
    override fun surfaceDestroyed(h: SurfaceHolder) { surfaceReady = false; sync() }

    override fun onTouchEvent(event: MotionEvent): Boolean { engine.onTouch(event); return true }

    @Synchronized private fun sync() {
        val shouldRun = surfaceReady && resumed
        if (shouldRun && loop == null) { loop = Loop().also { it.start() } }
        else if (!shouldRun && loop != null) {
            loop?.running = false
            try { loop?.join(1000) } catch (e: InterruptedException) { Thread.currentThread().interrupt() }
            loop = null
        }
    }

    private inner class Loop : Thread("gravity-people-loop") {
        @Volatile var running = true
        override fun run() {
            var last = System.nanoTime()
            while (running) {
                val start = System.nanoTime()
                val dt = (start - last) / 1e9f; last = start
                engine.update(dt)
                var canvas: Canvas? = null
                try {
                    canvas = if (Build.VERSION.SDK_INT >= 26) holder.surface.lockHardwareCanvas() else holder.lockCanvas()
                    if (canvas != null) engine.render(canvas)
                } catch (e: Exception) {
                    // surface en cours de destruction : on réessaie au tour suivant
                } finally {
                    if (canvas != null) try { holder.unlockCanvasAndPost(canvas) } catch (e: Exception) {}
                }
                val spent = (System.nanoTime() - start) / 1_000_000
                val wait = 16 - spent
                if (wait > 0) try { sleep(wait) } catch (e: InterruptedException) { return }
            }
        }
    }
}
