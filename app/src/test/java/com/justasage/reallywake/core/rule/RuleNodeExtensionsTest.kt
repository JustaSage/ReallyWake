package com.justasage.reallywake.core.rule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RuleNodeExtensionsTest {

    private val tap = RuleNode.Leaf.TapCounter(id = "tap", targetCount = 3)
    private val shake = RuleNode.Leaf.Shake(id = "shake")
    private val tree = RuleNode.Composite.And(
        id = "root",
        children = listOf(tap, RuleNode.Composite.Not(id = "n", child = shake)),
    )

    @Test fun replaceNode_targetIsRoot_returnsReplacement() {
        val replacement = RuleNode.Leaf.SlideGesture("slide")
        val out = tree.replaceNode("root", replacement)
        assertEquals(replacement, out)
    }

    @Test fun replaceNode_nestedLeaf_returnsCopyWithNewLeaf() {
        val updated = RuleNode.Leaf.TapCounter(id = "tap", targetCount = 9)
        val out = tree.replaceNode("tap", updated) as RuleNode.Composite.And
        val newTap = out.children.first { it.id == "tap" } as RuleNode.Leaf.TapCounter
        assertEquals(9, newTap.targetCount)
    }

    @Test fun replaceNode_inUnaryNot_replacesInsideNot() {
        val newShake = RuleNode.Leaf.Shake(id = "shake", thresholdMps2 = 25f)
        val out = tree.replaceNode("shake", newShake) as RuleNode.Composite.And
        val notNode = out.children.last() as RuleNode.Composite.Not
        assertEquals(25f, (notNode.child as RuleNode.Leaf.Shake).thresholdMps2)
    }

    @Test fun removeNode_targetIsRoot_returnsNull() {
        assertNull(tree.removeNode("root"))
    }

    @Test fun removeNode_leafInsideAnd_dropsIt() {
        val out = tree.removeNode("tap") as RuleNode.Composite.And
        assertEquals(1, out.children.size)
        assertEquals("n", out.children.single().id)
    }

    @Test fun removeNode_childOfNot_collapsesNotToNothing() {
        // Removing the only child of a NOT must remove the NOT itself.
        val out = tree.removeNode("shake") as RuleNode.Composite.And
        assertEquals(
            "NOT with no child should be removed from the parent",
            1,
            out.children.size,
        )
        assertEquals("tap", out.children.single().id)
    }

    @Test fun addChildAt_targetComposite_appendsChild() {
        val newLeaf = RuleNode.Leaf.SlideGesture("slide")
        val out = tree.addChildAt("root", newLeaf) as RuleNode.Composite.And
        assertEquals(3, out.children.size)
        assertEquals("slide", out.children.last().id)
    }

    @Test fun addChildAt_unknownTarget_returnsTreeUnchanged() {
        val unchanged = tree.addChildAt("ghost", RuleNode.Leaf.SlideGesture("s"))
        assertEquals(tree, unchanged)
    }

    @Test fun toggleOp_swapsAndOr_keepsId() {
        val and = RuleNode.Composite.And("x", emptyList())
        val or = and.toggleOp() as RuleNode.Composite.Or
        assertEquals("x", or.id)
        val backToAnd = or.toggleOp() as RuleNode.Composite.And
        assertEquals("x", backToAnd.id)
    }

    @Test fun toggleOp_onNot_isIdentity() {
        val not = RuleNode.Composite.Not("n", RuleNode.Leaf.SlideGesture("s"))
        assertEquals(not, not.toggleOp())
    }

    @Test fun newUuid_unique() {
        val a = newUuid(); val b = newUuid()
        assertNotNull(a)
        assertEquals(36, a.length)
        org.junit.Assert.assertNotEquals(a, b)
    }
}
