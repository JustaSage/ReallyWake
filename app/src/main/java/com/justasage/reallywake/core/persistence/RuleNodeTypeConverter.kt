package com.justasage.reallywake.core.persistence

import com.justasage.reallywake.core.rule.RuleNode
import kotlinx.serialization.json.Json

/**
 * JSON round-trip for the polymorphic [RuleNode] tree. Used by the
 * file-backed DAO today and ready to serve as a Room `@TypeConverter` body
 * once KSP-2 / AGP 9 alignment lands — the methods already match the Room
 * `@TypeConverter` shape (`String? ↔ RuleNode?`).
 */
object RuleNodeJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }
}

class RuleNodeTypeConverter {

    fun ruleToJson(rule: RuleNode?): String? =
        rule?.let { RuleNodeJson.instance.encodeToString(RuleNode.serializer(), it) }

    fun jsonToRule(json: String?): RuleNode? =
        json?.let { RuleNodeJson.instance.decodeFromString(RuleNode.serializer(), it) }
}
