package com.justasage.reallywake.ui.conditiongame

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.justasage.reallywake.core.condition.GyroBalanceCondition
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Mini-game body: tilt the device to roll a virtual ball along a 1-D bar; the
 * condition becomes [ConditionState.Satisfied] once the ball stays inside the
 * highlighted target zone for [GyroBalanceCondition.holdMs] ms uninterrupted.
 *
 * Pure body composable so it can be embedded inline as a card on
 * [SuspendedRuleScreen] without a separate full-screen Activity.
 */
@Composable
fun GyroBalanceBody(
    condition: GyroBalanceCondition,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val sm = remember { ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager }

    var ballPos by remember { mutableFloatStateOf(0f) }      // [-1, 1]
    var velocity by remember { mutableFloatStateOf(0f) }
    var inZoneMs by remember { mutableLongStateOf(0L) }
    var done by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        var lastNs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val nowNs = e.timestamp
                val dt = if (lastNs == 0L) 0f else (nowNs - lastNs) / 1e9f
                lastNs = nowNs

                when (e.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> {
                        val tilt = (-e.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                        velocity += tilt * 1.6f * dt
                        velocity *= (1f - 1.5f * dt).coerceAtLeast(0f)
                    }
                    Sensor.TYPE_GYROSCOPE -> {
                        velocity += e.values[1] * 0.02f * dt
                    }
                }
                ballPos = (ballPos + velocity * dt * 4f).coerceIn(-1f, 1f)
                if (ballPos == -1f || ballPos == 1f) velocity = -velocity * 0.3f
            }

            override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
        }

        accel?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        gyro?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_GAME) }
        onDispose { sm.unregisterListener(listener) }
    }

    LaunchedEffect(Unit) {
        while (!done) {
            val inZone = abs(ballPos - condition.targetCenter) <= condition.targetWidth
            inZoneMs = if (inZone) inZoneMs + 16 else 0L
            if (inZoneMs >= condition.holdMs) {
                done = true
                condition.report(ConditionState.Satisfied)
            }
            delay(16)
        }
    }

    val progress = (inZoneMs.toFloat() / condition.holdMs).coerceIn(0f, 1f)
    val onSurface = MaterialTheme.colorScheme.onSurfaceVariant
    val zoneColor = MaterialTheme.colorScheme.tertiary
    val ballColor = MaterialTheme.colorScheme.primary
    val zoneCenter = condition.targetCenter
    val zoneWidth = condition.targetWidth

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
            val w = size.width
            val h = size.height
            val barH = 16.dp.toPx()
            drawRoundRect(
                color = onSurface.copy(alpha = 0.18f),
                topLeft = Offset(0f, h / 2 - barH / 2),
                size = Size(w, barH),
                cornerRadius = CornerRadius(barH / 2),
            )
            val zoneStart = w * (0.5f + (zoneCenter - zoneWidth) / 2f)
            val zoneEnd = w * (0.5f + (zoneCenter + zoneWidth) / 2f)
            drawRoundRect(
                color = zoneColor.copy(alpha = 0.7f),
                topLeft = Offset(zoneStart, h / 2 - 18.dp.toPx()),
                size = Size(zoneEnd - zoneStart, 36.dp.toPx()),
                cornerRadius = CornerRadius(18.dp.toPx()),
            )
            val ballX = w * (0.5f + ballPos / 2f)
            drawCircle(ballColor, radius = 26.dp.toPx(), center = Offset(ballX, h / 2))
        }
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(12.dp))
        Text("%.1f / %.1f s".format(inZoneMs / 1000f, condition.holdMs / 1000f))
    }
}

/** Full-screen variant kept for the navigator path. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GyroBalanceScreen(
    condition: GyroBalanceCondition,
    onDone: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Balance the ball") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        ) {
            GyroBalanceBody(condition = condition)
        }
    }
    LaunchedEffect(Unit) {
        condition.state.collect { if (it is ConditionState.Satisfied) onDone() }
    }
}
