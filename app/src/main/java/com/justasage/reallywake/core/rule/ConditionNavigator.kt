package com.justasage.reallywake.core.rule

import com.justasage.reallywake.core.condition.GyroBalanceCondition
import com.justasage.reallywake.core.condition.MathProblemCondition

/**
 * UI side-channel: leaves that need a foreground task screen ask the host
 * Activity to launch them. The Activity routes to the matching Compose screen.
 */
interface ConditionNavigator {
    fun launchGyroBalance(condition: GyroBalanceCondition)
    fun launchMathProblem(condition: MathProblemCondition)

    object Noop : ConditionNavigator {
        override fun launchGyroBalance(condition: GyroBalanceCondition) = Unit
        override fun launchMathProblem(condition: MathProblemCondition) = Unit
    }
}
