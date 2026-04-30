package com.justasage.reallywake.core.condition

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Wi-Fi BSSID/SSID leaf. Listens to [ConnectivityManager] for Wi-Fi network
 * changes; satisfies the condition when the active network's transport info
 * matches [expectedBssid] (preferred) or [expectedSsid].
 *
 * On API 29+ `ACCESS_FINE_LOCATION` is required for the system to give us the
 * SSID/BSSID; without it both fields come back masked (`<unknown ssid>` /
 * `02:00:00:00:00:00`). The condition fails fast with a clear reason in that
 * case so the UI can route the user to the permission flow.
 */
class WifiNetworkCondition(
    override val id: String,
    val expectedBssid: String,
    val expectedSsid: String,
) : Condition {

    override val displayName: String = when {
        expectedBssid.isNotBlank() -> "Wi-Fi $expectedBssid"
        expectedSsid.isNotBlank() -> "Wi-Fi \"$expectedSsid\""
        else -> "Any Wi-Fi"
    }

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private var cm: ConnectivityManager? = null
    private var callback: ConnectivityManager.NetworkCallback? = null
    private var ctxRef: Context? = null

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        ctxRef = ctx.app
        if (ctx.app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            _state.value = ConditionState.Failed("ACCESS_FINE_LOCATION not granted")
            return
        }
        _state.value = ConditionState.Pending
        cm = ctx.app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        callback = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                evaluate(caps)
            }
            override fun onAvailable(network: Network) {
                cm?.getNetworkCapabilities(network)?.let { evaluate(it) }
            }
        }
        runCatching {
            cm?.registerNetworkCallback(request, callback!!)
            // Also evaluate the active network immediately.
            cm?.activeNetwork?.let { net ->
                cm?.getNetworkCapabilities(net)?.let { evaluate(it) }
            }
        }.onFailure { _state.value = ConditionState.Failed("registerNetworkCallback: ${it.message}") }
    }

    private fun evaluate(caps: NetworkCapabilities) {
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return
        val info = caps.transportInfo as? WifiInfo
            ?: ctxRef?.legacyWifiInfo()
            ?: return
        val bssid = info.bssid?.lowercase() ?: ""
        val ssid = info.ssid?.trim('"') ?: ""
        val matches = when {
            expectedBssid.isNotBlank() -> bssid.equals(expectedBssid, ignoreCase = true)
            expectedSsid.isNotBlank() -> ssid == expectedSsid
            else -> bssid.isNotBlank() && bssid != "02:00:00:00:00:00"
        }
        if (matches) _state.value = ConditionState.Satisfied
    }

    override fun stop() {
        callback?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
        callback = null
        cm = null
        ctxRef = null
    }

    @Suppress("DEPRECATION")
    private fun Context.legacyWifiInfo(): WifiInfo? =
        runCatching {
            (getSystemService(Context.WIFI_SERVICE) as? WifiManager)?.connectionInfo
        }.getOrNull()
}
