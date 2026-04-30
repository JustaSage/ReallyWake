package com.justasage.reallywake.ui.alarm

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.KeyboardDoubleArrowRight
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.justasage.reallywake.R
import com.justasage.reallywake.alarm.AlarmRuleHost
import com.justasage.reallywake.core.condition.BiometricCondition
import com.justasage.reallywake.core.condition.BluetoothMacCondition
import com.justasage.reallywake.core.condition.CaptchaCondition
import com.justasage.reallywake.core.condition.GeofenceCondition
import com.justasage.reallywake.core.condition.GyroBalanceCondition
import com.justasage.reallywake.core.condition.MathProblemCondition
import com.justasage.reallywake.core.condition.NfcTagCondition
import com.justasage.reallywake.core.condition.QrCodeCondition
import com.justasage.reallywake.core.condition.SlideGestureCondition
import com.justasage.reallywake.core.condition.SmartDeviceActiveCondition
import com.justasage.reallywake.core.condition.TapCounterCondition
import com.justasage.reallywake.core.condition.WifiNetworkCondition
import com.justasage.reallywake.core.rule.CompositeCondition
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionState
import com.justasage.reallywake.core.rule.LogicOps
import com.justasage.reallywake.core.rule.NotCondition
import kotlin.math.roundToInt

/**
 * SUSPENDED-state UI: live view of the dismiss-rule tree. Stateless; observes
 * the host's flows so rotation just re-binds to the same VM-owned host.
 */
@Composable
fun SuspendedRuleScreen(
    host: AlarmRuleHost,
    onDismissNow: () -> Unit,
) {
    val rootState by host.rootState.collectAsState()
    val remaining by host.remainingMs.collectAsState()
    val timeoutProgress = (1f - remaining.toFloat() / host.timeoutMs).coerceIn(0f, 1f)
    val secondsLeft = ((remaining + 999) / 1000).toInt().coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(PaddingValues(horizontal = 16.dp, vertical = 24.dp)),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = if (rootState is ConditionState.Satisfied)
                    stringResource(id = R.string.suspended_all_satisfied)
                else
                    stringResource(id = R.string.suspended_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(id = R.string.suspended_countdown, secondsLeft),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { timeoutProgress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            RuleTreeView(host = host, modifier = Modifier.fillMaxSize())
        }

        TextButton(onClick = onDismissNow, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(id = R.string.suspended_dismiss))
        }
    }
}

/** Reusable rule-tree renderer used by both the suspend and dismiss screens. */
@Composable
fun RuleTreeView(host: AlarmRuleHost, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        renderCondition(host.root, depth = 0)
    }
}

private fun LazyListScope.renderCondition(condition: Condition, depth: Int) {
    when (condition) {
        is CompositeCondition -> {
            item(key = condition.id) { CompositeRow(condition, depth) }
            condition.children.forEach { renderCondition(it, depth + 1) }
        }
        is NotCondition -> {
            item(key = condition.id) { NotRow(depth) }
            renderCondition(condition.child, depth + 1)
        }
        else -> item(key = condition.id) { LeafRow(condition, depth) }
    }
}

@Composable
private fun CompositeRow(condition: CompositeCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val opLabel = when (condition.op) {
        LogicOps.And -> stringResource(id = R.string.rule_op_and)
        LogicOps.Or -> stringResource(id = R.string.rule_op_or)
        else -> condition.displayName
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = opLabel, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            StateChip(state = state)
        }
    }
}

@Composable
private fun NotRow(depth: Int) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Block, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(id = R.string.rule_op_not), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun LeafRow(condition: Condition, depth: Int) {
    when (condition) {
        is TapCounterCondition -> TapCounterCard(condition, depth)
        is MathProblemCondition -> MathProblemCard(condition, depth)
        is CaptchaCondition -> CaptchaCard(condition, depth)
        is SlideGestureCondition -> SlideGestureCard(condition, depth)
        is QrCodeCondition -> QrCodeCard(condition, depth)
        is NfcTagCondition -> NfcTagCard(condition, depth)
        is WifiNetworkCondition -> WifiCard(condition, depth)
        is BluetoothMacCondition -> BluetoothCard(condition, depth)
        is GeofenceCondition -> GeofenceCard(condition, depth)
        is GyroBalanceCondition -> GyroBalanceCard(condition, depth)
        is BiometricCondition -> BiometricCard(condition, depth)
        is SmartDeviceActiveCondition -> SmartDeviceActiveCard(condition, depth)
        else -> GenericLeafCard(condition, depth)
    }
}

