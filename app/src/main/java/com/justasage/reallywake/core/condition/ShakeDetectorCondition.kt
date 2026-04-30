package com.justasage.reallywake.core.condition

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sqrt

class ShakeDetectorCondition(
    override val id: String,
    private val thresholdMps2: Float,
    private val durationMs: Long,
) : Condition, SensorEventListener {

    override val displayName = "Shake ≥ %.0f m/s² for %.1fs".format(thresholdMps2, durationMs / 1000f)

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private var sensorManager: SensorManager? = null
    private var firstSpikeAtMs = 0L

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        sensorManager = ctx.sensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor == null) {
            _state.value = ConditionState.Failed("No accelerometer on device")
            return
        }
        sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        _state.value = ConditionState.Pending
    }

    override fun onSensorChanged(e: SensorEvent) {
        val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
        var magnitude = sqrt(x * x + y * y + z * z)
        if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            magnitude -= SensorManager.GRAVITY_EARTH
        }
        val now = System.currentTimeMillis()
        if (magnitude > thresholdMps2) {
            if (firstSpikeAtMs == 0L) {
                firstSpikeAtMs = now
            } else if (now - firstSpikeAtMs >= durationMs) {
                _state.value = ConditionState.Satisfied
                stop()
            }
        } else {
            firstSpikeAtMs = 0L
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit

    override fun stop() {
        sensorManager?.unregisterListener(this)
        sensorManager = null
        firstSpikeAtMs = 0L
    }
}
