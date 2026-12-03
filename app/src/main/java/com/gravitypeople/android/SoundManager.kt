package com.gravitypeople.android

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.gravitypeople.core.Synth
import com.gravitypeople.core.Wav
import java.io.File

/** Joue les effets synthétisés par [Synth] : WAV générés en cache au premier lancement, puis SoundPool. */
class SoundManager(private val ctx: Context) {
    private var pool: SoundPool? = null
    private val soundIds = IntArray(Synth.COUNT)
    private val ready = BooleanArray(Synth.COUNT)
    private val lastPlay = FloatArray(Synth.COUNT) { -10f }
    var enabled = true

    fun init() {
        if (pool != null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val p = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
        p.setOnLoadCompleteListener { _, sid, status ->
            if (status == 0) for (k in soundIds.indices) if (soundIds[k] == sid) ready[k] = true
        }
        try {
            for (k in 0 until Synth.COUNT) {
                val f = File(ctx.cacheDir, "sfx_$k.wav")
                f.writeBytes(Wav.encode(Synth.render(k), Synth.RATE))
                soundIds[k] = p.load(f.absolutePath, 1)
            }
        } catch (e: Exception) { /* son indisponible : le jeu continue sans */ }
        pool = p
    }

    /** [now] : temps de jeu en secondes, pour limiter la cadence de chaque effet. */
    fun play(kind: Int, volume: Float, now: Float, minInterval: Float = 0.06f) {
        val p = pool ?: return
        if (!enabled || kind !in 0 until Synth.COUNT || !ready[kind]) return
        if (now - lastPlay[kind] < minInterval) return
        lastPlay[kind] = now
        val v = volume.coerceIn(0.05f, 1f) * 0.8f
        val rate = 0.9f + (now * 37f % 1f) * 0.25f
        p.play(soundIds[kind], v, v, 1, 0, rate)
    }

    fun release() { pool?.release(); pool = null; ready.fill(false) }
}
