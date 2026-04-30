package com.justasage.reallywake.core.rule

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

fun interface LogicOp {
    fun apply(children: List<ConditionState>): ConditionState
}

object LogicOps {
    val And = LogicOp { children ->
        when {
            children.any { it is ConditionState.Failed } ->
                ConditionState.Failed(
                    "AND: " +
                        (children.first { it is ConditionState.Failed } as ConditionState.Failed).reason
                )
            children.all { it is ConditionState.Satisfied } -> ConditionState.Satisfied
            else -> ConditionState.Pending
        }
    }

    val Or = LogicOp { children ->
        when {
            children.any { it is ConditionState.Satisfied } -> ConditionState.Satisfied
            children.all { it is ConditionState.Failed } ->
                ConditionState.Failed("OR: all branches failed")
            else -> ConditionState.Pending
        }
    }
}

class CompositeCondition(
    override val id: String,
    override val displayName: String,
    val op: LogicOp,
    val children: List<Condition>,
) : Condition {

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()
    private var job: Job? = null

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        if (job?.isActive == true) return
        if (children.isEmpty()) {
            _state.value = ConditionState.Failed("Composite has no children")
            return
        }
        children.forEach { it.start(scope, ctx) }
        job = scope.launch {
            combine(children.map { it.state }) { it.toList() }
                .map { op.apply(it) }
                .distinctUntilChanged()
                .collect { newState ->
                    _state.value = newState
                    if (newState is ConditionState.Satisfied || newState is ConditionState.Failed) {
                        children.forEach { it.stop() }
                    }
                }
        }
    }

    override fun stop() {
        job?.cancel(); job = null
        children.forEach { it.stop() }
    }
}

class NotCondition(
    override val id: String,
    val child: Condition,
) : Condition {
    override val displayName = "NOT(${child.displayName})"
    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()
    private var job: Job? = null

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        if (job?.isActive == true) return
        child.start(scope, ctx)
        job = scope.launch {
            child.state.collect { s ->
                _state.value = when (s) {
                    is ConditionState.Satisfied -> ConditionState.Failed("NOT child became Satisfied")
                    is ConditionState.Failed -> ConditionState.Satisfied
                    ConditionState.Pending,
                    ConditionState.Idle -> ConditionState.Pending
                }
            }
        }
    }

    override fun stop() {
        job?.cancel(); job = null
        child.stop()
    }
}
