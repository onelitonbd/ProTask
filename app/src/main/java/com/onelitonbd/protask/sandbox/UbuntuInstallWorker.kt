package com.onelitonbd.protask.sandbox

import android.os.StatFs
import android.system.Os
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.GZIPInputStream

/** Downloads one pinned Ubuntu Base rootfs, verifies it, then atomically promotes the extracted tree. */
class UbuntuInstallWorker(context: android.content.Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        val ubuntuDir = SandboxPaths.ubuntuDir(applicationContext)
        val staging = SandboxPaths.stagingRoot(applicationContext)
        val archive = SandboxPaths.archive(applicationContext)
        try {
            if (File(SandboxPaths.ubuntuRoot(applicationContext), INSTALLED_MARKER).isFile) {
                return Result.success(workDataOf(KEY_STAGE to "already-installed", KEY_PROGRESS to 100))
            }
            val available = StatFs(applicationContext.filesDir.absolutePath).availableBytes
            if (available < REQUIRED_FREE_BYTES) {
                return Result.failure(workDataOf(KEY_ERROR to "At least 350 MB of free app storage is required to install Ubuntu."))
            }

            ubuntuDir.mkdirs()
            staging.deleteRecursively()
            archive.delete()
            setProgress(workDataOf(KEY_STAGE to "downloading", KEY_PROGRESS to 0))
            downloadVerifiedArchive(archive)
            ensureActive()

            setProgress(workDataOf(KEY_STAGE to "extracting", KEY_PROGRESS to -1))
            staging.mkdirs()
            SafeTarExtractor().extract(archive, staging) { extractedBytes, entryCount ->
                if (isStopped) throw java.util.concurrent.CancellationException("Install was cancelled")
                if (extractedBytes > MAX_EXTRACTED_BYTES) {
                    throw IOException("Ubuntu archive expanded beyond the 1 GB safety limit.")
                }
            }
            ensureActive()

            val shell = File(staging, "bin/sh")
            require(shell.exists()) { "The Ubuntu archive did not contain /bin/sh." }
            File(staging, INSTALLED_MARKER).writeText("Ubuntu $UBUNTU_RELEASE arm64\n")
            setProgress(workDataOf(KEY_STAGE to "finalizing", KEY_PROGRESS to 99))
            val finalRoot = File(ubuntuDir, "rootfs")
            check(!finalRoot.exists()) { "An Ubuntu rootfs already exists; cancel and reset before reinstalling." }
            try {
                Files.move(staging.toPath(), finalRoot.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
                Files.move(staging.toPath(), finalRoot.toPath())
            }
            archive.delete()
            setProgress(workDataOf(KEY_STAGE to "complete", KEY_PROGRESS to 100))
            return Result.success(workDataOf(KEY_STAGE to "complete", KEY_PROGRESS to 100))
        } catch (cancelled: java.util.concurrent.CancellationException) {
            staging.deleteRecursively()
            archive.delete()
            throw cancelled
        } catch (error: IOException) {
            staging.deleteRecursively()
            archive.delete()
            return if (runAttemptCount < MAX_NETWORK_RETRIES) {
                Result.retry()
            } else {
                Result.failure(workDataOf(KEY_ERROR to (error.message ?: "Ubuntu install failed.")))
            }
        } catch (error: Exception) {
            staging.deleteRecursively()
            archive.delete()
            return Result.failure(workDataOf(KEY_ERROR to (error.message ?: "Ubuntu install failed.")))
        }
    }

    private suspend fun downloadVerifiedArchive(destination: File) {
        val connection = (URL(UBUNTU_ARCHIVE_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "ProTask-Android/0.2")
        }
        try {
            connection.connect()
            if (connection.url.protocol != "https") throw IOException("Refusing a non-HTTPS Ubuntu download redirect.")
            if (connection.responseCode !in 200..299) throw IOException("Ubuntu download returned HTTP ${connection.responseCode}.")
            val expectedLength = connection.contentLengthLong
            if (expectedLength > MAX_ARCHIVE_BYTES) throw IOException("Ubuntu download exceeded the archive size limit.")
            val digest = MessageDigest.getInstance("SHA-256")
            var total = 0L
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_ARCHIVE_BYTES) throw IOException("Ubuntu download exceeded the archive size limit.")
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        if (total % (1024 * 1024) < count) {
                            val progress = if (expectedLength > 0) ((total * 100) / expectedLength).toInt().coerceIn(0, 99) else -1
                            setProgress(workDataOf(KEY_STAGE to "downloading", KEY_PROGRESS to progress, KEY_DOWNLOADED to total))
                        }
                    }
                }
            }
            val actualDigest = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualDigest.equals(UBUNTU_ARCHIVE_SHA256, ignoreCase = true)) {
                throw IOException("Ubuntu download checksum did not match; the archive was discarded.")
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun ensureActive() {
        if (isStopped) throw java.util.concurrent.CancellationException("Install was cancelled")
    }

    companion object {
        const val UNIQUE_WORK_NAME = "protask_ubuntu_install_v1"
        const val INSTALLED_MARKER = ".protask-ubuntu-installed"
        const val UBUNTU_RELEASE = "24.04.5"
        const val KEY_STAGE = "stage"
        const val KEY_PROGRESS = "progress"
        const val KEY_ENTRIES = "entries"
        const val KEY_DOWNLOADED = "downloaded_bytes"
        const val KEY_ERROR = "error"

        const val UBUNTU_ARCHIVE_URL =
            "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04.5/release/ubuntu-base-24.04.5-base-arm64.tar.gz"
        const val UBUNTU_ARCHIVE_SHA256 =
            "a91d5a93010193712d346d761372b7c9db6dfcf093893161c64ca107f05914f2"

        private const val REQUIRED_FREE_BYTES = 350L * 1024 * 1024
        private const val MAX_ARCHIVE_BYTES = 100L * 1024 * 1024
        internal const val MAX_EXTRACTED_BYTES = 1024L * 1024 * 1024
        private const val MAX_NETWORK_RETRIES = 2
    }
}

