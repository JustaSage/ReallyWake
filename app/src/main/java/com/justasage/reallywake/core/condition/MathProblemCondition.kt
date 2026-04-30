package com.justasage.reallywake.core.condition

import com.justasage.reallywake.core.rule.Condition
import com.justasage.reallywake.core.rule.ConditionContext
import com.justasage.reallywake.core.rule.ConditionState
import com.justasage.reallywake.core.rule.RuleNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

/**
 * Single multiplication problem keyed by [difficulty]. The problem is
 * generated once on [start] and frozen so rotation through the ViewModel
 * doesn't shuffle it. UI calls [submit] with the user's typed answer; correct
 * answers flip the condition to [ConditionState.Satisfied].
 *
 * Difficulty bands:
 *  - EASY:    1-digit × 1-digit  (e.g. 7 × 8)
 *  - NORMAL:  2-digit × 1-digit  (e.g. 23 × 7)
 *  - HARD:    2-digit × 2-digit  (e.g. 23 × 47)
 */
class MathProblemCondition(
    override val id: String,
    val difficulty: RuleNode.Leaf.MathDifficulty,
) : Condition {

    override val displayName = "Math (${difficulty.name.lowercase()})"

    private val _state = MutableStateFlow<ConditionState>(ConditionState.Idle)
    override val state: StateFlow<ConditionState> = _state.asStateFlow()

    private val _problem = MutableStateFlow(generate(difficulty))
    val problem: StateFlow<Problem> = _problem.asStateFlow()

    private val _lastAttemptWrong = MutableStateFlow(false)
    val lastAttemptWrong: StateFlow<Boolean> = _lastAttemptWrong.asStateFlow()

    data class Problem(val a: Int, val b: Int) {
        val answer: Int get() = a * b
    }

    override fun start(scope: CoroutineScope, ctx: ConditionContext) {
        _state.value = ConditionState.Pending
    }

    /** Returns true when the answer is correct. */
    fun submit(answer: Int): Boolean {
        val correct = answer == _problem.value.answer
        if (correct) {
            _lastAttemptWrong.value = false
            _state.value = ConditionState.Satisfied
        } else {
            _lastAttemptWrong.value = true
            _problem.value = generate(difficulty)
        }
        return correct
    }

    fun clearError() {
        _lastAttemptWrong.value = false
    }

    override fun stop() = Unit

    private fun generate(d: RuleNode.Leaf.MathDifficulty): Problem = when (d) {
        RuleNode.Leaf.MathDifficulty.EASY ->
            Problem(Random.nextInt(2, 10), Random.nextInt(2, 10))
        RuleNode.Leaf.MathDifficulty.NORMAL ->
            Problem(Random.nextInt(11, 100), Random.nextInt(2, 10))
        RuleNode.Leaf.MathDifficulty.HARD ->
            Problem(Random.nextInt(11, 100), Random.nextInt(11, 100))
    }
}
