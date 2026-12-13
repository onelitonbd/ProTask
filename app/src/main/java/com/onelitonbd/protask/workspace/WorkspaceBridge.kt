package com.onelitonbd.protask.workspace

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.nio.charset.StandardCharsets

/** Bounded SAF workspace access. Paths are always resolved beneath the user-selected tree URI. */
data class WorkspaceEntry(
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long?,
)

class WorkspaceBridge(
    context: Context,
    treeUri: Uri,
    private val maxReadBytes: Int = DEFAULT_MAX_READ_BYTES,
) {
    private val contentResolver = context.applicationContext.contentResolver
    private val root = DocumentFile.fromTreeUri(context, treeUri)
        ?: throw FileNotFoundException("Selected workspace is no longer available")

    init {
        require(root.isDirectory) { "Selected workspace is not a directory" }
        require(maxReadBytes > 0) { "Read limit must be positive" }
    }

    fun list(relativeDirectory: String = ""): List<WorkspaceEntry> {
        val directory = resolve(relativeDirectory)
        require(directory.isDirectory) { "Workspace path is not a directory" }
        return directory.listFiles().mapNotNull { document ->
            val name = document.name ?: return@mapNotNull null
            WorkspaceEntry(
                name = name,
                isDirectory = document.isDirectory,
                sizeBytes = if (document.isFile) document.length().takeIf { it > 0L } else null,
            )
        }
    }

    fun readText(relativeFile: String): String {
        val document = resolve(relativeFile)
        require(document.isFile) { "Workspace path is not a file" }
        val output = ByteArrayOutputStream(minOf(maxReadBytes, 8 * 1024))
        contentResolver.openInputStream(document.uri)?.use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= maxReadBytes) { "File exceeds the $maxReadBytes-byte read limit" }
                output.write(buffer, 0, count)
            }
        } ?: throw FileNotFoundException("Unable to open selected workspace file")
        return output.toString(StandardCharsets.UTF_8.name())
    }

    /** Writes UTF-8 text under the selected root; creates the leaf file but never parent folders. */
    fun writeText(relativeFile: String, text: String) {
        val segments = WorkspacePathPolicy.fileSegments(relativeFile)
        val name = segments.last()
        val parentPath = segments.dropLast(1).joinToString("/")
        val parent = resolve(parentPath)
        require(parent.isDirectory) { "Workspace parent is not a directory" }

        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= maxReadBytes) { "Text exceeds the $maxReadBytes-byte write limit" }

        val existing = parent.findFile(name)
        require(existing == null || existing.isFile) { "Workspace path is a directory" }
        val target = existing ?: parent.createFile("text/plain", name)
            ?: throw FileNotFoundException("Unable to create workspace file")
        contentResolver.openOutputStream(target.uri, "wt")?.use { output ->
            output.write(bytes)
            output.flush()
        } ?: throw FileNotFoundException("Unable to open workspace file for writing")
    }

    private fun resolve(relativePath: String): DocumentFile {
        val segments = if (relativePath.isEmpty()) emptyList() else WorkspacePathPolicy.fileSegments(relativePath)
        var current = root
        segments.forEach { segment ->
            require(current.isDirectory) { "A parent path is not a directory" }
            current = current.findFile(segment) ?: throw FileNotFoundException("Workspace item not found")
        }
        return current
    }

    companion object {
        const val DEFAULT_MAX_READ_BYTES: Int = 1_048_576
    }
}
