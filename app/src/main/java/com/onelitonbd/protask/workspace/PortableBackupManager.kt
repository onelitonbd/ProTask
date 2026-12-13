package com.onelitonbd.protask.workspace

import org.json.JSONArray
import org.json.JSONObject

/** Portable local metadata/history bundle. Provider credentials and project-file contents are excluded. */
class PortableBackupManager(
    private val workspaces: WorkspaceRepository,
    private val conversations: ConversationStore,
) {
    fun exportJson(): String {
        val projectRows = JSONArray().apply {
            workspaces.loadProjects().forEach { project ->
                put(JSONObject()
                    .put("id", project.id)
                    .put("name", project.name)
                    .put("treeUri", project.treeUri)
                    .put("folderLabel", project.folderLabel)
                    .put("createdAtEpochMs", project.createdAtEpochMs))
            }
        }
        return JSONObject()
            .put("format", "protask-backup")
            .put("schemaVersion", SCHEMA_VERSION)
            .put("projects", projectRows)
            .put("history", JSONObject(conversations.exportJson()))
            .toString()
    }

    fun importJson(raw: String): List<WorkspaceProject> {
        require(raw.length <= MAX_BACKUP_CHARS) { "Backup file exceeds the 10 MB limit." }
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
        // Validate and persist history first. The API-key vault is a separate store and never imported.
        conversations.importJson(history.toString(), merge = true)
        val merged = (workspaces.loadProjects() + imported).associateBy { it.id }.values.take(MAX_PROJECTS)
        check(workspaces.saveProjects(merged)) { "Could not restore project metadata." }
        return merged.toList()
    }

    companion object {
        private const val SCHEMA_VERSION = 1
        private const val MAX_BACKUP_CHARS = 10 * 1024 * 1024
        private const val MAX_PROJECTS = 200
    }
}
