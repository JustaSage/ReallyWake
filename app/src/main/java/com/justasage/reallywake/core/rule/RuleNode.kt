package com.justasage.reallywake.core.rule

import kotlinx.serialization.Serializable

/**
 * Persisted, JSON-serialisable mirror of a [Condition] tree. The UI binds to
 * this; [ConditionFactory] inflates it into runtime [Condition]s when an
 * alarm enters the SUSPENDED state.
 */
@Serializable
sealed interface RuleNode {
    val id: String

    @Serializable
    sealed interface Composite : RuleNode {
        val children: List<RuleNode>

        @Serializable
        data class And(
            override val id: String,
            override val children: List<RuleNode>,
        ) : Composite

        @Serializable
        data class Or(
            override val id: String,
            override val children: List<RuleNode>,
        ) : Composite

        @Serializable
        data class Not(
            override val id: String,
            val child: RuleNode,
        ) : Composite {
            override val children: List<RuleNode> get() = listOf(child)
        }
    }

    @Serializable
    sealed interface Leaf : RuleNode {

        @Serializable
        data class Shake(
            override val id: String,
            val thresholdMps2: Float = 18f,
            val durationMs: Long = 1500,
        ) : Leaf

        @Serializable
        data class GyroBalance(
            override val id: String,
            val holdMs: Long = 3000,
            val targetWidth: Float = 0.18f,
            val targetCenter: Float = 0f,
        ) : Leaf

        @Serializable
        data class Geofence(
            override val id: String,
            val lat: Double,
            val lng: Double,
            val radiusM: Float = 50f,
            val mustEnter: Boolean = true,
        ) : Leaf

        @Serializable
        data class ScreenOn(
            override val id: String,
            val durationMs: Long = 5000,
        ) : Leaf

        @Serializable
        enum class MathDifficulty { EASY, NORMAL, HARD }

        @Serializable
        data class MathProblem(
            override val id: String,
            val difficulty: MathDifficulty = MathDifficulty.NORMAL,
        ) : Leaf

        @Serializable
        data class TapCounter(
            override val id: String,
            val targetCount: Int = 5,
        ) : Leaf

        @Serializable
        data class Captcha(
            override val id: String,
            val length: Int = 5,
        ) : Leaf

        @Serializable
        data class SlideGesture(
            override val id: String,
        ) : Leaf

        @Serializable
        data class QrCode(
            override val id: String,
            val expectedPayload: String = "REALLYWAKE-DISMISS",
        ) : Leaf

        @Serializable
        data class NfcTag(
            override val id: String,
            /** Hex-encoded tag UID, lowercase, no separators (e.g. "04a1b2c3d4e5"). Empty = any tag. */
            val expectedTagId: String = "",
        ) : Leaf

        @Serializable
        data class WifiNetwork(
            override val id: String,
            /** BSSID like "aa:bb:cc:dd:ee:ff". Empty = any connected Wi-Fi. */
            val expectedBssid: String = "",
            /** Optional SSID match instead of BSSID. */
            val expectedSsid: String = "",
        ) : Leaf

        @Serializable
        data class SmartDeviceActive(
            override val id: String,
            /** Detection window in minutes. Activity hides during this period. */
            val durationMinutes: Int = 10,
            /** Step-counter delta required during the window. */
            val requireSteps: Int = 30,
            /** Net displacement required during the window, metres. */
            val requireMovementMeters: Float = 30f,
            /** Cumulative ACTION_SCREEN_ON time required, seconds. */
            val requireScreenSeconds: Int = 60,
            /** Significant accel/gyro jerks (each > 6 m/s²) required. */
            val requireMotionEvents: Int = 8,
            /** Number of signals out of 4 that must pass to satisfy. */
            val passingSignals: Int = 2,
        ) : Leaf

        @Serializable
        data class Biometric(
            override val id: String,
            /** Allow PIN/pattern as a fallback. False = strong biometric only. */
            val allowDeviceCredential: Boolean = true,
        ) : Leaf

        @Serializable
        data class BluetoothDevice(
            override val id: String,
            /** Target device MAC address. Empty = any nearby BLE device (debug only). */
            val expectedMac: String = "",
        ) : Leaf
    }
}
