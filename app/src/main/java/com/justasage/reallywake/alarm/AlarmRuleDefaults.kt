package com.justasage.reallywake.alarm

import com.justasage.reallywake.core.rule.RuleNode
import com.justasage.reallywake.core.rule.newUuid

object AlarmRuleDefaults {

    fun emptyRule(): RuleNode = RuleNode.Composite.And(
        id = newUuid(),
        children = emptyList(),
    )

    /** Cheap suspend rule: a single slide gesture. */
    fun slideOnly(): RuleNode = RuleNode.Composite.And(
        id = newUuid(),
        children = listOf(RuleNode.Leaf.SlideGesture(newUuid())),
    )

    /** "TapCounter(5) AND Math(NORMAL)" — used by the test alarm and as a sane default. */
    fun testRule(): RuleNode = RuleNode.Composite.And(
        id = newUuid(),
        children = listOf(
            RuleNode.Leaf.TapCounter(id = newUuid(), targetCount = 5),
            RuleNode.Leaf.MathProblem(
                id = newUuid(),
                difficulty = RuleNode.Leaf.MathDifficulty.NORMAL,
            ),
        ),
    )
}
