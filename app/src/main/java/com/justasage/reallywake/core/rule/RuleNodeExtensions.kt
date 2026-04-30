package com.justasage.reallywake.core.rule

import java.util.UUID

fun RuleNode.title(): String = when (this) {
    is RuleNode.Composite.And -> "ALL of"
    is RuleNode.Composite.Or -> "ANY of"
    is RuleNode.Composite.Not -> "NOT"
    is RuleNode.Leaf.Shake -> "Shake"
    is RuleNode.Leaf.GyroBalance -> "Balance the ball"
    is RuleNode.Leaf.Geofence -> "Reach a location"
    is RuleNode.Leaf.ScreenOn -> "Keep screen on"
    is RuleNode.Leaf.MathProblem -> "Math problem"
    is RuleNode.Leaf.TapCounter -> "Tap counter"
    is RuleNode.Leaf.Captcha -> "CAPTCHA"
    is RuleNode.Leaf.SlideGesture -> "Slide to confirm"
    is RuleNode.Leaf.QrCode -> "QR code"
    is RuleNode.Leaf.NfcTag -> "NFC tag"
    is RuleNode.Leaf.WifiNetwork -> "Wi-Fi network"
    is RuleNode.Leaf.BluetoothDevice -> "Bluetooth device"
    is RuleNode.Leaf.Biometric -> "Biometric / PIN"
    is RuleNode.Leaf.SmartDeviceActive -> "Smart wake check"
}

fun RuleNode.subtitle(): String = when (this) {
    is RuleNode.Composite -> "${children.size} child${if (children.size == 1) "" else "ren"}"
    is RuleNode.Leaf.Shake -> "%.0f m/s² for %.1fs".format(thresholdMps2, durationMs / 1000f)
    is RuleNode.Leaf.GyroBalance -> "Hold for %.1fs".format(holdMs / 1000f)
    is RuleNode.Leaf.Geofence ->
        (if (mustEnter) "Reach " else "Leave ") + "%.4f, %.4f ±%.0fm".format(lat, lng, radiusM)
    is RuleNode.Leaf.ScreenOn -> "%.1fs".format(durationMs / 1000f)
    is RuleNode.Leaf.MathProblem -> "Difficulty: ${difficulty.name.lowercase()}"
    is RuleNode.Leaf.TapCounter -> "$targetCount taps"
    is RuleNode.Leaf.Captcha -> "$length-char challenge"
    is RuleNode.Leaf.SlideGesture -> "Single slide gesture"
    is RuleNode.Leaf.QrCode -> "Scan: ${expectedPayload.take(20)}"
    is RuleNode.Leaf.NfcTag -> if (expectedTagId.isBlank()) "Any NFC tag" else "UID: $expectedTagId"
    is RuleNode.Leaf.WifiNetwork -> when {
        expectedBssid.isNotBlank() -> "BSSID: $expectedBssid"
        expectedSsid.isNotBlank() -> "SSID: $expectedSsid"
        else -> "Any Wi-Fi"
    }
    is RuleNode.Leaf.BluetoothDevice -> if (expectedMac.isBlank()) "Any nearby BLE" else expectedMac
    is RuleNode.Leaf.Biometric -> if (allowDeviceCredential) "Biometric or device PIN" else "Biometric only"
    is RuleNode.Leaf.SmartDeviceActive -> "${durationMinutes}-min background check"
}

fun RuleNode.Composite.toggleOp(): RuleNode.Composite = when (this) {
    is RuleNode.Composite.And -> RuleNode.Composite.Or(id, children)
    is RuleNode.Composite.Or -> RuleNode.Composite.And(id, children)
    is RuleNode.Composite.Not -> this
}

fun RuleNode.addChildAt(targetId: String, child: RuleNode): RuleNode {
    if (id == targetId && this is RuleNode.Composite) {
        return when (this) {
            is RuleNode.Composite.And -> copy(children = children + child)
            is RuleNode.Composite.Or -> copy(children = children + child)
            is RuleNode.Composite.Not -> this
        }
    }
    return when (this) {
        is RuleNode.Composite.And -> copy(children = children.map { it.addChildAt(targetId, child) })
        is RuleNode.Composite.Or -> copy(children = children.map { it.addChildAt(targetId, child) })
        is RuleNode.Composite.Not -> copy(child = this.child.addChildAt(targetId, child))
        is RuleNode.Leaf -> this
    }
}

fun RuleNode.replaceNode(targetId: String, replacement: RuleNode): RuleNode {
    if (id == targetId) return replacement
    return when (this) {
        is RuleNode.Composite.And -> copy(children = children.map { it.replaceNode(targetId, replacement) })
        is RuleNode.Composite.Or -> copy(children = children.map { it.replaceNode(targetId, replacement) })
        is RuleNode.Composite.Not -> copy(child = child.replaceNode(targetId, replacement))
        is RuleNode.Leaf -> this
    }
}

fun RuleNode.removeNode(targetId: String): RuleNode? {
    if (id == targetId) return null
    return when (this) {
        is RuleNode.Composite.And -> copy(children = children.mapNotNull { it.removeNode(targetId) })
        is RuleNode.Composite.Or -> copy(children = children.mapNotNull { it.removeNode(targetId) })
        is RuleNode.Composite.Not -> child.removeNode(targetId)?.let { copy(child = it) }
        is RuleNode.Leaf -> this
    }
}

fun newUuid(): String = UUID.randomUUID().toString()

/** True iff [this] is a composite with zero children. Used to short-circuit
 *  empty dismiss rules into auto-dismiss in the alarm flow. */
fun RuleNode.isEmptyComposite(): Boolean = this is RuleNode.Composite && this.children.isEmpty()
