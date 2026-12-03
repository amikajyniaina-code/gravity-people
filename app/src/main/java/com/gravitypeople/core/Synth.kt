package com.gravitypeople.core

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Effets sonores synthétisés par code (aucune banque audio). Mono, 16 bits, 22 050 Hz. */
object Synth {
    const val RATE = 22050
    const val STEP = 0; const val THUD = 1; const val BUMP = 2; const val HOP = 3; const val GETUP = 4; const val GREET = 5
    const val COUNT = 6

    private fun frames(ms: Int) = RATE * ms / 1000

    fun render(kind: Int): ShortArray {
        val rng = Rng(1000L + kind)
        return when (kind) {
            STEP -> gen(40) { t, _ -> sin(2 * PI * 190 * t) * exp(-t * 70) * 0.5 + (rng.nextFloat() - 0.5) * exp(-t * 140) * 0.25 }
            THUD -> gen(220) { t, _ -> sin(2 * PI * (95 - 40 * t * 4) * t) * exp(-t * 18) * 0.8 + (rng.nextFloat() - 0.5) * exp(-t * 60) * 0.3 }
            BUMP -> gen(140) { t, _ -> sin(2 * PI * (260 + 500 * t) * t) * exp(-t * 22) * 0.6 }
            HOP -> gen(130) { t, _ -> sin(2 * PI * (320 + 1600 * t) * t) * exp(-t * 20) * 0.45 }
            GETUP -> gen(110) { t, _ -> sin(2 * PI * (520 - 600 * t) * t) * exp(-t * 28) * 0.4 }
            else -> gen(240) { t, _ ->
                val f = if (t < 0.11) 660.0 else 880.0
                sin(2 * PI * f * t) * exp(-(t % 0.12) * 18) * 0.35
            }
        }
    }

    private inline fun gen(ms: Int, f: (Double, Int) -> Double): ShortArray {
        val n = frames(ms)
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            val fade = minOf(1.0, (n - i) / 60.0) // évite le clic de fin
            val v = f(t, i) * fade
            out[i] = (v.coerceIn(-1.0, 1.0) * 30000).toInt().toShort()
        }
        return out
    }
}

/** Encodeur WAV PCM 16 bits mono. */
object Wav {
    fun encode(pcm: ShortArray, rate: Int): ByteArray {
        val dataLen = pcm.size * 2
        val b = ByteArray(44 + dataLen)
        fun i32(o: Int, v: Int) { for (k in 0..3) b[o + k] = ((v ushr (8 * k)) and 0xFF).toByte() }
        fun i16(o: Int, v: Int) { b[o] = (v and 0xFF).toByte(); b[o + 1] = ((v ushr 8) and 0xFF).toByte() }
        "RIFF".forEachIndexed { k, ch -> b[k] = ch.toByte() }
        i32(4, 36 + dataLen)
        "WAVEfmt ".forEachIndexed { k, ch -> b[8 + k] = ch.toByte() }
        i32(16, 16); i16(20, 1); i16(22, 1); i32(24, rate); i32(28, rate * 2); i16(32, 2); i16(34, 16)
        "data".forEachIndexed { k, ch -> b[36 + k] = ch.toByte() }
        i32(40, dataLen)
        for (k in pcm.indices) i16(44 + 2 * k, pcm[k].toInt())
        return b
    }
}
