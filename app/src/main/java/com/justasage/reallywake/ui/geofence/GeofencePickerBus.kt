package com.justasage.reallywake.ui.geofence

import com.justasage.reallywake.ui.alarmedit.AlarmEditorViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Carries the picker's "Save" payload back to the editor across a nav round
 * trip. We can't use a SharedFlow with replay=0 here: while the picker is on
 * top, the editor is removed from composition, so any emit() lands with no
 * collector and is dropped. StateFlow holds the latest payload so the editor
 * picks it up the moment its LaunchedEffect re-subscribes after popBackStack.
 *
 * The collector is responsible for calling [consume] once it has applied the
 * request so a re-composition does not re-apply it.
 */
data class GeofenceRequest(
    val leafId: String,
    val section: AlarmEditorViewModel.RuleSection,
    val lat: Double,
    val lng: Double,
    val radiusM: Float,
    val mustEnter: Boolean,
)

object GeofencePickerBus {
    private val _pending = MutableStateFlow<GeofenceRequest?>(null)
    val pending = _pending.asStateFlow()
    fun submit(req: GeofenceRequest) { _pending.value = req }
    fun consume() { _pending.value = null }
}
