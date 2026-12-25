package com.example.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt

data class HorizonTelemetry(
    val rollDegrees: Float = 0f,
    val isLevel: Boolean = true,
    val stabilityPercent: Int = 100,
    val isSensorAvailable: Boolean = false,
)

/**
 * Throttled accelerometer observer using DisplayManager rotation API.
 * Only emits UI state updates when roll or stability meaningfully changes,
 * preventing unnecessary Compose recompositions at 60Hz.
 */
@Composable
fun rememberHorizonTelemetry(enabled: Boolean = true): State<HorizonTelemetry> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(HorizonTelemetry()) }

    DisposableEffect(context, enabled) {
        if (!enabled) {
            onDispose {}
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val displayManager = context.getSystemService(DisplayManager::class.java)
            val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sensorManager == null || accel == null) {
                onDispose {}
            } else {
                var filteredRoll = 0f
                var prevMag = SensorManager.GRAVITY_EARTH
                var shakeAccum = 0f
                var lastEmitTime = 0L
                var lastEmittedRoll = 999f
                var lastEmittedStability = -1

                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val now = android.os.SystemClock.elapsedRealtime()
                        val rawX = event.values[0]
                        val rawY = event.values[1]
                        val rawZ = event.values[2]

                        val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation
                            ?: Surface.ROTATION_0

                        val (x, y) = when (rotation) {
                            Surface.ROTATION_90 -> Pair(-rawY, rawX)
                            Surface.ROTATION_180 -> Pair(-rawX, -rawY)
                            Surface.ROTATION_270 -> Pair(rawY, -rawX)
                            else -> Pair(rawX, rawY)
                        }

                        val rawRoll = Math.toDegrees(atan2(x.toDouble(), y.toDouble())).toFloat()
                        filteredRoll = filteredRoll * 0.78f + rawRoll * 0.22f

                        val mag = sqrt(rawX * rawX + rawY * rawY + rawZ * rawZ)
                        val delta = abs(mag - prevMag)
                        prevMag = mag
                        shakeAccum = shakeAccum * 0.85f + delta * 0.15f
                        val stability = (100f - shakeAccum * 58f).toInt().coerceIn(0, 100)

                        val rounded = if (abs(filteredRoll) < 0.5f) 0f else filteredRoll
                        // Throttle UI emission to <= ~15fps and only when values actually changed
                        if (now - lastEmitTime >= 65L &&
                            (abs(rounded - lastEmittedRoll) >= 0.4f || abs(stability - lastEmittedStability) >= 3)
                        ) {
                            lastEmitTime = now
                            lastEmittedRoll = rounded
                            lastEmittedStability = stability
                            state.value = HorizonTelemetry(
                                rollDegrees = rounded,
                                isLevel = abs(rounded) <= 1.2f,
                                stabilityPercent = stability,
                                isSensorAvailable = true,
                            )
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_NORMAL)
                onDispose {
                    sensorManager.unregisterListener(listener)
                }
            }
        }
    }

    return state
}