@Composable
private fun NfcTagCard(condition: NfcTagCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val wrong by condition.lastWrong.collectAsState()
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.nfc_card_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (condition.expectedTagId.isBlank()) {
                    stringResource(id = R.string.nfc_card_target_any)
                } else {
                    stringResource(id = R.string.nfc_card_target_specific, condition.expectedTagId)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state is ConditionState.Failed) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(id = R.string.nfc_card_unsupported),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (wrong) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(id = R.string.nfc_card_wrong),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun WifiCard(condition: WifiNetworkCondition, depth: Int) {
    val state by condition.state.collectAsState()
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.wifi_card_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    condition.expectedBssid.isNotBlank() ->
                        stringResource(id = R.string.wifi_card_target_bssid, condition.expectedBssid)
                    condition.expectedSsid.isNotBlank() ->
                        stringResource(id = R.string.wifi_card_target_ssid, condition.expectedSsid)
                    else -> stringResource(id = R.string.wifi_card_target_any)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state is ConditionState.Failed) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(id = R.string.wifi_card_no_permission),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun BluetoothCard(condition: BluetoothMacCondition, depth: Int) {
    val state by condition.state.collectAsState()
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.bt_card_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (condition.expectedMac.isBlank()) {
                    stringResource(id = R.string.bt_card_target_any)
                } else {
                    stringResource(id = R.string.bt_card_target_mac, condition.expectedMac)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state is ConditionState.Failed) {
                val reason = (state as ConditionState.Failed).reason
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        "BLUETOOTH_SCAN" in reason -> stringResource(id = R.string.bt_card_no_permission)
                        "Bluetooth is off" in reason -> stringResource(id = R.string.bt_card_off)
                        else -> reason
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun GeofenceCard(condition: GeofenceCondition, depth: Int) {
    val state by condition.state.collectAsState()
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.geofence_card_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    id = if (condition.mustEnter) R.string.leaf_subtitle_geofence_enter
                         else R.string.leaf_subtitle_geofence_leave,
                    condition.lat, condition.lng, condition.radiusM,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state is ConditionState.Failed) {
                val reason = (state as ConditionState.Failed).reason
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if ("ACCESS_FINE_LOCATION" in reason)
                        stringResource(id = R.string.geofence_card_no_permission)
                    else reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun QrCodeCard(condition: QrCodeCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val wrong by condition.lastScanWrong.collectAsState()
    val isDone = state is ConditionState.Satisfied
    val prompt = stringResource(id = R.string.qr_card_action)

    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(
        com.justasage.reallywake.ui.qr.qrScanContract(),
    ) { result ->
        val payload = result?.contents ?: return@rememberLauncherForActivityResult
        condition.reportScan(payload)
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.qr_card_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(id = R.string.qr_card_target, condition.expectedPayload),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (wrong) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(id = R.string.qr_wrong),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    condition.clearError()
                    launcher.launch(com.justasage.reallywake.ui.qr.qrScanOptions(prompt))
                },
                enabled = !isDone,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(id = R.string.qr_card_action))
            }
        }
    }
}

@Composable
private fun TapCounterCard(condition: TapCounterCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val progress by condition.progress.collectAsState()
    val remaining = (condition.targetCount - progress).coerceAtLeast(0)
    val isDone = state is ConditionState.Satisfied

    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.tap_counter_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(id = R.string.tap_counter_progress, progress, condition.targetCount),
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { condition.tap() },
                enabled = !isDone,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(
                    text = if (isDone) stringResource(id = R.string.tap_counter_done)
                    else stringResource(id = R.string.tap_counter_button, remaining),
                )
            }
        }
    }
}

