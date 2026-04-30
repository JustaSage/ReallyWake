package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import com.justasage.reallywake.service.GeofenceForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * Native geofence — uses [android.location.LocationManager] only; never
 * touches Google Play Services. The heavy lifting lives in
 * [GeofenceForegroundService] so the watch keeps running when the screen is
 * off, and a process-local [kotlinx.coroutines.flow.SharedFlow] carries the
 * trigger event back to this condition.
 */
class GeofenceCondition(
    override val id: String,
    val lat: Double,
    val lng: Double,
    val radiusM: Float,
    val mustEnter: Boolean,
) : Condition {

    override val displayName = (if (mustEnter) "Reach " else "Leave ") +
        "%.4f, %.4f ±%.0fm".format(lat, lng, radiusM)

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private var job: Job? = null
    private var ctxRef: ConditionContext? = null

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        if (job?.isActive == true) return
        ctxRef = ctx
        _state.value = ConditionState.Pending
        GeofenceForegroundService.start(ctx.app, id, lat, lng, radiusM, mustEnter)
        job = scope.launch {
            GeofenceForegroundService.events
                .filter { it.ruleId == id }
                .collect { e ->
                    _state.value = when {
                        e.triggered -> ConditionState.Satisfied
                        e.reason != null -> ConditionState.Failed(e.reason)
                        else -> ConditionState.Pending
                    }
                }
        }
    }

    override fun stop() {
        job?.cancel(); job = null
        ctxRef?.app?.let { GeofenceForegroundService.stop(it) }
        ctxRef = null
    }
}
