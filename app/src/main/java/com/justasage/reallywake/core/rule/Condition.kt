package com.justasage.reallywake.core.rule

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow

interface Condition {
    val id: String
    val displayName: String
    val state: StateFlow<ConditionState>

    fun start(scope: CoroutineScope, ctx: ConditionContext)
    fun stop()
}
