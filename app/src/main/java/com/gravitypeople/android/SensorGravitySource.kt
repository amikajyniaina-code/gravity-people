package com.gravitypeople.android

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager

/**
 * Lit l'accéléromètre réel (TYPE_ACCELEROMETER, gravité incluse) et expose les valeurs
 * remappées dans le repère portrait (x droite, y haut, z hors écran), quelle que soit la rotation d'affichage.
 */
class SensorGravitySource(private val ctx: Context) : SensorEventListener {
    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor: Sensor? = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    val available: Boolean get() = sensor != null
    @Volatile var ax = 0f; private set
    @Volatile var ay = 9.81f; private set
    @Volatile var az = 0f; private set
    @Volatile var hasData = false; private set

    fun start() { if (sensor != null) sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME) }
    fun stop() { sm.unregisterListener(this); hasData = false }

    @Suppress("DEPRECATION")
    override fun onSensorChanged(e: SensorEvent) {
        val x = e.values[0]; val y = e.values[1]; val z = e.values[2]
        val rot = (ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
        when (rot) {
            Surface.ROTATION_90 -> { ax = -y; ay = x }
            Surface.ROTATION_180 -> { ax = -x; ay = -y }
            Surface.ROTATION_270 -> { ax = y; ay = -x }
            else -> { ax = x; ay = y }
        }
        az = z
        hasData = true
    }

    override fun onAccuracyChanged(s: Sensor?, accuracy: Int) {}
}
