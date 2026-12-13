package com.onelitonbd.protask.workspace

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject

/** Portable bounded backup of project files, metadata, chats and instructions; credentials are excluded. */
data class BackupRestoreResult(
    val projects: List<WorkspaceProject>,
    val filesRestored: Int,
    val filesSkipped: Int,
    val inaccessibleProjects: Int,
)

class PortableBackupManager(
    context: Context,
    private val workspaces: WorkspaceRepository,
    private val conversations: ConversationStore,
) {
    private val appContext = context.applicationContext

    fun exportJson(): String {
        val projects = workspaces.loadProjects()
        val projectRows = JSONArray().apply {
            projects.forEach { project ->
                put(JSONObject()
                    .put("id", project.id)
                    .put("name", project.name)
                    .put("treeUri", project.treeUri)
                    .put("folderLabel", project.folderLabel)
                    .put("createdAtEpochMs", project.createdAtEpochMs))
            }
        }
        val workspaceFiles = JSONArray()
        var totalBytes = 0L
        var totalCount = 0
        projects.forEach { project ->
            require(WorkspaceAccess.hasPersistedReadWriteGrant(appContext, project.treeUri)) {
                "Reconnect '${project.name}' before exporting so its project files can be backed up."
            }
            val root = DocumentFile.fromTreeUri(appContext, Uri.parse(project.treeUri))
                ?: throw IllegalStateException("Project folder '${project.name}' is unavailable.")
            fun walk(directory: DocumentFile, parent: String, depth: Int) {
                require(depth <= MAX_DIRECTORY_DEPTH) { "Project folder nesting exceeds the backup limit." }
                directory.listFiles().forEach { child ->
                    val name = child.name ?: return@forEach
                    if (name in EXCLUDED_DIRS || name.startsWith(".protask-")) return@forEach
                    require('/' !in name && '\\' !in name && '\u0000' !in name && name != "." && name != "..") { "Project contains an invalid file name." }
                    val path = if (parent.isEmpty()) name else "$parent/$name"
                    if (child.isDirectory) {
                        walk(child, path, depth + 1)
                    } else if (child.isFile) {
                        val bytes = appContext.contentResolver.openInputStream(child.uri)?.use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                require(output.size() + count <= MAX_FILE_BYTES) { "Project file exceeds 5 MB: $path" }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        } ?: throw IllegalStateException("Could not read project file $path")
                        totalBytes += bytes.size
                        totalCount++
                        require(totalBytes <= MAX_TOTAL_BYTES && totalCount <= MAX_FILE_COUNT) { "Workspace backup exceeds its size or file-count limit." }
                        workspaceFiles.put(JSONObject()
                            .put("projectId", project.id)
                            .put("path", WorkspacePathPolicy.normalize(path))
                            .put("data", Base64.encodeToString(bytes, Base64.NO_WRAP)))
                    }
                }
            }
            walk(root, "", 0)
        }
        val payload = JSONObject()
            .put("format", "protask-backup")
            .put("schemaVersion", SCHEMA_VERSION)
            .put("projects", projectRows)
            .put("workspaceFiles", workspaceFiles)
            .put("history", JSONObject(conversations.exportJson()))
            .toString()
        require(payload.length <= MAX_BACKUP_CHARS) { "Portable backup exceeds the 30 MB limit." }
        return payload
    }

    fun importJson(raw: String): BackupRestoreResult {
        require(raw.length <= MAX_BACKUP_CHARS) { "Backup file exceeds the 30 MB import limit." }
        val root = JSONObject(raw)
        require(root.optString("format") == "protask-backup" && root.optInt("schemaVersion") == SCHEMA_VERSION) {
            "This file is not a supported ProTask backup."
        }
        val history = root.optJSONObject("history") ?: throw IllegalArgumentException("Backup does not contain conversation history.")
        val rows = root.optJSONArray("projects") ?: JSONArray()
        val imported = buildList {
            for (index in 0 until minOf(rows.length(), MAX_PROJECTS)) {
                val row = rows.optJSONObject(index) ?: continue
                val id = row.optString("id").takeIf(String::isNotBlank) ?: continue
                val name = row.optString("name").takeIf(String::isNotBlank) ?: continue
                val treeUri = row.optString("treeUri").takeIf(String::isNotBlank) ?: continue
                add(WorkspaceProject(id, name.take(120), treeUri, row.optString("folderLabel", name).take(200), row.optLong("createdAtEpochMs")))
            }
        }
        val merged = (workspaces.loadProjects() + imported).associateBy { it.id }.values.toList().take(MAX_PROJECTS)
        // Validate and persist history first. The API-key vault is separate and never imported.
        conversations.importJson(history.toString(), merge = true)
        check(workspaces.saveProjects(merged)) { "Could not restore project metadata." }

        val projectsById = merged.associateBy { it.id }
        val files = root.optJSONArray("workspaceFiles") ?: JSONArray()
        require(files.length() <= MAX_FILE_COUNT) { "Backup contains too many workspace files." }
        var restored = 0
        var skipped = 0
        var importedWorkspaceBytes = 0L
        val inaccessible = mutableSetOf<String>()
        for (index in 0 until files.length()) {
            val row = files.optJSONObject(index) ?: continue
            val projectId = row.optString("projectId")
            val project = projectsById[projectId]
            if (project == null || !WorkspaceAccess.hasPersistedReadWriteGrant(appContext, project.treeUri)) {
                inaccessible += projectId
                skipped++
                continue
            }
            val path = WorkspacePathPolicy.normalize(row.optString("path"))
            require(path.isNotBlank() && path.split('/').none { it in EXCLUDED_DIRS || it.startsWith(".protask-") }) { "Backup contains an excluded or reserved workspace path." }
            val encoded = row.optString("data")
            require(encoded.length <= ((MAX_FILE_BYTES * 4) / 3 + 16)) { "Backup file entry exceeds the size limit." }
            val bytes = Base64.decode(encoded, Base64.NO_WRAP)
            require(bytes.size <= MAX_FILE_BYTES) { "Backup file entry exceeds 5 MB." }
            importedWorkspaceBytes += bytes.size
            require(importedWorkspaceBytes <= MAX_TOTAL_BYTES) { "Backup workspace payload exceeds the 12 MB limit." }
            try {
                WorkspaceBridge(appContext, Uri.parse(project.treeUri), maxReadBytes = MAX_FILE_BYTES.toInt())
                    .writeBytesIfAbsent(path, bytes)
                restored++
            } catch (conflict: IllegalArgumentException) {
                // Existing files are never overwritten during restore.
                if (conflict.message?.contains("already exists") == true || conflict.message?.contains("appeared during import") == true) skipped++ else throw conflict
            }
        }
        return BackupRestoreResult(merged, restored, skipped, inaccessible.size)
    }

    companion object {
        private const val SCHEMA_VERSION = 1
        private const val MAX_BACKUP_CHARS = 30 * 1024 * 1024
        private const val MAX_FILE_BYTES = 5L * 1024 * 1024
        private const val MAX_TOTAL_BYTES = 12L * 1024 * 1024
        private const val MAX_FILE_COUNT = 5_000
        private const val MAX_PROJECTS = 200
        private const val MAX_DIRECTORY_DEPTH = 64
        private val EXCLUDED_DIRS = setOf(".git", ".gradle", "node_modules", "build", "target", "dist", ".idea", ".cxx")
    }
}
