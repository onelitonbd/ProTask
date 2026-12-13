package com.onelitonbd.protask.workspace

/** Validates model-supplied paths before any workspace provider is asked to resolve them. */
object WorkspacePathPolicy {
    /**
     * Returns a normalized workspace-relative path. The empty string denotes the workspace root.
     * Absolute paths, parent traversal, dot segments, NULs, and backslashes are rejected.
     */
    fun normalize(relativePath: String): String {
        require('\u0000' !in relativePath) { "Path contains a NUL character" }
        require('\\' !in relativePath) { "Use forward slashes in workspace paths" }
        require(!relativePath.startsWith('/')) { "Absolute paths are not allowed" }

        if (relativePath.isEmpty()) return ""

        val segments = relativePath.split('/')
        require(segments.none { it == ".." || it == "." }) { "Path traversal is not allowed" }
        val normalized = segments.filter(String::isNotEmpty)
        return normalized.joinToString("/")
    }

    fun fileSegments(relativePath: String): List<String> {
        val normalized = normalize(relativePath)
        require(normalized.isNotEmpty()) { "A file path is required" }
        return normalized.split('/')
    }
}
