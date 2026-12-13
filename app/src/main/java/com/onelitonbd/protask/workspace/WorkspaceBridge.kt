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

    /** Writes only when the current file still matches the reviewed original content. */
    fun writeTextIfUnchanged(relativeFile: String, expectedOriginal: String?, replacement: String) {
        val segments = WorkspacePathPolicy.fileSegments(relativeFile)
        val name = segments.last()
        val parentPath = segments.dropLast(1).joinToString("/")
        val parent = resolve(parentPath)
        require(parent.isDirectory) { "Workspace parent is not a directory" }
        val bytes = replacement.toByteArray(StandardCharsets.UTF_8)
        require(bytes.size <= maxReadBytes) { "Text exceeds the $maxReadBytes-byte write limit" }
        val existing = parent.findFile(name)
        val current = existing?.let { readText(relativeFile) }
        require(current == expectedOriginal) { "Workspace file changed after review. Reopen the proposal before applying it." }

        val token = java.util.UUID.randomUUID().toString()
        val staged = parent.createFile("text/plain", ".protask-tmp-$token")
            ?: throw FileNotFoundException("Unable to stage workspace edit")
        var backup: DocumentFile? = null
        var preserveBackup = false
        var stagedPromoted = false
        try {
            contentResolver.openOutputStream(staged.uri, "wt")?.use { output -> output.write(bytes); output.flush() }
                ?: throw FileNotFoundException("Unable to write staged workspace edit")
            require(readDocumentText(staged) == replacement) { "Staged workspace edit could not be verified." }
            if (existing != null) {
                backup = parent.createFile("application/octet-stream", ".protask-backup-$token")
                    ?: throw FileNotFoundException("Unable to preserve original workspace file")
                contentResolver.openInputStream(existing.uri)?.use { input ->
                    contentResolver.openOutputStream(backup!!.uri, "wt")?.use { output -> input.copyTo(output) }
                        ?: throw FileNotFoundException("Unable to preserve original workspace file")
                } ?: throw FileNotFoundException("Unable to read original workspace file")
                require(readDocumentText(backup!!) == current) { "Original workspace backup could not be verified." }
            }
            require(parent.findFile(name)?.uri == existing?.uri) { "Workspace file changed during edit." }
            if (existing != null) require(existing.delete()) { "Could not safely replace the workspace file." }
            if (!staged.renameTo(name)) {
                throw FileNotFoundException("Workspace provider could not finalize the reviewed edit; original content was restored where possible.")
            }
            stagedPromoted = true
            backup?.delete()
        } catch (error: Exception) {
            if (existing != null && parent.findFile(name) == null) preserveBackup = !restoreBackup(parent, name, backup)
            throw error
        } finally {
            if (!stagedPromoted) staged.delete()
            if (!preserveBackup) backup?.delete()
        }
    }

    private fun restoreBackup(parent: DocumentFile, name: String, backup: DocumentFile?): Boolean {
        if (backup == null || !backup.exists()) return false
        val current = parent.findFile(name)
        if (current != null && !current.delete()) return false
        if (backup.renameTo(name)) return true
        val restored = parent.createFile("text/plain", name) ?: return false
        return runCatching {
            contentResolver.openInputStream(backup.uri)?.use { input ->
                contentResolver.openOutputStream(restored.uri, "wt")?.use { output -> input.copyTo(output) }
                    ?: throw FileNotFoundException("Unable to restore original workspace file")
            } ?: throw FileNotFoundException("Unable to read original workspace backup")
            readDocumentText(restored) == readDocumentText(backup)
        }.getOrDefault(false)
    }

    private fun readDocumentText(document: DocumentFile): String =
        String(readDocumentBytes(document, maxReadBytes), StandardCharsets.UTF_8)

    private fun readDocumentBytes(document: DocumentFile, maxBytes: Int): ByteArray {
        val output = ByteArrayOutputStream()
        contentResolver.openInputStream(document.uri)?.use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= maxBytes) { "File exceeds the $maxBytes-byte limit" }
                output.write(buffer, 0, count)
            }
        } ?: throw FileNotFoundException("Unable to read staged workspace document")
        return output.toByteArray()
    }

    /** Creates a restored file only when its workspace-relative destination does not already exist. */
    fun writeBytesIfAbsent(relativeFile: String, bytes: ByteArray) {
        val segments = WorkspacePathPolicy.fileSegments(relativeFile)
        require(bytes.size <= maxReadBytes) { "Restored file exceeds the $maxReadBytes-byte limit" }
        var parent = root
        segments.dropLast(1).forEach { segment ->
            val found = parent.findFile(segment)
            parent = found ?: parent.createDirectory(segment) ?: throw FileNotFoundException("Unable to create workspace folder")
            require(parent.isDirectory) { "A restored-file parent is not a directory" }
        }
        val name = segments.last()
        require(parent.findFile(name) == null) { "Restore skipped $relativeFile because a file already exists there." }
        val token = java.util.UUID.randomUUID().toString()
        val staged = parent.createFile("application/octet-stream", ".protask-restore-$token")
            ?: throw FileNotFoundException("Unable to stage restored workspace file")
        var promoted = false
        try {
            contentResolver.openOutputStream(staged.uri, "wt")?.use { it.write(bytes); it.flush() }
                ?: throw FileNotFoundException("Unable to write restored workspace file")
            require(readDocumentBytes(staged, maxReadBytes).contentEquals(bytes)) { "Restored workspace file failed verification." }
            require(parent.findFile(name) == null) { "Restore skipped $relativeFile because it appeared during import." }
            require(staged.renameTo(name)) { "Workspace provider could not finalize restored file $relativeFile" }
            promoted = true
        } finally {
            if (!promoted) staged.delete()
        }
    }

    /** Removes a file only if it still matches the reviewed content. */
    fun deleteFileIfUnchanged(relativeFile: String, expectedContent: String) {
        val document = resolve(relativeFile)
        require(document.isFile && readText(relativeFile) == expectedContent) {
            "Workspace file changed after review. Undo was refused to avoid losing newer work."
        }
        require(document.delete()) { "Workspace provider could not remove the reviewed file." }
    }

    /** Legacy direct writer retained for internal callers; agent writes use reviewed conditional writes. */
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
