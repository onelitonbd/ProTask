package com.onelitonbd.protask.workspace

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.Repository
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.security.MessageDigest

/** Runs offline Git operations against a bounded private mirror; commits are copied back transactionally. */
data class GitFileChange(val path: String, val status: String)
data class GitSnapshot(val isRepository: Boolean, val changes: List<GitFileChange>, val diff: String, val message: String? = null)

class WorkspaceGitService(context: Context) {
    private val appContext = context.applicationContext

    fun status(projectId: String, treeUri: Uri): GitSnapshot {
        val root = DocumentFile.fromTreeUri(appContext, treeUri) ?: error("Workspace folder access is unavailable.")
        val mirror = prepareMirror(projectId, root)
        if (!File(mirror, ".git").isDirectory) return GitSnapshot(false, emptyList(), "", "This folder is not a Git repository yet.")
        val git = Git.open(mirror)
        return try {
            snapshot(git)
        } finally {
            git.close()
        }
    }

    fun commit(projectId: String, treeUri: Uri, message: String, authorName: String, authorEmail: String): GitSnapshot {
        require(message.isNotBlank() && message.length <= 500) { "Enter a commit message up to 500 characters." }
        require(authorName.isNotBlank() && authorName.length <= 100 && authorEmail.length <= 200) { "Enter a commit author name and email." }
        val root = DocumentFile.fromTreeUri(appContext, treeUri) ?: error("Workspace folder access is unavailable.")
        val workspaceSnapshot = captureWorkspace(root)
        val mirror = materialize(projectId, workspaceSnapshot.files)
        val existingGitDir = root.findFile(".git")?.takeIf(DocumentFile::isDirectory)
        val originalGit = existingGitDir?.let(::captureWorkspace)?.files.orEmpty()
        val git = if (File(mirror, ".git").isDirectory) Git.open(mirror) else Git.init().setDirectory(mirror).call()
        try {
            git.add().addFilepattern(".").call()
            git.add().setUpdate(true).addFilepattern(".").call()
            val status = git.status().call()
            if (status.isClean) return GitSnapshot(true, emptyList(), "", "No changes to commit.")
            git.commit()
                .setMessage(message.trim())
                .setAuthor(authorName.trim(), authorEmail.trim())
                .setCommitter(authorName.trim(), authorEmail.trim())
                .call()
        } finally {
            git.close()
        }
        val newGitFiles = collectLocalFiles(File(mirror, ".git"))
        val baseline = originalGit.associate { it.relativePath to sha256(it.bytes) }
        val workspaceBefore = workspaceSnapshot.files.associate { it.relativePath to sha256(it.bytes) }
        checkWorkspaceUnchanged(root, workspaceBefore)
        checkGitMetadataUnchanged(root.findFile(".git"), originalGit)
        applyGitMetadataTransaction(root, newGitFiles, baseline)
        return status(projectId, treeUri).copy(message = "Commit created and saved to the selected project repository.")
    }

    private fun snapshot(git: Git): GitSnapshot {
        val status = git.status().call()
        val rows = buildList {
            status.added.forEach { add(GitFileChange(it, "Added")) }
            status.changed.forEach { add(GitFileChange(it, "Changed")) }
            status.modified.forEach { add(GitFileChange(it, "Modified")) }
            status.removed.forEach { add(GitFileChange(it, "Removed")) }
            status.missing.forEach { add(GitFileChange(it, "Missing")) }
            status.untracked.forEach { add(GitFileChange(it, "Untracked")) }
            status.conflicting.forEach { add(GitFileChange(it, "Conflict")) }
        }.distinctBy { it.path }.sortedBy { it.path }.take(MAX_STATUS_ENTRIES)
        val output = ByteArrayOutputStream()
        val boundedOutput = object : OutputStream() {
            override fun write(value: Int) {
                if (output.size() < MAX_DIFF_BYTES) output.write(value)
            }

            override fun write(bytes: ByteArray, offset: Int, length: Int) {
                val remaining = (MAX_DIFF_BYTES - output.size()).coerceAtLeast(0)
                if (remaining > 0) output.write(bytes, offset, length.coerceAtMost(remaining))
            }
        }
        git.diff().setOutputStream(boundedOutput).setContextLines(3).setDetectRenames(true).call()
        val diff = output.toString(Charsets.UTF_8.name()).take(MAX_DIFF_CHARS)
        return GitSnapshot(true, rows, diff, if (status.conflicting.isNotEmpty()) "Resolve Git conflicts before committing." else null)
    }