/** Extracts tar entries without following archive-created symlinks during file writes. */
internal class SafeTarExtractor {
    private data class PendingLink(val entryPath: String, val targetPath: String, val symbolic: Boolean)

    fun extract(archive: File, destination: File, onProgress: (Long, Int) -> Unit) {
        require(destination.mkdirs() || destination.isDirectory) { "Could not create Ubuntu staging folder." }
        val root = destination.canonicalFile.toPath()
        val links = mutableListOf<PendingLink>()
        val directoryModes = mutableListOf<Pair<File, Int>>()
        var expanded = 0L
        var count = 0

        TarArchiveInputStream(BufferedInputStream(GZIPInputStream(FileInputStream(archive)))).use { tar ->
            while (true) {
                val entry = tar.nextTarEntry ?: break
                count++
                val relative = normalizeArchivePath(entry.name) ?: continue
                if (relative == ".") continue
                val target = safeResolve(root, relative)
                ensureSafeParents(root, target.parent)

                when {
                    entry.isDirectory -> {
                        Files.createDirectories(target)
                        directoryModes.add(target.toFile() to entry.mode)
                    }
                    entry.isSymbolicLink -> links.add(PendingLink(relative, entry.linkName, symbolic = true))
                    entry.isLink -> links.add(PendingLink(relative, entry.linkName, symbolic = false))
                    entry.isFile -> {
                        Files.createDirectories(target.parent)
                        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                            require(!Files.isSymbolicLink(target) && !Files.isDirectory(target, LinkOption.NOFOLLOW_LINKS)) {
                                "Ubuntu archive contained a conflicting file entry."
                            }
                            Files.delete(target)
                        }
                        Files.newOutputStream(target, java.nio.file.StandardOpenOption.CREATE_NEW, java.nio.file.StandardOpenOption.WRITE).use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val read = tar.read(buffer)
                                if (read < 0) break
                                expanded += read
                                if (expanded > UbuntuInstallWorker.MAX_EXTRACTED_BYTES) {
                                    throw IOException("Ubuntu archive expanded beyond the 1 GB safety limit.")
                                }
                                output.write(buffer, 0, read)
                                onProgress(expanded, count)
                            }
                        }
                        applyMode(target.toFile(), entry.mode)
                    }
                    else -> Unit // Device nodes, sockets and FIFOs are intentionally not recreated.
                }
                onProgress(expanded, count)
            }
        }

        // Resolve hardlinks before symlinks. This prevents a link parent from redirecting writes.
        links.filterNot { it.symbolic }.forEach { link ->
            val linkPath = safeResolve(root, link.entryPath)
            val targetPath = safeResolve(root, normalizeArchivePath(link.targetPath) ?: throw IOException("Invalid hardlink target."))
            ensureSafeParents(root, linkPath.parent)
            ensureSafeParents(root, targetPath.parent)
            require(Files.isRegularFile(targetPath, LinkOption.NOFOLLOW_LINKS)) { "Ubuntu archive hardlink target is missing or unsafe." }
            if (Files.exists(linkPath, LinkOption.NOFOLLOW_LINKS)) Files.delete(linkPath)
            try {
                Files.createLink(linkPath, targetPath)
            } catch (_: Exception) {
                Files.copy(targetPath, linkPath)
            }
        }
        // Create symlinks last: extraction never follows archive-created links.
        links.filter { it.symbolic }.forEach { link ->
            val linkPath = safeResolve(root, link.entryPath)
            ensureSafeParents(root, linkPath.parent)
            val rawTarget = link.targetPath
            require(rawTarget.isNotBlank() && '\u0000' !in rawTarget && '\\' !in rawTarget) { "Invalid symlink target in Ubuntu archive." }
            if (Files.exists(linkPath, LinkOption.NOFOLLOW_LINKS)) Files.delete(linkPath)
            Files.createSymbolicLink(linkPath, java.nio.file.Paths.get(rawTarget))
        }
        directoryModes.asReversed().forEach { (directory, mode) -> applyMode(directory, mode) }
    }

    private fun normalizeArchivePath(rawPath: String): String? {
        require(rawPath.isNotBlank() && '\u0000' !in rawPath && '\\' !in rawPath) { "Invalid path in Ubuntu archive." }
        require(!rawPath.startsWith('/')) { "Absolute path in Ubuntu archive was rejected." }
        var path = rawPath
        while (path.startsWith("./")) path = path.removePrefix("./")
        path = path.trimEnd('/')
        if (path.isEmpty() || path == ".") return "."
        val segments = path.split('/')
        require(segments.none { it.isEmpty() || it == "." || it == ".." }) { "Traversal path in Ubuntu archive was rejected." }
        return segments.joinToString("/")
    }

    private fun safeResolve(root: java.nio.file.Path, relative: String): java.nio.file.Path {
        val normalized = root.resolve(relative).normalize()
        require(normalized.startsWith(root)) { "Archive path escaped the Ubuntu rootfs." }
        return normalized
    }

    private fun ensureSafeParents(root: java.nio.file.Path, parent: java.nio.file.Path?) {
        if (parent == null || parent == root) return
        require(parent.startsWith(root)) { "Archive parent escaped the Ubuntu rootfs." }
        var current = root
        for (segment in root.relativize(parent)) {
            current = current.resolve(segment)
            if (Files.exists(current, LinkOption.NOFOLLOW_LINKS)) {
                require(!Files.isSymbolicLink(current) && Files.isDirectory(current, LinkOption.NOFOLLOW_LINKS)) {
                    "Archive path traversed a symbolic link during extraction."
                }
            } else {
                Files.createDirectory(current)
            }
        }
    }

    private fun applyMode(file: File, mode: Int) {
        val safeMode = mode and 0x1FF
        runCatching { Os.chmod(file.absolutePath, safeMode) }
    }
}