@Composable
private fun MathProblemCard(condition: MathProblemCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val problem by condition.problem.collectAsState()
    val wrong by condition.lastAttemptWrong.collectAsState()
    val isDone = state is ConditionState.Satisfied
    val keyboard = LocalSoftwareKeyboardController.current
    var input by rememberSaveable(condition.id, problem) { mutableStateOf("") }

    val submit = {
        input.trim().toIntOrNull()?.let { value ->
            condition.submit(value)
            input = ""
            keyboard?.hide()
        }
        Unit
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.math_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(id = R.string.math_question, problem.a, problem.b),
                style = MaterialTheme.typography.headlineSmall,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it.filter { ch -> ch.isDigit() || ch == '-' }
                    if (wrong) condition.clearError()
                },
                singleLine = true,
                enabled = !isDone,
                isError = wrong,
                supportingText = if (wrong) {
                    { Text(stringResource(id = R.string.math_wrong)) }
                } else null,
                label = { Text(stringResource(id = R.string.math_answer_label)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { submit() },
                enabled = !isDone && input.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(id = R.string.math_submit))
            }
        }
    }
}

@Composable
private fun CaptchaCard(condition: CaptchaCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val challenge by condition.challenge.collectAsState()
    val wrong by condition.lastAttemptWrong.collectAsState()
    val isDone = state is ConditionState.Satisfied
    val keyboard = LocalSoftwareKeyboardController.current
    var typed by rememberSaveable(condition.id, challenge) { mutableStateOf("") }

    val submit = {
        condition.submit(typed.trim())
        typed = ""
        keyboard?.hide()
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.captcha_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(8.dp))
            Text(stringResource(id = R.string.captcha_hint), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(8.dp))
            CaptchaCanvas(challenge = challenge)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = typed,
                onValueChange = {
                    typed = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(challenge.length)
                    if (wrong) condition.clearError()
                },
                singleLine = true,
                enabled = !isDone,
                isError = wrong,
                supportingText = if (wrong) {
                    { Text(stringResource(id = R.string.captcha_wrong)) }
                } else null,
                label = { Text(stringResource(id = R.string.captcha_field_label)) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { submit() },
                enabled = !isDone && typed.length == challenge.length,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(id = R.string.captcha_submit))
            }
        }
    }
}

@Composable
private fun CaptchaCanvas(challenge: String) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val noise = MaterialTheme.colorScheme.outline
    val density = LocalDensity.current
    val height = 96.dp
    val onSurfaceArgb = onSurface.toArgb()
    val accentArgb = accent.toArgb()

    Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
        val w = size.width
        val h = size.height
        repeat(8) { i ->
            val sx = (i * 73 % 100) / 100f * w
            val sy = (i * 37 % 100) / 100f * h
            drawLine(
                color = noise.copy(alpha = 0.4f),
                start = Offset(sx, sy),
                end = Offset(w - sx, h - sy),
                strokeWidth = with(density) { 1.5.dp.toPx() },
            )
        }
        if (challenge.isEmpty()) return@Canvas
        val cellW = w / challenge.length
        val baseFontPx = with(density) { 36.sp.toPx() }
        val nativePaint = android.graphics.Paint().apply {
            isAntiAlias = true
            isFakeBoldText = true
            textSize = baseFontPx
        }
        challenge.forEachIndexed { idx, ch ->
            val cx = cellW * idx + cellW / 2
            val cy = h / 2
            val angleDeg = ((idx * 53 + ch.code * 7) % 60 - 30).toFloat()
            rotate(degrees = angleDeg, pivot = Offset(cx, cy)) {
                nativePaint.color = if (idx % 2 == 0) accentArgb else onSurfaceArgb
                val text = ch.toString()
                val textWidth = nativePaint.measureText(text)
                drawContext.canvas.nativeCanvas.drawText(
                    text,
                    cx - textWidth / 2,
                    cy + baseFontPx / 3,
                    nativePaint,
                )
            }
        }
    }
}

