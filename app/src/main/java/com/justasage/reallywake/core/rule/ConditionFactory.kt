package com.justasage.reallywake.core.rule

import com.justasage.reallywake.core.condition.BiometricCondition
import com.justasage.reallywake.core.condition.BluetoothMacCondition
import com.justasage.reallywake.core.condition.CaptchaCondition
import com.justasage.reallywake.core.condition.GeofenceCondition
import com.justasage.reallywake.core.condition.GyroBalanceCondition
import com.justasage.reallywake.core.condition.MathProblemCondition
import com.justasage.reallywake.core.condition.NfcTagCondition
import com.justasage.reallywake.core.condition.QrCodeCondition
import com.justasage.reallywake.core.condition.ScreenOnCondition
import com.justasage.reallywake.core.condition.ShakeDetectorCondition
import com.justasage.reallywake.core.condition.SlideGestureCondition
import com.justasage.reallywake.core.condition.SmartDeviceActiveCondition
import com.justasage.reallywake.core.condition.TapCounterCondition
import com.justasage.reallywake.core.condition.WifiNetworkCondition

object ConditionFactory {
    fun build(node: RuleNode): Condition = when (node) {
        is RuleNode.Composite.And -> CompositeCondition(
            node.id, "ALL of", LogicOps.And, node.children.map(::build)
        )
        is RuleNode.Composite.Or -> CompositeCondition(
            node.id, "ANY of", LogicOps.Or, node.children.map(::build)
        )
        is RuleNode.Composite.Not -> NotCondition(node.id, build(node.child))

        is RuleNode.Leaf.Shake ->
            ShakeDetectorCondition(node.id, node.thresholdMps2, node.durationMs)
        is RuleNode.Leaf.GyroBalance ->
            GyroBalanceCondition(node.id, node.holdMs, node.targetWidth, node.targetCenter)
        is RuleNode.Leaf.Geofence ->
            GeofenceCondition(node.id, node.lat, node.lng, node.radiusM, node.mustEnter)
        is RuleNode.Leaf.ScreenOn ->
            ScreenOnCondition(node.id, node.durationMs)
        is RuleNode.Leaf.MathProblem ->
            MathProblemCondition(node.id, node.difficulty)
        is RuleNode.Leaf.TapCounter ->
            TapCounterCondition(node.id, node.targetCount)
        is RuleNode.Leaf.Captcha ->
            CaptchaCondition(node.id, node.length)
        is RuleNode.Leaf.SlideGesture ->
            SlideGestureCondition(node.id)
        is RuleNode.Leaf.QrCode ->
            QrCodeCondition(node.id, node.expectedPayload)
        is RuleNode.Leaf.NfcTag ->
            NfcTagCondition(node.id, node.expectedTagId)
        is RuleNode.Leaf.WifiNetwork ->
            WifiNetworkCondition(node.id, node.expectedBssid, node.expectedSsid)
        is RuleNode.Leaf.BluetoothDevice ->
            BluetoothMacCondition(node.id, node.expectedMac)
        is RuleNode.Leaf.Biometric ->
            BiometricCondition(node.id, node.allowDeviceCredential)
        is RuleNode.Leaf.SmartDeviceActive -> SmartDeviceActiveCondition(
            id = node.id,
            durationMinutes = node.durationMinutes,
            requireSteps = node.requireSteps,
            requireMovementMeters = node.requireMovementMeters,
            requireScreenSeconds = node.requireScreenSeconds,
            requireMotionEvents = node.requireMotionEvents,
            passingSignals = node.passingSignals,
        )
    }
}
