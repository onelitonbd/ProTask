package com.onelitonbd.protask.workspace

import org.json.JSONObject
import java.io.FileNotFoundException

sealed interface WorkspaceToolResult {
    data class Output(val text: String) : WorkspaceToolResult
    data class ProposedEdit(val edit: PendingWorkspaceEdit) : WorkspaceToolResult
}

data class PendingWorkspaceEdit(
    val toolCallId: String,
    val path: String,
    val reason: String,
    val originalContent: String?,
    val proposedContent: String,
)

/** Strictly bounded model tools. Writes are returned as proposals and never applied here. */
class WorkspaceAgentTools(private val bridge: WorkspaceBridge) {
    fun execute(toolCallId: String, name: String, argumentsJson: String): WorkspaceToolResult {
        require(argumentsJson.length <= MAX_ARGUMENT_CHARS) { "Tool arguments exceeded the size limit." }
        val args = JSONObject(argumentsJson)
        return when (name) {
            "list_files" -> WorkspaceToolResult.Output(listFiles(args.optString("path", "")))
            "read_file" -> WorkspaceToolResult.Output(readFile(args.getString("path")))
            "search_files" -> WorkspaceToolResult.Output(search(args.getString("query"), args.optString("path", "")))
            "propose_write_file" -> propose(toolCallId, args)
            else -> throw IllegalArgumentException("Unknown workspace tool.")
        }
    }

    private fun listFiles(path: String): String {
        val entries = bridge.list(path).filterNot { it.name.startsWith(".protask-") }.take(MAX_LIST_ENTRIES)
        return if (entries.isEmpty()) "No files found." else entries.joinToString("\n") {
            "${if (it.isDirectory) "DIR " else "FILE"} ${it.name}${it.sizeBytes?.let { size -> " ($size bytes)" } ?: ""}"
        }
    }

    private fun readFile(path: String): String {
        val normalized = WorkspacePathPolicy.normalize(path)
        require(normalized.isNotEmpty()) { "A file path is required." }
        return bridge.readText(normalized).also {
            require(it.length <= MAX_FILE_CHARS) { "File is too large for agent reading (limit: 256 KB)." }
        }
    }

    private fun search(query: String, startPath: String): String {
        require(query.isNotBlank() && query.length <= 200) { "Enter a search phrase up to 200 characters." }
        val normalizedStart = WorkspacePathPolicy.normalize(startPath)
        val matches = mutableListOf<String>()
        val queue = ArrayDeque<String>().apply { add(normalizedStart) }
        var filesVisited = 0
        var bytesRead = 0L
        while (queue.isNotEmpty() && filesVisited < MAX_SEARCH_FILES && bytesRead < MAX_SEARCH_BYTES && matches.size < MAX_SEARCH_MATCHES) {
            val dir = queue.removeFirst()
            val entries = runCatching { bridge.list(dir) }.getOrDefault(emptyList())
            entries.forEach { entry ->
                if (entry.name.startsWith(".") || entry.name in SKIPPED_DIRECTORIES) return@forEach
                val path = listOf(dir, entry.name).filter(String::isNotEmpty).joinToString("/")
                if (entry.isDirectory) {
                    if (queue.size < MAX_SEARCH_FILES) queue.add(path)
                } else {
                    filesVisited++
                    val size = entry.sizeBytes ?: 0L
                    if (size > MAX_FILE_BYTES || bytesRead + size > MAX_SEARCH_BYTES) return@forEach
                    val content = runCatching { bridge.readText(path) }.getOrNull() ?: return@forEach
                    bytesRead += content.toByteArray(Charsets.UTF_8).size
                    if ('\u0000' !in content) {
                        content.lineSequence().forEachIndexed { lineNumber, line ->
                            if (line.contains(query, ignoreCase = true) && matches.size < MAX_SEARCH_MATCHES) {
                                matches += "$path:${lineNumber + 1}: ${line.take(240)}"
                            }
                        }
                    }
                }
            }
        }
        return if (matches.isEmpty()) "No matching text found in the bounded workspace scan." else matches.joinToString("\n")
    }

    private fun propose(toolCallId: String, args: JSONObject): WorkspaceToolResult {
        val path = WorkspacePathPolicy.normalize(args.getString("path"))
        require(path.isNotEmpty() && !path.split('/').last().startsWith(".protask-")) { "Use a normal workspace-relative file path." }
        val proposed = args.getString("content")
        require(proposed.length <= MAX_FILE_CHARS) { "Proposed file exceeds the 256 KB edit limit." }
        val original = try {
            bridge.readText(path)
        } catch (_: FileNotFoundException) {
            null
        }
        require(original == null || original.length <= MAX_FILE_CHARS) { "Existing file exceeds the edit review limit." }
        return WorkspaceToolResult.ProposedEdit(
            PendingWorkspaceEdit(
                toolCallId = toolCallId,
                path = path,
                reason = args.optString("reason").take(500),
                originalContent = original,
                proposedContent = proposed,
            ),
        )
    }

    companion object {
        const val MAX_FILE_CHARS = 256 * 1024
        private const val MAX_ARGUMENT_CHARS = MAX_FILE_CHARS + 2_048
        private const val MAX_LIST_ENTRIES = 300
        private const val MAX_SEARCH_FILES = 200
        private const val MAX_SEARCH_MATCHES = 50
        private const val MAX_SEARCH_BYTES = 2L * 1024 * 1024
        private const val MAX_FILE_BYTES = 512L * 1024
        private val SKIPPED_DIRECTORIES = setOf(".git", "node_modules", "build", ".gradle", "target", "dist")
    }
}
