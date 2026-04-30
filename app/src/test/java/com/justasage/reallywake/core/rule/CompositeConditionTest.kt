package com.justasage.reallywake.core.rule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-function tests over [LogicOps]. The runtime [CompositeCondition] just
 * `combine()`s child flows and applies the same op, so getting the strategy
 * right here is what matters; runtime wiring is exercised on-device.
 */
class CompositeConditionTest {

    private val pending = ConditionState.Pending
    private val sat = ConditionState.Satisfied
    private fun fail(reason: String = "x") = ConditionState.Failed(reason)

    @Test fun and_allSatisfied_isSatisfied() {
        assertEquals(sat, LogicOps.And.apply(listOf(sat, sat)))
    }

    @Test fun and_anyFailed_isFailed() {
        val out = LogicOps.And.apply(listOf(sat, fail(), pending))
        assertTrue(out is ConditionState.Failed)
    }

    @Test fun and_anyPendingNoFailure_isPending() {
        assertEquals(pending, LogicOps.And.apply(listOf(sat, pending)))
    }

    @Test fun and_emptyList_isSatisfied() {
        // Vacuous truth.
        assertEquals(sat, LogicOps.And.apply(emptyList()))
    }

    @Test fun or_anySatisfied_isSatisfied() {
        assertEquals(sat, LogicOps.Or.apply(listOf(fail(), sat, pending)))
    }

    @Test fun or_allFailed_isFailed() {
        val out = LogicOps.Or.apply(listOf(fail(), fail()))
        assertTrue(out is ConditionState.Failed)
    }

    @Test fun or_someFailedSomePending_isPending() {
        assertEquals(pending, LogicOps.Or.apply(listOf(fail(), pending)))
    }

    @Test fun or_emptyList_isFailedNotPending() {
        // Empty OR is the identity for false; must NOT remain Pending forever.
        val out = LogicOps.Or.apply(emptyList())
        assertTrue(
            "empty OR must be terminal so the host can recover, was $out",
            out !is ConditionState.Pending,
        )
    }
}
