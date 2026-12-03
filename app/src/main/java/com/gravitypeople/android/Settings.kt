package com.gravitypeople.android

import android.content.Context
import android.content.SharedPreferences

/** Préférences persistantes (sensibilité, son, calibration). */
class Settings(ctx: Context) {
    private val sp: SharedPreferences = ctx.getSharedPreferences("gravity_people", Context.MODE_PRIVATE)
    var sensitivity: Float
        get() = sp.getFloat("sensitivity", 1f)
        set(v) { sp.edit().putFloat("sensitivity", v).apply() }
    var soundOn: Boolean
        get() = sp.getBoolean("sound", true)
        set(v) { sp.edit().putBoolean("sound", v).apply() }
    var calibrated: Boolean
        get() = sp.getBoolean("calibrated", false)
        private set(v) { sp.edit().putBoolean("calibrated", v).apply() }
    var neutralPitch: Float
        get() = sp.getFloat("neutralPitch", 0.45f)
        private set(v) { sp.edit().putFloat("neutralPitch", v).apply() }
    var neutralRoll: Float
        get() = sp.getFloat("neutralRoll", 0f)
        private set(v) { sp.edit().putFloat("neutralRoll", v).apply() }

    fun saveCalibration(pitch: Float, roll: Float) { neutralPitch = pitch; neutralRoll = roll; calibrated = true }
}
