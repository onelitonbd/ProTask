package com.onelitonbd.protask.workspace

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import com.onelitonbd.protask.provider.AgentToolCall
import com.onelitonbd.protask.provider.ChatMessage
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

/** Atomically persisted local chat/task history. Provider secrets are intentionally excluded. */
data class StoredConversation(
    val id: String,
    val projectId: String,
    val title: String,
    val updatedAtEpochMs: Long,
    val messages: List<ChatMessage>,
)

class ConversationStore(context: Context) {
    private val atomicFile = AtomicFile(File(context.applicationContext.filesDir, "protask-history-v1.json"))
    private var cached = loadFromDisk()

    @Synchronized
    fun conversations(projectId: String): List<StoredConversation> =
        cached.conversations.filter { it.projectId == projectId }.sortedByDescending { it.updatedAtEpochMs }

    @Synchronized
    fun messages(conversationId: String): List<ChatMessage> =
        cached.conversations.firstOrNull { it.id == conversationId }?.messages.orEmpty()

    @Synchronized
    fun save(conversation: StoredConversation) {
        require(conversation.title.length <= 120 && conversation.messages.size <= MAX_MESSAGES)
        require(conversation.messages.sumOf { it.content.length } <= MAX_TOTAL_TEXT_CHARS)
        val rows = cached.conversations.filterNot { it.id == conversation.id } + conversation
        require(rows.size <= MAX_CONVERSATIONS) { "Conversation limit reached. Export history before creating more." }
        persist(cached.copy(conversations = rows))
    }

    @Synchronized
    fun delete(conversationId: String) = persist(cached.copy(conversations = cached.conversations.filterNot { it.id == conversationId }))

    @Synchronized
    fun projectInstructions(projectId: String): String = cached.instructions[projectId].orEmpty()

    @Synchronized
    fun saveProjectInstructions(projectId: String, instructions: String) {
        require(instructions.length <= MAX_INSTRUCTIONS_CHARS)
        val updated = cached.instructions.toMutableMap().apply {
            if (instructions.isBlank()) remove(projectId) else put(projectId, instructions)
        }
        persist(cached.copy(instructions = updated))
    }

    @Synchronized
    fun exportJson(): String = encode(cached).toString()

    @Synchronized
    fun importJson(json: String, merge: Boolean = true) {
        require(json.length <= MAX_BACKUP_CHARS) { "Backup file exceeds 10 MB." }
        val imported = decode(JSONObject(json))
        val combined = if (!merge) imported else {
            val byId = (cached.conversations + imported.conversations).associateBy { it.id }
            Snapshot(byId.values.toList().takeLast(MAX_CONVERSATIONS), cached.instructions + imported.instructions)
        }
        persist(combined)
    }

    private fun persist(snapshot: Snapshot) {
        val bytes = encode(snapshot).toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BACKUP_CHARS) { "Local history reached the 10 MB limit. Export and prune conversations." }
        var stream: FileOutputStream? = null
        try {
            val output = atomicFile.startWrite()
            stream = output
            output.write(bytes)
            atomicFile.finishWrite(output)
            stream = null
            cached = snapshot
        } catch (error: Exception) {
            stream?.let { atomicFile.failWrite(it) }
            throw error
        }
    }

    private fun loadFromDisk(): Snapshot = runCatching {
        val bytes = atomicFile.openRead().use { input -> input.readBytes() }
        require(bytes.size <= MAX_BACKUP_CHARS)
        decode(JSONObject(String(bytes, Charsets.UTF_8)))
    }.getOrDefault(Snapshot())

    private fun encode(snapshot: Snapshot): JSONObject {
        val conversationRows = JSONArray()
        snapshot.conversations.forEach { conversation ->
            val messageRows = JSONArray()
            conversation.messages.forEach { message ->
                val calls = JSONArray()
                message.toolCalls.orEmpty().forEach { call ->
                    calls.put(JSONObject().put("id", call.id).put("name", call.name).put("argumentsJson", call.argumentsJson))
                }
                messageRows.put(JSONObject()
                    .put("role", message.role)
                    .put("content", message.content)
                    .put("toolCallId", message.toolCallId)
                    .put("toolName", message.toolName)
                    .put("toolCalls", calls))
            }
            conversationRows.put(JSONObject()
                .put("id", conversation.id)
                .put("projectId", conversation.projectId)
                .put("title", conversation.title)
                .put("updatedAtEpochMs", conversation.updatedAtEpochMs)
                .put("messages", messageRows))
        }
        val instructions = JSONObject()
        snapshot.instructions.forEach { (id, value) -> instructions.put(id, value) }
        return JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("conversations", conversationRows)
            .put("projectInstructions", instructions)
    }

    private fun decode(root: JSONObject): Snapshot {
        require(root.optInt("schemaVersion") == SCHEMA_VERSION) { "Unsupported ProTask backup version." }
        val rows = root.optJSONArray("conversations") ?: JSONArray()
        val conversations = buildList {
            for (index in 0 until minOf(rows.length(), MAX_CONVERSATIONS)) {
                val row = rows.optJSONObject(index) ?: continue
                val messages = row.optJSONArray("messages") ?: JSONArray()
                val parsedMessages = buildList {
                    for (messageIndex in 0 until minOf(messages.length(), MAX_MESSAGES)) {
                        val message = messages.optJSONObject(messageIndex) ?: continue
                        val callsJson = message.optJSONArray("toolCalls") ?: JSONArray()
                        val calls = buildList {
                            for (callIndex in 0 until callsJson.length()) {
                                val call = callsJson.optJSONObject(callIndex) ?: continue
                                add(AgentToolCall(call.optString("id"), call.optString("name"), call.optString("argumentsJson", "{}")))
                            }
                        }
                        add(ChatMessage(message.optString("role", "user"), message.optString("content"), message.optString("toolCallId").takeIf(String::isNotEmpty), message.optString("toolName").takeIf(String::isNotEmpty), calls.takeIf { it.isNotEmpty() }))
                    }
                }
                val id = row.optString("id").ifBlank { UUID.randomUUID().toString() }
                val projectId = row.optString("projectId").takeIf(String::isNotBlank) ?: continue
                add(StoredConversation(id, projectId, row.optString("title", "Conversation").take(120), row.optLong("updatedAtEpochMs"), parsedMessages))
            }
        }
        val rawInstructions = root.optJSONObject("projectInstructions") ?: JSONObject()
        val instructions = buildMap {
            val keys = rawInstructions.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = rawInstructions.optString(key).take(MAX_INSTRUCTIONS_CHARS)
                if (key.isNotBlank() && value.isNotBlank()) put(key, value)
            }
        }
        return Snapshot(conversations, instructions)
    }

    private data class Snapshot(
        val conversations: List<StoredConversation> = emptyList(),
        val instructions: Map<String, String> = emptyMap(),
    )

    companion object {
        private const val SCHEMA_VERSION = 1
        private const val MAX_MESSAGES = 2_000
        private const val MAX_CONVERSATIONS = 200
        private const val MAX_TOTAL_TEXT_CHARS = 2_000_000
        private const val MAX_INSTRUCTIONS_CHARS = 20_000
        private const val MAX_BACKUP_CHARS = 10 * 1024 * 1024
    }
}
