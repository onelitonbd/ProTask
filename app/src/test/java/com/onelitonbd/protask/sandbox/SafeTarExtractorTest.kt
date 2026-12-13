package com.onelitonbd.protask.sandbox

import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.archivers.tar.TarConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.GZIPOutputStream

class SafeTarExtractorTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun extractsRegularFilesWithinStagingRoot() {
        val archive = makeArchive { tar ->
            addFile(tar, "./etc/issue", "Ubuntu test rootfs\n")
        }
        val destination = File(temp.root, "rootfs")

        SafeTarExtractor().extract(archive, destination) { _, _ -> }

        assertEquals("Ubuntu test rootfs\n", File(destination, "etc/issue").readText())
    }

    @Test
    fun rejectsParentTraversalEntriesBeforeWritingOutsideRoot() {
        val archive = makeArchive { tar ->
            addFile(tar, "../../escape.txt", "do not write")
        }
        val destination = File(temp.root, "rootfs")
        val outside = File(temp.root.parentFile, "escape.txt")

        assertThrows(IllegalArgumentException::class.java) {
            SafeTarExtractor().extract(archive, destination) { _, _ -> }
        }
        assertFalse(outside.exists())
    }

    @Test
    fun doesNotFollowArchiveSymlinkDuringExtraction() {
        val archive = makeArchive { tar ->
            val link = TarArchiveEntry("redirect", TarConstants.LF_SYMLINK).apply { linkName = "../outside" }
            tar.putArchiveEntry(link)
            tar.closeArchiveEntry()
            addFile(tar, "redirect/escape.txt", "do not write")
        }
        val destination = File(temp.root, "rootfs")
        val outside = File(temp.root, "outside")

        assertThrows(Exception::class.java) {
            SafeTarExtractor().extract(archive, destination) { _, _ -> }
        }
        assertFalse(outside.exists())
    }

    private fun makeArchive(writeEntries: (TarArchiveOutputStream) -> Unit): File {
        val file = File(temp.root, "rootfs.tar.gz")
        TarArchiveOutputStream(GZIPOutputStream(FileOutputStream(file))).use { tar ->
            writeEntries(tar)
            tar.finish()
        }
        return file
    }

    private fun addFile(tar: TarArchiveOutputStream, path: String, content: String) {
        val bytes = content.toByteArray(Charsets.UTF_8)
        val entry = TarArchiveEntry(path).apply {
            size = bytes.size.toLong()
            mode = 0x1A4
        }
        tar.putArchiveEntry(entry)
        tar.write(bytes)
        tar.closeArchiveEntry()
    }
}
