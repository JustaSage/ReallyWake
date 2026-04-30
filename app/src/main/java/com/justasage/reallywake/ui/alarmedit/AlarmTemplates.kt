package com.justasage.reallywake.ui.alarmedit

import com.justasage.reallywake.R
import com.justasage.reallywake.core.rule.RuleNode
import com.justasage.reallywake.core.rule.newUuid

/**
 * Bundled rule presets shown in the editor's "Use template" sheet. Each
 * template returns a fresh tree (new UUIDs) so multiple alarms can share a
 * preset without sharing nodes.
 */
data class AlarmTemplate(
    val nameRes: Int,
    val descRes: Int,
    val build: () -> Pair<RuleNode, RuleNode>, // suspendRule, dismissRule
) {
    companion object {
        val all: List<AlarmTemplate> = listOf(
            AlarmTemplate(
                nameRes = R.string.template_lite_name,
                descRes = R.string.template_lite_desc,
                build = {
                    RuleNode.Composite.And(newUuid(), listOf(RuleNode.Leaf.SlideGesture(newUuid()))) to
                        RuleNode.Composite.And(newUuid(), listOf(
                            RuleNode.Leaf.TapCounter(newUuid(), targetCount = 5),
                        ))
                },
            ),
            AlarmTemplate(
                nameRes = R.string.template_normal_name,
                descRes = R.string.template_normal_desc,
                build = {
                    RuleNode.Composite.And(newUuid(), listOf(RuleNode.Leaf.SlideGesture(newUuid()))) to
                        RuleNode.Composite.And(newUuid(), listOf(
                            RuleNode.Leaf.TapCounter(newUuid(), targetCount = 5),
                            RuleNode.Leaf.MathProblem(newUuid(), RuleNode.Leaf.MathDifficulty.NORMAL),
                        ))
                },
            ),
            AlarmTemplate(
                nameRes = R.string.template_hard_name,
                descRes = R.string.template_hard_desc,
                build = {
                    RuleNode.Composite.And(newUuid(), listOf(RuleNode.Leaf.SlideGesture(newUuid()))) to
                        RuleNode.Composite.And(newUuid(), listOf(
                            RuleNode.Leaf.MathProblem(newUuid(), RuleNode.Leaf.MathDifficulty.HARD),
                            RuleNode.Leaf.Captcha(newUuid(), length = 6),
                        ))
                },
            ),
        )
    }
}