    private fun prepareMirror(projectId: String, root: DocumentFile): File = materialize(projectId, captureWorkspace(root).files)

    private data class FileBytes(val relativePath: String, val bytes: ByteArray)
    private data class WorkspaceCapture(val files: List<FileBytes>, val totalBytes: Long)

    private fun captureWorkspace(root: DocumentFile): WorkspaceCapture {
        val files = mutableListOf<FileBytes>()
        var total = 0L
        fun walk(directory: DocumentFile, parent: String) {
            directory.listFiles().forEach { child ->
                val name = child.name ?: return@forEach
                require(name !in setOf(".", "..") && '/' !in name && '\\' !in name && '\u0000' !in name) { "Workspace contains an invalid filename." }
                if (name.startsWith(".protask-")) return@forEach
                val path = if (parent.isEmpty()) name else "$parent/$name"
                if (child.isDirectory) {
                    require(files.size < MAX_FILES) { "Git mirror exceeds the 5,000-file limit." }
                    walk(child, path)
                } else if (child.isFile) {
                    val length = child.length().coerceAtLeast(0L)
                    require(length <= MAX_FILE_BYTES) { "Git mirror file exceeds the 20 MB per-file limit: $path" }
                    require(total + length <= MAX_TOTAL_BYTES) { "Git mirror exceeds the 150 MB workspace limit." }
                    val bytes = appContext.contentResolver.openInputStream(child.uri)?.use { input ->
                        val output = ByteArrayOutputStream(length.toInt().coerceAtMost(64 * 1024))
                        val buffer = ByteArray(32 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= MAX_FILE_BYTES) { "Workspace file grew beyond the Git mirror limit." }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: error("Unable to read workspace file $path")
                    total += bytes.size
                    files += FileBytes(path, bytes)
                    require(files.size <= MAX_FILES) { "Git mirror exceeds the 5,000-file limit." }
                }
            }
        }
        walk(root, "")
        return WorkspaceCapture(files, total)
    }

    private fun materialize(projectId: String, files: List<FileBytes>): File {
        val safeId = projectId.filter { it.isLetterOrDigit() || it == '-' }.take(80).ifBlank { "workspace" }
        val mirror = File(appContext.cacheDir, "git-mirrors/$safeId")
        mirror.deleteRecursively()
        check(mirror.mkdirs()) { "Could not create the private Git mirror." }
        val canonicalRoot = mirror.canonicalFile
        files.forEach { entry ->
            val target = File(mirror, entry.relativePath)
            check(target.canonicalFile.toPath().startsWith(canonicalRoot.toPath())) { "Workspace path escaped the private Git mirror." }
            check(target.parentFile?.mkdirs() == true || target.parentFile?.isDirectory == true) { "Could not create a mirror folder." }
            target.writeBytes(entry.bytes)
        }
        return mirror
    }

    private fun checkWorkspaceUnchanged(root: DocumentFile, baseline: Map<String, String>) {
        val current = captureWorkspace(root).files.associate { it.relativePath to sha256(it.bytes) }
        require(current == baseline) { "Project files changed while the commit was being prepared. Refresh Git status and retry." }
    }

    private fun checkGitMetadataUnchanged(gitDir: DocumentFile?, baseline: List<FileBytes>) {
        val expected = baseline.associate { it.relativePath to sha256(it.bytes) }
        val actual = gitDir?.let(::captureWorkspace)?.files.orEmpty().associate { it.relativePath to sha256(it.bytes) }
        require(actual == expected) { "The project's .git metadata changed during the commit. Refresh and retry." }
    }

    private fun applyGitMetadataTransaction(root: DocumentFile, files: List<FileBytes>, baseline: Map<String, String>) {
        val gitDir = root.findFile(".git") ?: root.createDirectory(".git") ?: error("Could not create the project .git folder.")
        val previous = mutableListOf<Triple<String, ByteArray?, ByteArray>>()
        val ordered = files.filterNot { it.relativePath.endsWith(".lock") }
            .sortedWith(compareBy<FileBytes> { when {
                it.relativePath.startsWith("objects/") -> 0
                it.relativePath == "index" -> 1
                it.relativePath.startsWith("refs/") || it.relativePath == "HEAD" || it.relativePath == "packed-refs" -> 3
                else -> 2
            } }.thenBy { it.relativePath })
        try {
            ordered.forEach { entry ->
                val existing = findDocument(gitDir, entry.relativePath)
                val old = existing?.let { readDocument(it) }
                if (old?.let(::sha256) == sha256(entry.bytes)) return@forEach
                val expectedHash = baseline[entry.relativePath]
                require((old?.let(::sha256)) == expectedHash) { "Git metadata changed externally at ${entry.relativePath}; no further metadata will be written." }
                putDocumentTransaction(gitDir, entry.relativePath, old, entry.bytes)
                previous += Triple(entry.relativePath, old, entry.bytes)
            }
        } catch (failure: Exception) {
            previous.asReversed().forEach { (path, old, applied) ->
                runCatching {
                    if (old == null) deleteDocumentIfEquals(gitDir, path, applied)
                    else putDocumentTransaction(gitDir, path, applied, old)
                }
            }
            throw failure
        }
    }

    private fun putDocumentTransaction(root: DocumentFile, path: String, expected: ByteArray?, replacement: ByteArray) {
        require(replacement.size <= MAX_FILE_BYTES)
        val segments = path.split('/').also { require(it.all { part -> part.isNotBlank() && part != "." && part != ".." }) }
        var parent = root
        segments.dropLast(1).forEach { segment -> parent = parent.findFile(segment) ?: parent.createDirectory(segment) ?: error("Could not create .git folder $segment") }
        val name = segments.last()
        val current = parent.findFile(name)?.let(::readDocument)
        require((current?.let(::sha256)) == (expected?.let(::sha256))) { "Git metadata changed at $path; commit sync stopped." }
        val temp = parent.createFile("application/octet-stream", ".protask-tmp-${java.util.UUID.randomUUID()}")
            ?: error("Could not stage Git metadata $path")
        var backup: DocumentFile? = null
        var promoted = false
        var preserveBackup = false
        var backupRestored = false
        try {
            if (current != null) {
                backup = parent.createFile("application/octet-stream", ".protask-backup-${java.util.UUID.randomUUID()}")
                    ?: error("Could not preserve existing Git metadata $path")
                writeDocument(backup, current)
                require(readDocument(backup).contentEquals(current)) { "Git metadata backup failed verification." }
            }
            writeDocument(temp, replacement)
            require(readDocument(temp).contentEquals(replacement)) { "Staged Git metadata failed verification." }
            val prior = parent.findFile(name)
            if (prior != null) require(prior.delete()) { "Could not replace Git metadata $path" }
            if (!temp.renameTo(name)) error("Workspace provider could not finalize Git metadata $path")
            promoted = true
            backup?.delete()
        } catch (failure: Exception) {
            if (parent.findFile(name) == null && backup != null) {
                backupRestored = backup.renameTo(name)
                preserveBackup = !backupRestored
            }
            throw failure
        } finally {
            if (!promoted) temp.delete()
            if (!preserveBackup && !backupRestored) backup?.delete()
        }
    }

    private fun deleteDocumentIfEquals(root: DocumentFile, path: String, expected: ByteArray) {
        val document = findDocument(root, path) ?: return
        require(readDocument(document).contentEquals(expected))
        require(document.delete())
    }

    private fun findDocument(root: DocumentFile, path: String): DocumentFile? {
        var current = root
        val segments = path.split('/')
        segments.forEachIndexed { index, segment ->
            current = current.findFile(segment) ?: return null
            if (index < segments.lastIndex && !current.isDirectory) return null
        }
        return current
    }

    private fun collectLocalFiles(root: File): List<FileBytes> {
        val result = mutableListOf<FileBytes>()
        var total = 0L
        root.walkTopDown().filter { it.isFile && !it.name.endsWith(".lock") }.forEach { file ->
            val bytes = file.readBytes()
            require(bytes.size <= MAX_FILE_BYTES && total + bytes.size <= MAX_TOTAL_BYTES) { "Git metadata exceeds the safe sync limit." }
            total += bytes.size
            result += FileBytes(file.relativeTo(root).invariantSeparatorsPath, bytes)
        }
        return result
    }

    private fun readDocument(document: DocumentFile): ByteArray =
        appContext.contentResolver.openInputStream(document.uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MAX_FILE_BYTES) { "Git metadata file exceeds the size limit." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        } ?: error("Unable to read Git metadata.")

    private fun writeDocument(document: DocumentFile, bytes: ByteArray) {
        appContext.contentResolver.openOutputStream(document.uri, "wt")?.use { it.write(bytes); it.flush() }
            ?: error("Unable to write Git metadata.")
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        private const val MAX_FILES = 5_000
        private const val MAX_FILE_BYTES = 20L * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 150L * 1024 * 1024
        private const val MAX_STATUS_ENTRIES = 300
        private const val MAX_DIFF_CHARS = 100_000
        private const val MAX_DIFF_BYTES = MAX_DIFF_CHARS * 4
    }
}
