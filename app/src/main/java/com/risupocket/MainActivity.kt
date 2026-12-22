package com.risupocket

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.risupocket.group.GroupChatEngine
import com.risupocket.importer.CardImporter
import com.risupocket.model.CharacterCard
import com.risupocket.net.ChatLine
import com.risupocket.net.DeepSeekClient
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { RisuPocketApp() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RisuPocketApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("deepseek-chat") }
    var baseUrl by remember { mutableStateOf("https://api.deepseek.com") }
    var input by remember { mutableStateOf("") }
    var speaking by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("导入角色卡后即可开始群聊。") }
    val characters = remember {
        mutableStateListOf(
            CharacterCard("米娅", personality = "温柔、好奇，善于观察"),
            CharacterCard("克里斯", personality = "沉稳、理性，偶尔开玩笑"),
            CharacterCard("希斯", personality = "坚定、嘴硬，但会关心同伴")
        )
    }
    val transcript = remember { mutableStateListOf<ChatLine>() }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val imported = CardImporter.importMany(context.contentResolver, uris)
        if (imported.isNotEmpty()) {
            characters.clear()
            characters.addAll(imported)
            status = "成功导入 " + imported.size + " 张角色卡。"
        } else if (uris.isNotEmpty()) {
            status = "没有识别到可用角色卡。当前仅支持基础 JSON、PNG tEXt 与 CHARX 内 JSON 解析。"
        }
    }

    Scaffold(topBar = { TopAppBar(title = { Text("RisuPocket · v0.3.0") }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = apiKey, onValueChange = { apiKey = it },
                label = { Text("DeepSeek API Key（仅保存在内存）") },
                modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            OutlinedTextField(
                value = model, onValueChange = { model = it },
                label = { Text("模型 ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            OutlinedTextField(
                value = baseUrl, onValueChange = { baseUrl = it },
                label = { Text("API Base URL") }, modifier = Modifier.fillMaxWidth(), singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { importer.launch(arrayOf("*/*")) }, enabled = !busy) {
                    Text("批量导入角色卡")
                }
                Text("群聊成员：" + characters.size)
            }
            Text("发言顺序：" + characters.joinToString(" → ") { it.name })
            Text(status, style = MaterialTheme.typography.bodySmall)
            if (speaking.isNotBlank()) Text("正在生成：$speaking")
            HorizontalDivider()
            LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(transcript) { line ->
                    Text("【" + line.speaker + "】" + line.text, Modifier.padding(vertical = 6.dp))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = input, onValueChange = { input = it },
                    label = { Text("输入消息") }, modifier = Modifier.weight(1f)
                )
                Button(enabled = !busy && input.isNotBlank(), onClick = {
                    val message = input.trim()
                    input = ""
                    busy = true
                    status = "正在按成员顺序生成回复……"
                    val previous = transcript.toList()
                    scope.launch {
                        try {
                            val client = DeepSeekClient(apiKey, model, baseUrl)
                            val engine = GroupChatEngine(client)
                            val results = engine.takeTurn(
                                members = characters.toList(),
                                globalLore = emptyList(),
                                history = previous,
                                userMessage = message,
                                onSpeaking = { name -> speaking = name }
                            )
                            results.forEach { transcript.add(ChatLine(it.character, it.text)) }
                            status = "本轮完成，共生成 " + results.size + " 条角色回复。"
                        } catch (t: Throwable) {
                            status = "请求失败：" + (t.message ?: "未知错误")
                        } finally {
                            speaking = ""
                            busy = false
                        }
                    }
                    transcript.add(ChatLine("玩家", message))
                }) { Text(if (busy) "生成中" else "发送") }
            }
        }
    }
}
