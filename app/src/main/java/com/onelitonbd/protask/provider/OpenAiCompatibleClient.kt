package com.onelitonbd.protask.provider

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/** Minimal OpenAI-compatible HTTP client. Error bodies are sanitized and never include auth headers. */
class OpenAiCompatibleClient {
    fun testConnection(config: ProviderConfig): List<ProviderModel> = request(config, "/models") { connection ->
        val root = JSONObject(readBounded(connection, MAX_RESPONSE_CHARS))
        val data = root.optJSONArray("data") ?: JSONArray()
        buildList {
            for (index in 0 until data.length()) {
                val id = data.optJSONObject(index)?.optString("id")?.takeIf(String::isNotBlank) ?: continue
                add(ProviderModel(id))
            }
        }.sortedBy { it.id }
    }

    suspend fun streamChat(
        config: ProviderConfig,
        messages: List<ChatMessage>,
        onDelta: suspend (String) -> Unit,
    ) {
        val body = JSONObject()
            .put("model", config.modelId)
            .put("stream", true)
            .put("messages", serializeMessages(messages))
        require(config.modelId.isNotBlank()) { "Choose a model ID before sending a prompt." }
        require(messages.size <= 100 && messages.sumOf { it.content.length } <= MAX_PROMPT_CHARS) { "Conversation is too large to send in one request." }
        val connection = open(config, "/chat/completions", "POST").apply {
            setRequestProperty("Accept", "text/event-stream")
            doOutput = true
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            checkResponse(connection)
            var totalOutputChars = 0
            BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val payload = line.removePrefix("data:").trim()
                    if (payload == "[DONE]") break
                    val delta = runCatching {
                        JSONObject(payload).getJSONArray("choices").optJSONObject(0)
                            ?.optJSONObject("delta")?.optString("content").orEmpty()
                    }.getOrDefault("")
                    if (delta.isNotEmpty()) {
                        totalOutputChars += delta.length
                        if (totalOutputChars > MAX_RESPONSE_CHARS) throw IllegalStateException("Provider response exceeded the 2 MB limit.")
                        onDelta(delta)
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun agentTurn(config: ProviderConfig, messages: List<ChatMessage>): AgentTurn {
        require(config.modelId.isNotBlank()) { "Choose a model ID before starting an agent turn." }
        require(messages.size <= 120 && messages.sumOf { it.content.length } <= MAX_PROMPT_CHARS) { "Conversation is too large for an agent turn." }
        val definitions = JSONArray().apply {
            put(tool("list_files", "List files and folders inside the selected project workspace.", "{\"type\":\"object\",\"properties\":{\"path\":{\"type\":\"string\",\"description\":\"Workspace-relative folder path; use empty string for root\"}},\"required\":[\"path\"]}"))
            put(tool("read_file", "Read a UTF-8 text file from the selected project workspace.", "{\"type\":\"object\",\"properties\":{\"path\":{\"type\":\"string\"}},\"required\":[\"path\"]}"))
            put(tool("search_files", "Search bounded text files in the selected project workspace.", "{\"type\":\"object\",\"properties\":{\"query\":{\"type\":\"string\"},\"path\":{\"type\":\"string\"}},\"required\":[\"query\"]}"))
            put(tool("propose_write_file", "Propose a complete replacement for one workspace text file. This only creates a reviewable proposal and never writes without user approval.", "{\"type\":\"object\",\"properties\":{\"path\":{\"type\":\"string\"},\"content\":{\"type\":\"string\"},\"reason\":{\"type\":\"string\"}},\"required\":[\"path\",\"content\",\"reason\"]}"))
        }
        val body = JSONObject()
            .put("model", config.modelId)
            .put("stream", false)
            .put("messages", serializeMessages(messages))
            .put("tools", definitions)
            .put("tool_choice", "auto")
        val connection = open(config, "/chat/completions", "POST").apply { doOutput = true }
        return try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            checkResponse(connection)
            val message = JSONObject(readBounded(connection, MAX_RESPONSE_CHARS)).getJSONArray("choices").getJSONObject(0).getJSONObject("message")
            val calls = message.optJSONArray("tool_calls") ?: JSONArray()
            val parsedCalls = buildList {
                for (index in 0 until calls.length()) {
                    val call = calls.optJSONObject(index) ?: continue
                    val function = call.optJSONObject("function") ?: continue
                    add(AgentToolCall(call.optString("id"), function.optString("name"), function.optString("arguments", "{}")))
                }
            }.take(MAX_TOOL_CALLS)
            AgentTurn(message.optString("content"), parsedCalls)
        } finally {
            connection.disconnect()
        }
    }

    private fun tool(name: String, description: String, parameters: String) = JSONObject()
        .put("type", "function")
        .put("function", JSONObject().put("name", name).put("description", description).put("parameters", JSONObject(parameters)))

    private fun serializeMessages(messages: List<ChatMessage>) = JSONArray().apply {
        messages.forEach { message ->
            val row = JSONObject().put("role", message.role).put("content", message.content)
            message.toolCallId?.let { row.put("tool_call_id", it) }
            message.toolName?.let { row.put("name", it) }
            message.toolCalls?.let { calls ->
                row.put("tool_calls", JSONArray().apply {
                    calls.forEach { call -> put(JSONObject().put("id", call.id).put("type", "function").put("function", JSONObject().put("name", call.name).put("arguments", call.argumentsJson))) }
                })
            }
            put(row)
        }
    }

    private fun <T> request(config: ProviderConfig, suffix: String, block: (HttpURLConnection) -> T): T {
        val connection = open(config, suffix, "GET")
        return try {
            checkResponse(connection)
            block(connection)
        } finally {
            connection.disconnect()
        }
    }

    private fun open(config: ProviderConfig, suffix: String, method: String): HttpURLConnection {
        val normalized = config.baseUrl.trim().trimEnd('/')
        require(normalized.length <= 500) { "Provider URL is too long." }
        val parsed = URL(normalized)
        require(parsed.userInfo == null && parsed.query == null && parsed.ref == null) { "Provider URL cannot contain credentials, query parameters, or fragments." }
        require(parsed.protocol == "https") { "Provider URL must use HTTPS." }
        require(parsed.host.isNotBlank()) { "Enter a valid provider Base URL." }
        require(config.apiKey.isNotBlank()) { "Enter an API key first." }
        return (URL(normalized + suffix).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 15_000
            requestMethod = method
            setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "ProTask-Android")
        }
    }

    private fun readBounded(connection: HttpURLConnection, maxChars: Int): String {
        val output = java.io.ByteArrayOutputStream()
        connection.inputStream.use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (output.size() + count > maxChars * 4) throw IllegalStateException("Provider response exceeded the 2 MB limit.")
                output.write(buffer, 0, count)
            }
        }
        return output.toString(Charsets.UTF_8.name()).also {
            if (it.length > maxChars) throw IllegalStateException("Provider response exceeded the 2 MB limit.")
        }
    }

    private fun checkResponse(connection: HttpURLConnection) {
        val status = connection.responseCode
        if (status in 200..299) return
        // Avoid displaying untrusted provider error bodies: they may echo request data or secrets.
        throw IllegalStateException("Provider returned HTTP $status. Check the endpoint, model, and API key.")
    }

    companion object {
        private const val MAX_PROMPT_CHARS = 1_000_000
        private const val MAX_RESPONSE_CHARS = 2_000_000
        private const val MAX_TOOL_CALLS = 8
    }
}
