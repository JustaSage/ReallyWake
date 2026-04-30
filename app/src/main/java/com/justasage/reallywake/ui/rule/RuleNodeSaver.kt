package com.justasage.reallywake.ui.rule

import androidx.compose.runtime.saveable.Saver
import com.justasage.reallywake.core.rule.RuleNode
import kotlinx.serialization.json.Json

private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

val RuleNodeSaver: Saver<RuleNode, String> = Saver(
    save = { value -> json.encodeToString(RuleNode.serializer(), value) },
    restore = { encoded -> json.decodeFromString(RuleNode.serializer(), encoded) },
)
