package com.justasage.reallywake.ui.rule

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.justasage.reallywake.R
import com.justasage.reallywake.core.rule.RuleNode

/**
 * Compose-side i18n wrappers around the plain-Kotlin [com.justasage.reallywake.core.rule.title]
 * helpers. The non-Composable versions are still used in tests and fallback
 * paths; UI code should prefer these.
 */

@Composable
fun RuleNode.Leaf.titleString(): String = when (this) {
    is RuleNode.Leaf.SlideGesture -> stringResource(id = R.string.leaf_title_slide)
    is RuleNode.Leaf.TapCounter -> stringResource(id = R.string.leaf_title_tap)
    is RuleNode.Leaf.MathProblem -> stringResource(id = R.string.leaf_title_math)
    is RuleNode.Leaf.Captcha -> stringResource(id = R.string.leaf_title_captcha)
    is RuleNode.Leaf.Shake -> stringResource(id = R.string.leaf_title_shake)
    is RuleNode.Leaf.GyroBalance -> stringResource(id = R.string.leaf_title_gyro)
    is RuleNode.Leaf.Geofence -> stringResource(id = R.string.leaf_title_geofence)
    is RuleNode.Leaf.ScreenOn -> stringResource(id = R.string.leaf_title_screen_on)
    is RuleNode.Leaf.QrCode -> stringResource(id = R.string.leaf_title_qr)
    is RuleNode.Leaf.NfcTag -> stringResource(id = R.string.leaf_title_nfc)
    is RuleNode.Leaf.WifiNetwork -> stringResource(id = R.string.leaf_title_wifi)
    is RuleNode.Leaf.BluetoothDevice -> stringResource(id = R.string.leaf_title_bt)
    is RuleNode.Leaf.Biometric -> stringResource(id = R.string.leaf_title_biometric)
    is RuleNode.Leaf.SmartDeviceActive -> stringResource(id = R.string.leaf_title_smart_active)
}

@Composable
fun RuleNode.Leaf.subtitleString(): String = when (this) {
    is RuleNode.Leaf.SlideGesture -> stringResource(id = R.string.leaf_subtitle_slide)
    is RuleNode.Leaf.TapCounter -> stringResource(id = R.string.leaf_subtitle_tap, targetCount)
    is RuleNode.Leaf.Captcha -> stringResource(id = R.string.leaf_subtitle_captcha, length)
    is RuleNode.Leaf.MathProblem -> when (difficulty) {
        RuleNode.Leaf.MathDifficulty.EASY -> stringResource(id = R.string.leaf_subtitle_math_easy)
        RuleNode.Leaf.MathDifficulty.NORMAL -> stringResource(id = R.string.leaf_subtitle_math_normal)
        RuleNode.Leaf.MathDifficulty.HARD -> stringResource(id = R.string.leaf_subtitle_math_hard)
    }
    is RuleNode.Leaf.Shake -> stringResource(id = R.string.leaf_subtitle_shake, thresholdMps2, durationMs / 1000f)
    is RuleNode.Leaf.GyroBalance -> stringResource(id = R.string.leaf_subtitle_gyro, holdMs / 1000f)
    is RuleNode.Leaf.Geofence -> when {
        lat == 0.0 && lng == 0.0 -> stringResource(id = R.string.leaf_subtitle_geofence_unset)
        mustEnter -> stringResource(id = R.string.leaf_subtitle_geofence_enter, lat, lng, radiusM)
        else -> stringResource(id = R.string.leaf_subtitle_geofence_leave, lat, lng, radiusM)
    }
    is RuleNode.Leaf.ScreenOn -> stringResource(id = R.string.leaf_subtitle_screen_on, durationMs / 1000f)
    is RuleNode.Leaf.QrCode -> stringResource(id = R.string.leaf_subtitle_qr, expectedPayload.take(24))
    is RuleNode.Leaf.NfcTag ->
        if (expectedTagId.isBlank()) stringResource(id = R.string.leaf_subtitle_nfc_any)
        else stringResource(id = R.string.leaf_subtitle_nfc_specific, expectedTagId)
    is RuleNode.Leaf.WifiNetwork -> when {
        expectedBssid.isNotBlank() -> stringResource(id = R.string.leaf_subtitle_wifi_bssid, expectedBssid)
        expectedSsid.isNotBlank() -> stringResource(id = R.string.leaf_subtitle_wifi_ssid, expectedSsid)
        else -> stringResource(id = R.string.leaf_subtitle_wifi_any)
    }
    is RuleNode.Leaf.BluetoothDevice ->
        if (expectedMac.isBlank()) stringResource(id = R.string.leaf_subtitle_bt_any)
        else stringResource(id = R.string.leaf_subtitle_bt_specific, expectedMac)
    is RuleNode.Leaf.Biometric ->
        if (allowDeviceCredential) stringResource(id = R.string.leaf_subtitle_biometric_credential)
        else stringResource(id = R.string.leaf_subtitle_biometric_strong)
    is RuleNode.Leaf.SmartDeviceActive ->
        stringResource(id = R.string.leaf_subtitle_smart_active, durationMinutes)
}
