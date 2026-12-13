package com.onelitonbd.protask.workspace

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** User-selected project folder. The tree URI is a SAF capability, not a filesystem path. */
data class WorkspaceProject(
    val id: String,
    val name: String,
    val treeUri: String,
    val folderLabel: String,
    val createdAtEpochMs: Long,
)

/** Small local project registry. Conversation/message persistence is a later milestone. */
class WorkspaceRepository(context: Context) {
    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun loadProjects(): List<WorkspaceProject> {
        val raw = preferences.getString(KEY_PROJECTS, null) ?: return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            require(root.optInt("schemaVersion") == SCHEMA_VERSION) { "Unsupported workspace registry version" }
            val rows = root.optJSONArray("projects") ?: JSONArray()
            buildList {
                for (index in 0 until rows.length()) {
                    val row = rows.optJSONObject(index) ?: continue
                    val id = row.optString("id").takeIf(String::isNotBlank) ?: continue
                    val name = row.optString("name").takeIf(String::isNotBlank) ?: continue
                    val treeUri = row.optString("treeUri").takeIf(String::isNotBlank) ?: continue
                    add(
                        WorkspaceProject(
                            id = id,
                            name = name,
                            treeUri = treeUri,
                            folderLabel = row.optString("folderLabel", name).ifBlank { name },
                            createdAtEpochMs = row.optLong("createdAtEpochMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    /** Persist the complete small registry; returns false if the write did not complete. */
    fun saveProjects(projects: List<WorkspaceProject>): Boolean {
        val rows = JSONArray()
        projects.forEach { project ->
            rows.put(
                JSONObject()
                    .put("id", project.id)
                    .put("name", project.name)
                    .put("treeUri", project.treeUri)
                    .put("folderLabel", project.folderLabel)
                    .put("createdAtEpochMs", project.createdAtEpochMs),
            )
        }
        val payload = JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("projects", rows)
            .toString()
        return preferences.edit().putString(KEY_PROJECTS, payload).commit()
    }

    companion object {
        private const val PREFERENCES_NAME = "protask_workspaces"
        private const val KEY_PROJECTS = "projects_v1"
        private const val SCHEMA_VERSION = 1

        fun createProject(name: String, treeUri: Uri, folderLabel: String): WorkspaceProject =
            WorkspaceProject(
                id = UUID.randomUUID().toString(),
                name = name.trim().ifBlank { "New Project" },
                treeUri = treeUri.toString(),
                folderLabel = folderLabel.trim().ifBlank { name.trim().ifBlank { "Workspace" } },
                createdAtEpochMs = System.currentTimeMillis(),
            )
    }
}

object WorkspaceAccess {
    fun hasPersistedReadWriteGrant(context: Context, treeUri: String): Boolean {
        val parsed = runCatching { Uri.parse(treeUri) }.getOrNull() ?: return false
        return context.contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == parsed && permission.isReadPermission && permission.isWritePermission
        }
    }

    fun displayName(context: Context, treeUri: Uri): String? =
        runCatching { DocumentFile.fromTreeUri(context, treeUri)?.name }.getOrNull()
}
