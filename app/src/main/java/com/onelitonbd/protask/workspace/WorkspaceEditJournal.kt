package com.onelitonbd.protask.workspace

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Undo snapshots for the most recent approved agent edits, kept outside the user project. */
data class AppliedWorkspaceEdit(
    val id: String,
    val projectId: String,
    val path: String,
    val originalContent: String?,
    val appliedContent: String,
    val createdAtEpochMs: Long,
)

class WorkspaceEditJournal(context: Context) {
    private val atomicFile = AtomicFile(File(context.applicationContext.filesDir, "workspace-edit-journal.json"))
    private var records = load()

    @Synchronized
    fun latest(projectId: String): AppliedWorkspaceEdit? = records.lastOrNull { it.projectId == projectId }

    @Synchronized
    fun record(projectId: String, path: String, original: String?, applied: String): AppliedWorkspaceEdit {
        require(path.length <= 1000 && (original?.length ?: 0) <= MAX_EDIT_CHARS && applied.length <= MAX_EDIT_CHARS)
        val entry = AppliedWorkspaceEdit(UUID.randomUUID().toString(), projectId, path, original, applied, System.currentTimeMillis())
        persist((records + entry).takeLast(MAX_RECORDS))
        return entry
    }

    @Synchronized
    fun remove(id: String) = persist(records.filterNot { it.id == id })

    private fun load(): List<AppliedWorkspaceEdit> = runCatching {
        val rows = JSONArray(atomicFile.openRead().bufferedReader().use { it.readText() })
        buildList {
            for (index in 0 until minOf(rows.length(), MAX_RECORDS)) {
                val row = rows.optJSONObject(index) ?: continue
                add(AppliedWorkspaceEdit(
                    row.optString("id"), row.optString("projectId"), row.optString("path"),
                    if (row.isNull("originalContent")) null else row.optString("originalContent"),
                    row.optString("appliedContent"), row.optLong("createdAtEpochMs"),
                ))
            }
        }
    }.getOrDefault(emptyList())

    private fun persist(updated: List<AppliedWorkspaceEdit>) {
        val rows = JSONArray().apply {
            updated.forEach { edit -> put(JSONObject()
                .put("id", edit.id).put("projectId", edit.projectId).put("path", edit.path)
                .put("originalContent", edit.originalContent).put("appliedContent", edit.appliedContent)
                .put("createdAtEpochMs", edit.createdAtEpochMs))
            }
        }
        val bytes = rows.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_JOURNAL_BYTES) { "Undo journal storage limit reached." }
        var stream: FileOutputStream? = null
        try {
            val output = atomicFile.startWrite()
            stream = output
            output.write(bytes)
            atomicFile.finishWrite(output)
            stream = null
            records = updated
        } catch (error: Exception) {
            stream?.let { atomicFile.failWrite(it) }
            throw error
        }
    }

    companion object {
        private const val MAX_RECORDS = 50
        private const val MAX_EDIT_CHARS = 256 * 1024
        private const val MAX_JOURNAL_BYTES = 20 * 1024 * 1024
    }
}
