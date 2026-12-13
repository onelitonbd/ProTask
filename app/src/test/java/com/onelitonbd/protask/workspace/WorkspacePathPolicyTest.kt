package com.onelitonbd.protask.workspace

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class WorkspacePathPolicyTest {
    @Test
    fun normalizesWorkspaceRelativePaths() {
        assertEquals("", WorkspacePathPolicy.normalize(""))
        assertEquals("src/Main.kt", WorkspacePathPolicy.normalize("src//Main.kt"))
        assertEquals("README.md", WorkspacePathPolicy.normalize("README.md"))
    }

    @Test
    fun rejectsAbsoluteAndParentTraversalPaths() {
        listOf(
            "/data/user/0/secret.txt",
            "../secret.txt",
            "src/../../secret.txt",
            "src/./Main.kt",
            "src\\..\\secret.txt",
            "bad\u0000name",
        ).forEach { path ->
            assertThrows(IllegalArgumentException::class.java) {
                WorkspacePathPolicy.normalize(path)
            }
        }
    }

    @Test
    fun filePathCannotBeWorkspaceRoot() {
        assertThrows(IllegalArgumentException::class.java) {
            WorkspacePathPolicy.fileSegments("")
        }
    }
}
