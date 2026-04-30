package com.justasage.reallywake.core.rule

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleNodeSerializationTest {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    private inline fun <reified T : RuleNode> roundTrip(node: T): T {
        val text = json.encodeToString(RuleNode.serializer(), node)
        val back = json.decodeFromString(RuleNode.serializer(), text)
        @Suppress("UNCHECKED_CAST")
        return back as T
    }

    @Test fun roundTripEveryLeaf() {
        val leaves: List<RuleNode.Leaf> = listOf(
            RuleNode.Leaf.SlideGesture("s"),
            RuleNode.Leaf.TapCounter("t", 7),
            RuleNode.Leaf.MathProblem("m", RuleNode.Leaf.MathDifficulty.HARD),
            RuleNode.Leaf.Captcha("c", 6),
            RuleNode.Leaf.Shake("sh", 21f, 2000L),
            RuleNode.Leaf.GyroBalance("gb", 4000L, 0.1f, 0.05f),
            RuleNode.Leaf.ScreenOn("so", 30_000L),
            RuleNode.Leaf.Geofence("g", 39.9, 116.4, 75f, false),
            RuleNode.Leaf.QrCode("q", "PAY-1234"),
            RuleNode.Leaf.NfcTag("n", "04a1b2c3"),
            RuleNode.Leaf.WifiNetwork("w", "aa:bb:cc:dd:ee:ff", "home"),
            RuleNode.Leaf.BluetoothDevice("b", "00:11:22:33:44:55"),
            RuleNode.Leaf.Biometric("bm", false),
        )
        leaves.forEach { leaf -> assertEquals(leaf, roundTrip(leaf)) }
    }

    @Test fun roundTripCompositeAndOrNot() {
        val tree: RuleNode = RuleNode.Composite.And(
            id = "root",
            children = listOf(
                RuleNode.Composite.Or(
                    id = "or",
                    children = listOf(
                        RuleNode.Leaf.TapCounter("t", 3),
                        RuleNode.Leaf.Shake("sh", 18f, 1500L),
                    ),
                ),
                RuleNode.Composite.Not(
                    id = "n",
                    child = RuleNode.Leaf.Biometric("bio"),
                ),
            ),
        )
        assertEquals(tree, roundTrip(tree))
    }

    @Test fun unknownKeysIgnored() {
        // Forwards-compat: a future RuleNode field should not crash older clients.
        val malformed = """
            {"type":"com.justasage.reallywake.core.rule.RuleNode.Leaf.TapCounter",
             "id":"x","targetCount":3,"futureField":"hello"}
        """.trimIndent()
        val node = json.decodeFromString(RuleNode.serializer(), malformed)
        assertTrue(node is RuleNode.Leaf.TapCounter)
        assertEquals(3, (node as RuleNode.Leaf.TapCounter).targetCount)
    }

    @Test fun missingDefaultableFieldsUseDefaults() {
        val minimal = """
            {"type":"com.justasage.reallywake.core.rule.RuleNode.Leaf.Captcha","id":"c"}
        """.trimIndent()
        val node = json.decodeFromString(RuleNode.serializer(), minimal) as RuleNode.Leaf.Captcha
        // Default in RuleNode.kt is length=5.
        assertEquals(5, node.length)
    }
}
