package com.justasage.reallywake.core.condition

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * "Did the user actually wake up?" leaf — only valid in the dismiss tree.
 *
 * Lifecycle:
 *  1. [start] sets state to Pending; the SuspendedRuleScreen card is responsible
 *     for calling [begin] when the user taps 开始 (begin), and for nudging the
 *     activity to the background.
 *  2. [begin] kicks off a 4-channel sensor monitor for [durationMinutes]:
 *     step counter, location movement, cumulative screen-on time, accel/gyro
 *     jerks. Each channel updates its slot in [signals].
 *  3. After the window elapses, [evaluate] tallies signals that met their
 *     thresholds; if at least [passingSignals] passed → Satisfied; else →
 *     Failed (alarm resumes ringing).
 *
 * Robustness: any signal whose required permission is missing simply
 * contributes 0 — the leaf does not crash on permission denial. Users can
 * still satisfy the leaf via other signals.
 */
class SmartDeviceActiveCondition(
    override val id: String,
    val durationMinutes: Int,
    val requireSteps: Int,
    val requireMovementMeters: Float,
    val requireScreenSeconds: Int,
    val requireMotionEvents: Int,
    val passingSignals: Int,
) : Condition, SensorEventListener {

    override val displayName = "Smart wake check (${durationMinutes}m)"

    data class Signals(
        val steps: Int = 0,
        val movementMeters: Float = 0f,
        val screenOnSeconds: Int = 0,
        val motionEvents: Int = 0,
    )

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private val _started = MutableStateFlow(false)
    val started: StateFlow<Boolean> = _started.asStateFlow()

    private val _remainingSeconds = MutableStateFlow(durationMinutes * 60)
    val remainingSeconds: StateFlow<Int> = _remainingSeconds.asStateFlow()

    private val _signals = MutableStateFlow(Signals())
    val signals: StateFlow<Signals> = _signals.asStateFlow()

    private var ctxRef: ConditionContext? = null
    private var scopeRef: CoroutineScope? = null
    private var monitorJob: Job? = null
    private var screenReceiver: BroadcastReceiver? = null
    private var screenOnSinceMs: Long = 0L

    private var locationListener: LocationListener? = null
    private var lastLocation: Location? = null

    private var stepBaseline: Float = -1f
    private var lastJerkAtMs: Long = 0L

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        ctxRef = ctx
        scopeRef = scope
        _state.value = ConditionState.Pending
        // Monitoring kicks off when the user taps 开始 in the suspended UI.
    }

    /** Called by the SuspendedRuleScreen when the user taps the start button. */
    fun begin() {
        if (_started.value) return
        val ctx = ctxRef ?: return
        val scope = scopeRef ?: return
        _started.value = true

        registerSensors(ctx)
        registerLocation(ctx)
        registerScreen(ctx)

        monitorJob = scope.launch {
            val totalSec = durationMinutes * 60
            for (s in totalSec downTo 1) {
                _remainingSeconds.value = s
                delay(1000)
            }
            _remainingSeconds.value = 0
            evaluate()
        }
    }

    private fun evaluate() {
        val s = _signals.value
        // Final tally of screen-on (in case ACTION_SCREEN_ON is still pending).
        if (screenOnSinceMs > 0) {
            val extra = ((System.currentTimeMillis() - screenOnSinceMs) / 1000L).toInt()
            _signals.value = s.copy(screenOnSeconds = s.screenOnSeconds + extra)
        }
        val tally = _signals.value
        val pass = listOf(
            tally.steps >= requireSteps,
            tally.movementMeters >= requireMovementMeters,
            tally.screenOnSeconds >= requireScreenSeconds,
            tally.motionEvents >= requireMotionEvents,
        ).count { it }
        _state.value = if (pass >= passingSignals) {
            ConditionState.Satisfied
        } else {
            ConditionState.Failed("Smart check: only $pass/4 signals met threshold")
        }
        cleanup()
    }

    private fun registerSensors(ctx: ConditionContext) {
        val sm = ctx.sensorManager
        sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)?.let {
            sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                ?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL) }
    }

    private fun registerLocation(ctx: ConditionContext) {
        val app = ctx.app
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val lm = ctx.locationManager
        val listener = LocationListener { loc ->
            val prev = lastLocation
            if (prev != null) {
                val out = FloatArray(1)
                Location.distanceBetween(prev.latitude, prev.longitude, loc.latitude, loc.longitude, out)
                val current = _signals.value
                _signals.value = current.copy(movementMeters = current.movementMeters + out[0])
            }
            lastLocation = loc
        }
        locationListener = listener
        runCatching {
            listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { lm.isProviderEnabled(it) }
                .forEach { lm.requestLocationUpdates(it, 5_000L, 2f, listener) }
        }
    }

    private fun registerScreen(ctx: ConditionContext) {
        val recv = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                when (i?.action) {
                    Intent.ACTION_SCREEN_ON -> screenOnSinceMs = System.currentTimeMillis()
                    Intent.ACTION_SCREEN_OFF -> {
                        if (screenOnSinceMs > 0) {
                            val delta = ((System.currentTimeMillis() - screenOnSinceMs) / 1000L).toInt()
                            val cur = _signals.value
                            _signals.value = cur.copy(screenOnSeconds = cur.screenOnSeconds + delta)
                        }
                        screenOnSinceMs = 0L
                    }
                }
            }
        }
        screenReceiver = recv
        ctx.app.registerReceiver(recv, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        })
        // Assume screen is on right now (the user just tapped a button).
        screenOnSinceMs = System.currentTimeMillis()
    }

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val raw = e.values[0]
                if (stepBaseline < 0f) stepBaseline = raw
                val delta = (raw - stepBaseline).toInt().coerceAtLeast(0)
                val cur = _signals.value
                if (delta != cur.steps) _signals.value = cur.copy(steps = delta)
            }
            Sensor.TYPE_LINEAR_ACCELERATION,
            Sensor.TYPE_ACCELEROMETER -> {
                val (x, y, z) = Triple(e.values[0], e.values[1], e.values[2])
                var mag = sqrt(x * x + y * y + z * z)
                if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) mag -= SensorManager.GRAVITY_EARTH
                val now = System.currentTimeMillis()
                if (mag > 6f && now - lastJerkAtMs > 800L) {
                    lastJerkAtMs = now
                    val cur = _signals.value
                    _signals.value = cur.copy(motionEvents = cur.motionEvents + 1)
                }
            }
        }
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit

    override fun stop() {
        cleanup()
        _started.value = false
    }

    private fun cleanup() {
        monitorJob?.cancel(); monitorJob = null
        ctxRef?.let { ctx ->
            ctx.sensorManager.unregisterListener(this)
            screenReceiver?.let { runCatching { ctx.app.unregisterReceiver(it) } }
            locationListener?.let { listener ->
                runCatching { ctx.locationManager.removeUpdates(listener) }
            }
        }
        screenReceiver = null
        locationListener = null
        screenOnSinceMs = 0L
    }
}
