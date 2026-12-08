package com.lastverav.player

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.lastverav.life.PhoneEvent
import kotlin.math.sqrt

/**
 * Watches the accelerometer while he is on screen (and only then) and reports when the phone is
 * turned upside down, turned back, or shaken. Uses the accelerometer at UI rate; stopped otherwise.
 */
class PhoneMotion(context: Context, private val onEvent: (PhoneEvent) -> Unit) : SensorEventListener {
    private val sm = context.getSystemService(SensorManager::class.java)
    private val accel: Sensor? = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var upsideDown = false
    private var candidateSince = 0L
    private val shakes = ArrayDeque<Long>()
    private var lastShakeEvent = 0L
    private var running = false

    fun start() {
        if (running || accel == null) return
        running = true
        candidateSince = 0L
        sm?.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        if (!running) return
        running = false
        sm?.unregisterListener(this)
    }

    override fun onSensorChanged(e: SensorEvent) {
        val now = SystemClock.uptimeMillis()
        val (ax, ay, az) = Triple(e.values[0], e.values[1], e.values[2])

        // Shake: several strong jolts within a second and a bit.
        val jolt = sqrt(ax * ax + ay * ay + az * az) - SensorManager.GRAVITY_EARTH
        if (jolt > 11f) {
            if (shakes.isEmpty() || now - shakes.last() > 120) shakes.addLast(now)
            while (shakes.isNotEmpty() && now - shakes.first() > 1_300) shakes.removeFirst()
            if (shakes.size >= 3 && now - lastShakeEvent > 6_000) {
                lastShakeEvent = now
                shakes.clear()
                onEvent(PhoneEvent.SHAKEN)
                return
            }
        }

        // Upside down: gravity pulls toward the top of the screen (y strongly negative), held for half a second.
        val wantFlip = !upsideDown && ay < -6.5f && kotlin.math.abs(az) < 7f
        val wantBack = upsideDown && ay > 5f
        if (wantFlip || wantBack) {
            if (candidateSince == 0L) candidateSince = now
            if (now - candidateSince > 500) {
                candidateSince = 0L
                upsideDown = wantFlip
                onEvent(if (wantFlip) PhoneEvent.FLIPPED else PhoneEvent.UNFLIPPED)
            }
        } else {
            candidateSince = 0L
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
