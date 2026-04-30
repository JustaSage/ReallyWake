package com.justasage.reallywake.core.condition

import android.Manifest
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.pm.PackageManager
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Bluetooth-MAC leaf. Starts a low-energy scan when entered; satisfies as soon
 * as the configured MAC appears in the scan results. An empty MAC triggers on
 * the first result of any kind (only useful for debugging — keep it out of
 * the user-facing catalog).
 *
 * Requires `BLUETOOTH_SCAN` (and on API 31+ `BLUETOOTH_CONNECT` if the user
 * picks a paired device through the editor). The condition fails-fast with a
 * clear reason if any prerequisite is missing.
 */
class BluetoothMacCondition(
    override val id: String,
    val expectedMac: String,
) : Condition {

    override val displayName = if (expectedMac.isBlank()) "Any nearby BLE" else "BLE $expectedMac"

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private var scanner: android.bluetooth.le.BluetoothLeScanner? = null
    private var callback: ScanCallback? = null

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        if (ctx.bluetoothAdapter == null) {
            _state.value = ConditionState.Failed("Device has no Bluetooth")
            return
        }
        if (!ctx.bluetoothAdapter.isEnabled) {
            _state.value = ConditionState.Failed("Bluetooth is off")
            return
        }
        if (ctx.app.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _state.value = ConditionState.Failed("BLUETOOTH_SCAN not granted")
            return
        }

        scanner = ctx.bluetoothAdapter.bluetoothLeScanner ?: run {
            _state.value = ConditionState.Failed("BLE scanner unavailable")
            return
        }

        _state.value = ConditionState.Pending
        val filters = if (expectedMac.isNotBlank()) {
            listOf(ScanFilter.Builder().setDeviceAddress(expectedMac.uppercase()).build())
        } else {
            emptyList()
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val mac = result.device?.address ?: return
                if (expectedMac.isBlank() || mac.equals(expectedMac, ignoreCase = true)) {
                    _state.value = ConditionState.Satisfied
                    runCatching { scanner?.stopScan(this) }
                }
            }
            override fun onScanFailed(errorCode: Int) {
                _state.value = ConditionState.Failed("BLE scan failed: $errorCode")
            }
        }
        runCatching { scanner?.startScan(filters, settings, callback) }
            .onFailure { _state.value = ConditionState.Failed("startScan: ${it.message}") }
    }

    override fun stop() {
        callback?.let { runCatching { scanner?.stopScan(it) } }
        callback = null
        scanner = null
    }
}