@Composable
private fun SlideGestureCard(condition: SlideGestureCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val isDone = state is ConditionState.Satisfied
    val density = LocalDensity.current
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    var thumbX by remember { mutableFloatStateOf(0f) }
    val thumbSize = 56.dp
    val thumbPx = with(density) { thumbSize.toPx() }

    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.slide_label), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(thumbSize)
                    .clip(RoundedCornerShape(thumbSize / 2))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .onSizeChanged { trackWidthPx = it.width.toFloat() }
                    .pointerInput(condition.id, isDone) {
                        if (isDone) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (trackWidthPx > 0 && thumbX >= trackWidthPx - thumbPx - 4f) {
                                    condition.confirm()
                                } else {
                                    thumbX = 0f
                                }
                            },
                            onHorizontalDrag = { _, delta ->
                                thumbX = (thumbX + delta).coerceIn(0f, (trackWidthPx - thumbPx).coerceAtLeast(0f))
                            },
                        )
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(id = if (isDone) R.string.slide_done else R.string.slide_label),
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .offset { IntOffset(thumbX.roundToInt(), 0) }
                        .size(thumbSize)
                        .clip(RoundedCornerShape(thumbSize / 2))
                        .background(
                            if (isDone) MaterialTheme.colorScheme.tertiary
                            else MaterialTheme.colorScheme.primary,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardDoubleArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun BiometricCard(condition: BiometricCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val lastError by condition.lastError.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.biometric_card_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(id = R.string.biometric_card_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state !is ConditionState.Satisfied) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val activity = ctx as? androidx.fragment.app.FragmentActivity ?: return@Button
                        com.justasage.reallywake.ui.alarm.BiometricPromptLauncher.show(
                            activity = activity,
                            allowDeviceCredential = condition.allowDeviceCredential,
                            onSuccess = {
                                condition.report(ConditionState.Satisfied)
                                condition.reportError(null)
                            },
                            onError = { msg -> condition.reportError(msg) },
                        )
                    },
                ) { Text(stringResource(id = R.string.biometric_card_action)) }
            }
            if (lastError != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = lastError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun GyroBalanceCard(condition: GyroBalanceCondition, depth: Int) {
    val state by condition.state.collectAsState()
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.leaf_title_gyro), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            if (state !is ConditionState.Satisfied) {
                Spacer(Modifier.height(12.dp))
                com.justasage.reallywake.ui.conditiongame.GyroBalanceBody(condition = condition)
            }
        }
    }
}

@Composable
private fun SmartDeviceActiveCard(condition: SmartDeviceActiveCondition, depth: Int) {
    val state by condition.state.collectAsState()
    val started by condition.started.collectAsState()
    val remaining by condition.remainingSeconds.collectAsState()
    val signals by condition.signals.collectAsState()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(id = R.string.smart_active_card_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                StateChip(state = state)
            }
            Spacer(Modifier.height(4.dp))
            if (!started && state !is ConditionState.Satisfied) {
                Text(
                    stringResource(id = R.string.smart_active_card_intro, condition.durationMinutes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        condition.begin()
                        // Hide the alarm activity; the foreground alarm service
                        // keeps the process alive while the rule host runs.
                        (ctx as? android.app.Activity)?.moveTaskToBack(true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(id = R.string.smart_active_start)) }
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(id = R.string.smart_active_perm_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(stringResource(id = R.string.smart_active_remaining, remaining))
                Spacer(Modifier.height(4.dp))
                Text(stringResource(id = R.string.smart_active_signal_steps, signals.steps, condition.requireSteps))
                Text(stringResource(id = R.string.smart_active_signal_movement, signals.movementMeters.toInt(), condition.requireMovementMeters.toInt()))
                Text(stringResource(id = R.string.smart_active_signal_screen, signals.screenOnSeconds, condition.requireScreenSeconds))
                Text(stringResource(id = R.string.smart_active_signal_motion, signals.motionEvents, condition.requireMotionEvents))
            }
        }
    }
}

@Composable
private fun GenericLeafCard(condition: Condition, depth: Int) {
    val state by condition.state.collectAsState()
    ElevatedCard(modifier = Modifier.fillMaxWidth().padding(start = (depth * 16).dp)) {
        ListItem(
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
            headlineContent = { Text(condition.displayName) },
            trailingContent = { StateChip(state = state) },
        )
    }
}

@Composable
private fun StateChip(state: ConditionState) {
    val (label, icon, tint) = when (state) {
        is ConditionState.Satisfied -> Triple(
            stringResource(id = R.string.rule_status_satisfied),
            Icons.Filled.CheckCircle as ImageVector,
            MaterialTheme.colorScheme.tertiary,
        )
        is ConditionState.Failed -> Triple(
            stringResource(id = R.string.rule_status_failed, state.reason),
            Icons.Filled.Block as ImageVector,
            MaterialTheme.colorScheme.error,
        )
        else -> Triple(
            stringResource(id = R.string.rule_status_pending),
            Icons.Filled.HourglassTop as ImageVector,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    AssistChip(
        onClick = {},
        enabled = false,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(AssistChipDefaults.IconSize),
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            disabledLabelColor = tint,
            disabledLeadingIconContentColor = tint,
            disabledContainerColor = Color.Transparent,
        ),
    )
}
