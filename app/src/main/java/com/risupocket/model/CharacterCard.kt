package com.risupocket.model

import org.json.JSONArray
import org.json.JSONObject

data class LoreEntry(
    val keys: List<String>,
    val content: String,
    val enabled: Boolean = true,
    val caseSensitive: Boolean = false
)

data class CharacterCard(
    val name: String,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val firstMessage: String = "",
    val exampleDialogue: String = "",
    val systemPrompt: String = "",
    val loreEntries: List<LoreEntry> = emptyList()
) {
    fun toPrompt(): String = buildString {
        appendLine("你正在扮演角色：$name")
        if (description.isNotBlank()) appendLine("角色描述：$description")
        if (personality.isNotBlank()) appendLine("性格：$personality")
        if (scenario.isNotBlank()) appendLine("场景：$scenario")
        if (systemPrompt.isNotBlank()) appendLine(systemPrompt)
        appendLine("保持角色独立人格，不替玩家作决定，也不要代替其他角色发言。")
    }

    companion object {
        fun fromJson(text: String): CharacterCard {
            val root = JSONObject(text)
            val data = root.optJSONObject("data") ?: root
            fun field(vararg names: String): String {
                for (key in names) {
                    val value = data.optString(key, "")
                    if (value.isNotBlank() && value != "null") return value
                }
                return ""
            }
            return CharacterCard(
                name = field("name").ifBlank { "未命名角色" },
                description = field("description", "desc"),
                personality = field("personality"),
                scenario = field("scenario"),
                firstMessage = field("first_mes", "firstMessage"),
                exampleDialogue = field("mes_example", "exampleDialogue"),
                systemPrompt = field("system_prompt", "systemPrompt")
            )
        }
    }
}

/** Basic literal-key matching only; advanced RisuAI scan modes and regex are not yet supported. */
object LorebookEngine {
    fun activate(entries: List<LoreEntry>, text: String): List<String> =
        entries.filter { entry ->
            entry.enabled && entry.keys.any { key ->
                key.isNotBlank() && if (entry.caseSensitive) text.contains(key) else text.contains(key, true)
            }
        }.map { it.content }.filter { it.isNotBlank() }
}
