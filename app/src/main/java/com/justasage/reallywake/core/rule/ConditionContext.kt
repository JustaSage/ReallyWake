package com.justasage.reallywake.core.rule

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.hardware.SensorManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.nfc.NfcManager

data class ConditionContext(
    val app: Context,
    val sensorManager: SensorManager,
    val locationManager: LocationManager,
    val wifiManager: WifiManager,
    val bluetoothAdapter: BluetoothAdapter?,
    val nfcAdapter: NfcAdapter?,
    val nav: ConditionNavigator,
) {
    companion object {
        fun from(app: Context, nav: ConditionNavigator): ConditionContext {
            val sensors = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val locations = app.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val wifi = app.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val bt = (app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
            val nfc = (app.getSystemService(Context.NFC_SERVICE) as? NfcManager)?.defaultAdapter
            return ConditionContext(app, sensors, locations, wifi, bt, nfc, nav)
        }
    }
}
