package com.justasage.reallywake.ui.rule

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adjust
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nfc
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.ui.graphics.vector.ImageVector
import com.justasage.reallywake.R
import com.justasage.reallywake.core.rule.RuleNode

data class CatalogEntry(
    val key: String,
    @StringRes val titleRes: Int,
    val icon: ImageVector,
    /** false → entry only appears in the dismiss-rule picker, never in suspend. */
    val visibleInSuspend: Boolean = true,
    val makeDefault: (id: String) -> RuleNode.Leaf,
) {
    companion object {
        val all: List<CatalogEntry> = listOf(
            CatalogEntry("slide", R.string.leaf_title_slide, Icons.Filled.PanTool) { RuleNode.Leaf.SlideGesture(it) },
            CatalogEntry("tap", R.string.leaf_title_tap, Icons.Filled.TouchApp) { RuleNode.Leaf.TapCounter(it) },
            CatalogEntry("math", R.string.leaf_title_math, Icons.Filled.Calculate) { RuleNode.Leaf.MathProblem(it) },
            CatalogEntry("captcha", R.string.leaf_title_captcha, Icons.Filled.Pattern) { RuleNode.Leaf.Captcha(it) },
            CatalogEntry("qr", R.string.leaf_title_qr, Icons.Filled.QrCodeScanner) { RuleNode.Leaf.QrCode(it) },
            CatalogEntry("nfc", R.string.leaf_title_nfc, Icons.Filled.Nfc) { RuleNode.Leaf.NfcTag(it) },
            CatalogEntry("wifi", R.string.leaf_title_wifi, Icons.Filled.Wifi) { RuleNode.Leaf.WifiNetwork(it) },
            CatalogEntry("bt", R.string.leaf_title_bt, Icons.Filled.Bluetooth) { RuleNode.Leaf.BluetoothDevice(it) },
            CatalogEntry("geofence", R.string.leaf_title_geofence, Icons.Filled.LocationOn) {
                RuleNode.Leaf.Geofence(it, lat = 0.0, lng = 0.0)
            },
            CatalogEntry("shake", R.string.leaf_title_shake, Icons.Filled.Vibration) { RuleNode.Leaf.Shake(it) },
            CatalogEntry("gyro", R.string.leaf_title_gyro, Icons.Filled.Adjust) { RuleNode.Leaf.GyroBalance(it) },
            CatalogEntry("screen_on", R.string.leaf_title_screen_on, Icons.Filled.Smartphone) { RuleNode.Leaf.ScreenOn(it) },
            CatalogEntry("biometric", R.string.leaf_title_biometric, Icons.Filled.Fingerprint) { RuleNode.Leaf.Biometric(it) },
            CatalogEntry(
                key = "smart_active",
                titleRes = R.string.leaf_title_smart_active,
                icon = Icons.Filled.DirectionsRun,
                visibleInSuspend = false,
            ) { RuleNode.Leaf.SmartDeviceActive(it) },
        )
    }
}

fun RuleNode.Leaf.icon(): ImageVector = when (this) {
    is RuleNode.Leaf.Shake -> Icons.Filled.Vibration
    is RuleNode.Leaf.GyroBalance -> Icons.Filled.Adjust
    is RuleNode.Leaf.Geofence -> Icons.Filled.LocationOn
    is RuleNode.Leaf.ScreenOn -> Icons.Filled.Smartphone
    is RuleNode.Leaf.MathProblem -> Icons.Filled.Calculate
    is RuleNode.Leaf.TapCounter -> Icons.Filled.TouchApp
    is RuleNode.Leaf.Captcha -> Icons.Filled.Pattern
    is RuleNode.Leaf.SlideGesture -> Icons.Filled.PanTool
    is RuleNode.Leaf.QrCode -> Icons.Filled.QrCodeScanner
    is RuleNode.Leaf.NfcTag -> Icons.Filled.Nfc
    is RuleNode.Leaf.WifiNetwork -> Icons.Filled.Wifi
    is RuleNode.Leaf.BluetoothDevice -> Icons.Filled.Bluetooth
    is RuleNode.Leaf.Biometric -> Icons.Filled.Fingerprint
    is RuleNode.Leaf.SmartDeviceActive -> Icons.Filled.DirectionsRun
}
