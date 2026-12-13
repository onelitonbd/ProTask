package com.onelitonbd.protask.provider

/** OpenAI-compatible provider settings; credentials are encrypted separately from metadata. */
data class ProviderConfig(
    val id: String = "default",
    val label: String = "My provider",
    val baseUrl: String,
    val apiKey: String,
    val modelId: String,
    val protocol: ProviderProtocol = ProviderProtocol.OPENAI_CHAT_COMPLETIONS,
)

enum class ProviderProtocol { OPENAI_CHAT_COMPLETIONS }

data class ChatMessage(
    val role: String,
    val content: String,
    val toolCallId: String? = null,
    val toolName: String? = null,
    val toolCalls: List<AgentToolCall>? = null,
)

data class AgentToolCall(val id: String, val name: String, val argumentsJson: String)
data class ProviderModel(val id: String, val displayName: String = id)
data class AgentTurn(val assistantText: String, val toolCalls: List<AgentToolCall>)
