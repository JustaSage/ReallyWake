package com.justasage.reallywake.ui.alarmedit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.justasage.reallywake.R
import com.justasage.reallywake.core.rule.RuleNode

/**
 * Single bottom sheet that hosts every leaf-editor body. The body is selected
 * by [leaf] type and produces an updated [RuleNode.Leaf] via [onSave]. Geofence
 * keeps its dedicated map-picker route — that one needs Activity-scope nav, not
 * a sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeafEditorSheet(
    leaf: RuleNode.Leaf,
    onSave: (RuleNode.Leaf) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(id = R.string.leaf_editor_title),
                style = MaterialTheme.typography.titleLarge,
            )
            when (leaf) {
                is RuleNode.Leaf.TapCounter -> TapCounterBody(leaf, onSave)
                is RuleNode.Leaf.Shake -> ShakeBody(leaf, onSave)
                is RuleNode.Leaf.GyroBalance -> GyroBody(leaf, onSave)
                is RuleNode.Leaf.ScreenOn -> ScreenOnBody(leaf, onSave)
                is RuleNode.Leaf.MathProblem -> MathBody(leaf, onSave)
                is RuleNode.Leaf.Captcha -> CaptchaBody(leaf, onSave)
                is RuleNode.Leaf.QrCode -> QrBody(leaf, onSave)
                is RuleNode.Leaf.NfcTag -> NfcBody(leaf, onSave)
                is RuleNode.Leaf.WifiNetwork -> WifiBody(leaf, onSave)
                is RuleNode.Leaf.BluetoothDevice -> BluetoothBody(leaf, onSave)
                is RuleNode.Leaf.Biometric -> BiometricBody(leaf, onSave)
                is RuleNode.Leaf.SmartDeviceActive -> SmartActiveBody(leaf, onSave)
                is RuleNode.Leaf.Geofence,
                is RuleNode.Leaf.SlideGesture -> Text(stringResource(id = R.string.leaf_editor_no_params))
            }
        }
    }
}

@Composable
private fun TapCounterBody(leaf: RuleNode.Leaf.TapCounter, onSave: (RuleNode.Leaf) -> Unit) {
    var count by remember { mutableStateOf(leaf.targetCount.toFloat()) }
    SliderRow(
        labelRes = R.string.leaf_editor_tap_count,
        labelArg = count.toInt(),
        value = count,
        range = 1f..50f,
        steps = 48,
        onChange = { count = it },
    )
    SaveButton { onSave(leaf.copy(targetCount = count.toInt().coerceIn(1, 100))) }
}

@Composable
private fun ShakeBody(leaf: RuleNode.Leaf.Shake, onSave: (RuleNode.Leaf) -> Unit) {
    var threshold by remember { mutableStateOf(leaf.thresholdMps2) }
    var durationS by remember { mutableStateOf(leaf.durationMs / 1000f) }
    Text(stringResource(id = R.string.leaf_editor_shake_threshold, threshold))
    Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 5f..30f, steps = 24)
    Text(stringResource(id = R.string.leaf_editor_shake_duration, durationS))
    Slider(value = durationS, onValueChange = { durationS = it }, valueRange = 0.5f..5f, steps = 8)
    SaveButton { onSave(leaf.copy(thresholdMps2 = threshold, durationMs = (durationS * 1000).toLong())) }
}

@Composable
private fun GyroBody(leaf: RuleNode.Leaf.GyroBalance, onSave: (RuleNode.Leaf) -> Unit) {
    var holdS by remember { mutableStateOf(leaf.holdMs / 1000f) }
    var width by remember { mutableStateOf(leaf.targetWidth) }
    Text(stringResource(id = R.string.leaf_editor_gyro_hold, holdS))
    Slider(value = holdS, onValueChange = { holdS = it }, valueRange = 1f..10f, steps = 17)
    Text(stringResource(id = R.string.leaf_editor_gyro_width, width))
    Slider(value = width, onValueChange = { width = it }, valueRange = 0.05f..0.5f, steps = 8)
    SaveButton { onSave(leaf.copy(holdMs = (holdS * 1000).toLong(), targetWidth = width)) }
}

@Composable
private fun ScreenOnBody(leaf: RuleNode.Leaf.ScreenOn, onSave: (RuleNode.Leaf) -> Unit) {
    var durationS by remember { mutableStateOf(leaf.durationMs / 1000f) }
    Text(stringResource(id = R.string.leaf_editor_screen_on_duration, durationS))
    Slider(value = durationS, onValueChange = { durationS = it }, valueRange = 5f..600f, steps = 0)
    SaveButton { onSave(leaf.copy(durationMs = (durationS * 1000).toLong())) }
}

@Composable
private fun MathBody(leaf: RuleNode.Leaf.MathProblem, onSave: (RuleNode.Leaf) -> Unit) {
    var diff by remember { mutableStateOf(leaf.difficulty) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            RuleNode.Leaf.MathDifficulty.EASY to R.string.math_difficulty_easy,
            RuleNode.Leaf.MathDifficulty.NORMAL to R.string.math_difficulty_normal,
            RuleNode.Leaf.MathDifficulty.HARD to R.string.math_difficulty_hard,
        ).forEach { (d, label) ->
            FilterChip(selected = diff == d, onClick = { diff = d }, label = { Text(stringResource(id = label)) })
        }
    }
    SaveButton { onSave(leaf.copy(difficulty = diff)) }
}

@Composable
private fun CaptchaBody(leaf: RuleNode.Leaf.Captcha, onSave: (RuleNode.Leaf) -> Unit) {
    var len by remember { mutableStateOf(leaf.length.toFloat()) }
    SliderRow(
        labelRes = R.string.leaf_editor_captcha_length,
        labelArg = len.toInt(),
        value = len,
        range = 3f..10f,
        steps = 6,
        onChange = { len = it },
    )
    SaveButton { onSave(leaf.copy(length = len.toInt().coerceIn(3, 12))) }
}

@Composable
private fun QrBody(leaf: RuleNode.Leaf.QrCode, onSave: (RuleNode.Leaf) -> Unit) {
    var payload by remember { mutableStateOf(leaf.expectedPayload) }
    OutlinedTextField(
        value = payload,
        onValueChange = { payload = it },
        label = { Text(stringResource(id = R.string.leaf_editor_qr_payload)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    SaveButton { onSave(leaf.copy(expectedPayload = payload)) }
}

@Composable
private fun NfcBody(leaf: RuleNode.Leaf.NfcTag, onSave: (RuleNode.Leaf) -> Unit) {
    var uid by remember { mutableStateOf(leaf.expectedTagId) }
    OutlinedTextField(
        value = uid,
        onValueChange = { uid = it.lowercase().filter { c -> c.isLetterOrDigit() } },
        label = { Text(stringResource(id = R.string.leaf_editor_nfc_uid)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    SaveButton { onSave(leaf.copy(expectedTagId = uid)) }
}

@Composable
private fun WifiBody(leaf: RuleNode.Leaf.WifiNetwork, onSave: (RuleNode.Leaf) -> Unit) {
    var ssid by remember { mutableStateOf(leaf.expectedSsid) }
    var bssid by remember { mutableStateOf(leaf.expectedBssid) }
    OutlinedTextField(
        value = ssid,
        onValueChange = { ssid = it },
        label = { Text(stringResource(id = R.string.leaf_editor_wifi_ssid)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    OutlinedTextField(
        value = bssid,
        onValueChange = { bssid = it.lowercase() },
        label = { Text(stringResource(id = R.string.leaf_editor_wifi_bssid)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    SaveButton { onSave(leaf.copy(expectedSsid = ssid, expectedBssid = bssid)) }
}

@Composable
private fun BluetoothBody(leaf: RuleNode.Leaf.BluetoothDevice, onSave: (RuleNode.Leaf) -> Unit) {
    var mac by remember { mutableStateOf(leaf.expectedMac) }
    OutlinedTextField(
        value = mac,
        onValueChange = { mac = it.uppercase() },
        label = { Text(stringResource(id = R.string.leaf_editor_bt_mac)) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
    SaveButton { onSave(leaf.copy(expectedMac = mac)) }
}

@Composable
private fun SmartActiveBody(leaf: RuleNode.Leaf.SmartDeviceActive, onSave: (RuleNode.Leaf) -> Unit) {
    var duration by remember { mutableStateOf(leaf.durationMinutes.toFloat()) }
    var passing by remember { mutableStateOf(leaf.passingSignals.toFloat()) }
    Text(stringResource(id = R.string.leaf_editor_smart_duration, duration.toInt()))
    Slider(value = duration, onValueChange = { duration = it }, valueRange = 1f..30f, steps = 28)
    Text(stringResource(id = R.string.leaf_editor_smart_passing, passing.toInt()))
    Slider(value = passing, onValueChange = { passing = it }, valueRange = 1f..4f, steps = 2)
    SaveButton {
        onSave(leaf.copy(
            durationMinutes = duration.toInt().coerceIn(1, 60),
            passingSignals = passing.toInt().coerceIn(1, 4),
        ))
    }
}

@Composable
private fun BiometricBody(leaf: RuleNode.Leaf.Biometric, onSave: (RuleNode.Leaf) -> Unit) {
    var allow by remember { mutableStateOf(leaf.allowDeviceCredential) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(id = R.string.leaf_editor_biometric_allow_pin), modifier = Modifier.weight(1f))
        Switch(checked = allow, onCheckedChange = { allow = it })
    }
    SaveButton { onSave(leaf.copy(allowDeviceCredential = allow)) }
}

@Composable
private fun SliderRow(
    labelRes: Int,
    labelArg: Any,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    Text(stringResource(id = labelRes, labelArg))
    Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
}

@Composable
private fun SaveButton(onSave: () -> Unit) {
    Spacer(Modifier.height(8.dp))
    FilledTonalButton(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(id = R.string.editor_save))
    }
}
