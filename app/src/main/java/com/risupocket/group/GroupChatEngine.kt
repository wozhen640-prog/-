package com.risupocket.group

import com.risupocket.model.CharacterCard
import com.risupocket.model.LoreEntry
import com.risupocket.model.LorebookEngine
import com.risupocket.net.ChatLine
import com.risupocket.net.DeepSeekClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class GroupReply(val character: String, val text: String)

class GroupChatEngine(private val client: DeepSeekClient) {
    /** Mode A: every member gets one independent generation in configured order. */
    suspend fun takeTurn(
        members: List<CharacterCard>,
        globalLore: List<LoreEntry>,
        history: List<ChatLine>,
        userMessage: String,
        onSpeaking: (String) -> Unit
    ): List<GroupReply> = withContext(Dispatchers.IO) {
        val sharedHistory = history.toMutableList()
        sharedHistory += ChatLine("玩家", userMessage)
        val replies = mutableListOf<GroupReply>()

        members.forEach { character ->
            withContext(Dispatchers.Main) { onSpeaking(character.name) }
            val activated = LorebookEngine.activate(globalLore + character.loreEntries, userMessage)
            val prompt = buildString {
                append(character.toPrompt())
                if (activated.isNotEmpty()) {
                    appendLine()
                    appendLine("本轮触发的世界书：")
                    activated.forEach { appendLine(it) }
                }
                appendLine()
                append("群聊规则：你是 " + character.name +
                    "。请以自己的立场自然参与本轮对话，不替其他角色发言。")
            }
            val answer = client.reply(prompt, sharedHistory)
            val safeAnswer = answer.ifBlank { "（暂时没有回应。）" }
            replies += GroupReply(character.name, safeAnswer)
            sharedHistory += ChatLine(character.name, safeAnswer)
        }
        replies
    }
}
