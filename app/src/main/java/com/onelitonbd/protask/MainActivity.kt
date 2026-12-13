package com.onelitonbd.protask

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.documentfile.provider.DocumentFile
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.WindowInsets as ComposeWindowInsets
import com.onelitonbd.protask.workspace.WorkspaceAccess
import com.onelitonbd.protask.workspace.WorkspaceProject
import com.onelitonbd.protask.workspace.WorkspaceRepository
import com.onelitonbd.protask.workspace.WorkspaceEntry
import com.onelitonbd.protask.workspace.WorkspaceBridge
import com.onelitonbd.protask.workspace.WorkspaceAgentTools
import com.onelitonbd.protask.workspace.WorkspaceToolResult
import com.onelitonbd.protask.workspace.PendingWorkspaceEdit
import com.onelitonbd.protask.workspace.ConversationStore
import com.onelitonbd.protask.workspace.StoredConversation
import com.onelitonbd.protask.workspace.PortableBackupManager
import com.onelitonbd.protask.workspace.WorkspaceEditJournal
import com.onelitonbd.protask.workspace.AppliedWorkspaceEdit
import com.onelitonbd.protask.workspace.WorkspaceGitService
import com.onelitonbd.protask.workspace.GitSnapshot
import com.onelitonbd.protask.provider.ChatMessage
import com.onelitonbd.protask.provider.OpenAiCompatibleClient
import com.onelitonbd.protask.provider.ProviderConfig
import com.onelitonbd.protask.provider.ProviderModel
import com.onelitonbd.protask.provider.ProviderVault
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import com.onelitonbd.protask.sandbox.PRootSandboxManager
import com.onelitonbd.protask.sandbox.SandboxSettingsSheet
import com.onelitonbd.protask.sandbox.UbuntuInstallWorker
import com.onelitonbd.protask.sandbox.formatBytes
import kotlinx.coroutines.launch

private val AppBg = Color(0xFF0D0D0F)
private val SheetBg = Color(0xFF111113)
private val ComposerBg = Color(0xFF1A1A1D)
private val SurfaceRaised = Color(0xFF202024)
private val Stroke = Color(0xFF29292E)
private val TextMain = Color(0xFFE8E7EB)
private val TextMuted = Color(0xFF8E8D94)
private val Accent = Color(0xFF8A7CFF)
private val AccentBlue = Color(0xFF4C9DFF)

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.rgb(13, 13, 15)
        window.navigationBarColor = android.graphics.Color.rgb(13, 13, 15)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Accent,
                onPrimary = Color.White,
                background = AppBg,
                surface = SheetBg,
                onSurface = TextMain,
                onBackground = TextMain,
            )) {
                ProTaskApp()
            }
        }
    }
}

private data class Conversation(
    val id: String = java.util.UUID.randomUUID().toString(),
    val title: String,
    val preview: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
)
private data class Project(
    val workspace: WorkspaceProject,
    val conversations: List<Conversation> = emptyList(),
) {
    val id: String get() = workspace.id
    val name: String get() = workspace.name
}
private enum class Page { PROJECTS, CHAT }
private enum class Sheet { NEW_PROJECT, QUICK_START, SETTINGS, SANDBOX, MODELS, PROJECTS, INSPECTOR, ACTIONS, CUSTOMIZATIONS, CONVERSATION_MENU, WORKSPACE_FILES, FILE_EDITOR, BACKUP, GIT }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProTaskApp() {
    val context = LocalContext.current
    val repository = remember(context) { WorkspaceRepository(context) }
    val conversationStore = remember(context) { ConversationStore(context) }
    val editJournal = remember(context) { WorkspaceEditJournal(context) }
    val sandboxManager = remember(context) { PRootSandboxManager(context) }
    val providerVault = remember(context) { ProviderVault(context) }
    val providerClient = remember { OpenAiCompatibleClient() }
    val screenScope = rememberCoroutineScope()
    var providerConfig by remember { mutableStateOf(providerVault.load()) }
    var providerCheckRunning by remember { mutableStateOf(false) }
    var providerCheckMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var discoveredModels by remember { mutableStateOf<List<ProviderModel>>(emptyList()) }
    var generationJob by remember { mutableStateOf<Job?>(null) }
    var chatError by rememberSaveable { mutableStateOf<String?>(null) }
    var generationRunning by remember { mutableStateOf(false) }
    var pendingWorkspaceEdit by remember { mutableStateOf<PendingWorkspaceEdit?>(null) }
    var fileBrowserPath by rememberSaveable { mutableStateOf("") }
    var selectedFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFileOriginal by remember { mutableStateOf<String?>(null) }
    var undoEdit by remember { mutableStateOf<AppliedWorkspaceEdit?>(null) }
    var sandboxSmokeResult by rememberSaveable { mutableStateOf<String?>(null) }
    var sandboxSmokeError by rememberSaveable { mutableStateOf<String?>(null) }
    var sandboxSmokeRunning by remember { mutableStateOf(false) }
    val projects = remember(repository) {
        mutableStateListOf<Project>().apply {
            addAll(repository.loadProjects().map { workspace ->
                val conversations = conversationStore.conversations(workspace.id).map { stored ->
                    Conversation(
                        id = stored.id,
                        title = stored.title,
                        preview = stored.messages.lastOrNull()?.content?.take(70).orEmpty(),
                        updatedAtEpochMs = stored.updatedAtEpochMs,
                    )
                }
                Project(workspace, conversations)
            })
        }
    }
    var page by rememberSaveable { mutableStateOf(Page.PROJECTS) }
    var activeProject by remember { mutableStateOf(projects.firstOrNull()) }
    LaunchedEffect(activeProject?.id) { undoEdit = activeProject?.let { editJournal.latest(it.id) } }
    var activeConversation by remember { mutableStateOf<Conversation?>(null) }
    var activeSheet by remember { mutableStateOf<Sheet?>(null) }
    var selectedModel by rememberSaveable { mutableStateOf(providerConfig?.modelId ?: "No model connected") }
    var providerName by rememberSaveable { mutableStateOf(providerConfig?.label ?: "OpenAI-compatible") }
    var draft by rememberSaveable { mutableStateOf("") }
    var projectFilter by rememberSaveable { mutableStateOf("Projects") }
    var selectedTreeUri by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFolderLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var folderPickerError by rememberSaveable { mutableStateOf<String?>(null) }
    var registryError by rememberSaveable { mutableStateOf<String?>(null) }
    var reconnectProjectId by remember { mutableStateOf<String?>(null) }
    val sentMessages = remember { mutableStateListOf<ChatMessage>() }
    val portableBackup = remember(context, repository, conversationStore) { PortableBackupManager(context, repository, conversationStore) }
    var backupStatus by rememberSaveable { mutableStateOf<String?>(null) }

    val exportBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) screenScope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) { portableBackup.exportJson() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                        ?: error("Could not create the selected backup file.")
                }
            }.onSuccess { backupStatus = "Backup exported. Provider API keys and project file contents are not included." }
                .onFailure { backupStatus = it.message ?: "Backup export failed." }
        }
    }
    val importBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) screenScope.launch {
            runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= 30 * 1024 * 1024) { "Backup exceeds the 30 MB import limit." }
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    } ?: error("Could not open the selected backup.")
                }
                val restoreResult = withContext(Dispatchers.IO) { portableBackup.importJson(String(bytes, Charsets.UTF_8)) }
                projects.clear()
                projects.addAll(restoreResult.projects.map { workspace ->
                    Project(workspace, conversationStore.conversations(workspace.id).map { stored ->
                        Conversation(id = stored.id, title = stored.title, preview = stored.messages.lastOrNull()?.content?.take(70).orEmpty(), updatedAtEpochMs = stored.updatedAtEpochMs)
                    })
                })
                if (projects.none { it.id == activeProject?.id }) activeProject = projects.firstOrNull()
                restoreResult
            }.onSuccess { result ->
                backupStatus = "Restored ${result.filesRestored} project file(s); skipped ${result.filesSkipped} existing or inaccessible file(s). Reconnect folders to restore into a different location."
            }
                .onFailure { backupStatus = it.message ?: "Backup import failed." }
        }
    }

    fun persistActiveConversation() {
        val conversation = activeConversation ?: return
        val project = activeProject ?: return
        val updated = conversation.copy(
            preview = sentMessages.lastOrNull()?.content?.take(70).orEmpty(),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        activeConversation = updated
        try {
            conversationStore.save(StoredConversation(updated.id, project.id, updated.title, updated.updatedAtEpochMs, sentMessages.toList()))
            val index = projects.indexOfFirst { it.id == project.id }
            if (index >= 0) {
                projects[index] = projects[index].copy(
                    conversations = (projects[index].conversations.filterNot { it.id == updated.id } + updated)
                        .sortedByDescending { it.updatedAtEpochMs },
                )
            }
        } catch (error: Exception) {
            chatError = error.message ?: "Conversation history could not be saved."
        }
    }

    fun submitPrompt(message: String) {
        val text = message.trim()
        if (text.isEmpty() || generationRunning) return
        val project = activeProject ?: projects.firstOrNull()
        if (project == null) {
            activeSheet = Sheet.NEW_PROJECT
            return
        }
        activeProject = project
        if (activeConversation == null || activeConversation?.title == "New conversation") {
activeConversation = Conversation(title = text.take(80), preview = "now")
        }
        sentMessages.add(ChatMessage("user", text))
        persistActiveConversation()
        draft = ""
        chatError = null
        page = Page.CHAT
        val config = providerConfig
        if (config == null) {
            chatError = "Connect a provider before sending prompts. Your message remains on this device."
            return
        }
        val requestMessages = sentMessages.toList()
        sentMessages.add(ChatMessage("assistant", ""))
        val answerIndex = sentMessages.lastIndex
        generationRunning = true
        generationJob = screenScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    providerClient.streamChat(config, requestMessages) { delta ->
                        withContext(Dispatchers.Main.immediate) {
                            sentMessages.getOrNull(answerIndex)?.let { current ->
                                sentMessages[answerIndex] = current.copy(content = current.content + delta)
                            }
                        }
                    }
                }
                if (sentMessages.getOrNull(answerIndex)?.content.isNullOrBlank()) {
                    sentMessages[answerIndex] = ChatMessage("assistant", "The provider returned an empty response.")
                }
                persistActiveConversation()
            } catch (error: kotlinx.coroutines.CancellationException) {
                if (sentMessages.getOrNull(answerIndex)?.content.isNullOrBlank()) {
                    sentMessages[answerIndex] = ChatMessage("assistant", "Response cancelled.")
                }
                persistActiveConversation()
                throw error
            } catch (error: Exception) {
                sentMessages.removeAt(answerIndex)
                chatError = error.message ?: "Provider request failed. Check your connection and settings."
            } finally {
                generationRunning = false
                generationJob = null
            }
        }
    }

    suspend fun continueAgent(config: ProviderConfig, project: Project) {
        val bridge = WorkspaceBridge(context, Uri.parse(project.workspace.treeUri))
        val tools = WorkspaceAgentTools(bridge)
        val system = ChatMessage(
            "system",
            "You are ProTask, a coding assistant operating only within the user-selected project workspace. Use the provided bounded tools for inspection. Never claim to have changed a file: propose_write_file only creates a review card, and the user must approve each change. Do not request shell execution, access external paths, or expose secrets. Keep tool calls minimal and explain actions.\n\nProject instructions:\n${conversationStore.projectInstructions(project.id)}",
        )
        repeat(8) {
            val turn = withContext(Dispatchers.IO) { providerClient.agentTurn(config, listOf(system) + sentMessages.toList()) }
            val call = turn.toolCalls.firstOrNull()
            if (call == null) {
                if (turn.assistantText.isNotBlank()) sentMessages.add(ChatMessage("assistant", turn.assistantText))
                persistActiveConversation()
                return
            }
            sentMessages.add(ChatMessage("assistant", turn.assistantText, toolCalls = listOf(call)))
            persistActiveConversation()
            when (val result = withContext(Dispatchers.IO) { tools.execute(call.id, call.name, call.argumentsJson) }) {
                is WorkspaceToolResult.Output -> {
                    sentMessages.add(ChatMessage("tool", result.text, call.id, call.name))
                    persistActiveConversation()
                }
                is WorkspaceToolResult.ProposedEdit -> {
                    pendingWorkspaceEdit = result.edit
                    return
                }
            }
        }
        sentMessages.add(ChatMessage("assistant", "Stopped after the safe limit of eight workspace tool calls. Review the results, then continue if needed."))
    }

    fun startAgent(message: String? = null) {
        if (generationRunning) return
        val project = activeProject ?: projects.firstOrNull()
        if (project == null) {
            activeSheet = Sheet.NEW_PROJECT
            return
        }
        if (!WorkspaceAccess.hasPersistedReadWriteGrant(context, project.workspace.treeUri)) {
            chatError = "Reconnect this project's folder before using workspace tools."
            return
        }
        val config = providerConfig
        if (config == null) {
            chatError = "Connect a provider before starting an agent turn."
            activeSheet = Sheet.MODELS
            return
        }
        activeProject = project
        message?.trim()?.takeIf(String::isNotEmpty)?.let { text ->
            if (activeConversation == null || activeConversation?.title == "New conversation") activeConversation = Conversation(title = text.take(80), preview = "now")
            sentMessages.add(ChatMessage("user", text))
            persistActiveConversation()
            draft = ""
        }
        chatError = null
        page = Page.CHAT
        generationRunning = true
        generationJob = screenScope.launch {
            try {
                continueAgent(config, project)
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                chatError = error.message ?: "Agent turn failed. No unapproved file changes were applied."
            } finally {
                generationRunning = false
                generationJob = null
            }
        }
    }

    fun resolveWorkspaceEdit(approve: Boolean) {
        val edit = pendingWorkspaceEdit ?: return
        val project = activeProject ?: return
        val config = providerConfig ?: return
        pendingWorkspaceEdit = null
        generationRunning = true
        generationJob = screenScope.launch {
            try {
                val result = if (approve) {
                    undoEdit = withContext(Dispatchers.IO) {
                        val record = editJournal.record(project.id, edit.path, edit.originalContent, edit.proposedContent)
                        try {
                            WorkspaceBridge(context, Uri.parse(project.workspace.treeUri)).writeTextIfUnchanged(
                                edit.path, edit.originalContent, edit.proposedContent,
                            )
                            record
                        } catch (error: Exception) {
                            editJournal.remove(record.id)
                            throw error
                        }
                    }
                    "Approved and applied the reviewed edit to ${edit.path}."
                } else {
                    "User declined the proposed edit to ${edit.path}. No workspace file was changed."
                }
                sentMessages.add(ChatMessage("tool", result, edit.toolCallId, "propose_write_file"))
                persistActiveConversation()
                continueAgent(config, project)
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                chatError = error.message ?: "Could not safely apply the reviewed edit."
                sentMessages.add(ChatMessage("tool", "Edit was not applied: ${chatError}", edit.toolCallId, "propose_write_file"))
                persistActiveConversation()
            } finally {
                generationRunning = false
                generationJob = null
            }
        }
    }

    fun undoLastWorkspaceEdit() {
        val edit = undoEdit ?: return
        val project = activeProject ?: return
        screenScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val bridge = WorkspaceBridge(context, Uri.parse(project.workspace.treeUri))
                    if (edit.originalContent == null) bridge.deleteFileIfUnchanged(edit.path, edit.appliedContent)
                    else bridge.writeTextIfUnchanged(edit.path, edit.appliedContent, edit.originalContent)
                    editJournal.remove(edit.id)
                }
                undoEdit = editJournal.latest(project.id)
                chatError = "Undo completed for ${edit.path}."
            } catch (error: Exception) {
                chatError = error.message ?: "Undo was refused or failed."
            }
        }
    }

    fun persistProjects() {
        registryError = if (repository.saveProjects(projects.map { it.workspace })) {
            null
        } else {
            "Project details could not be saved. Check device storage and try again."
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) {
            reconnectProjectId = null
            return@rememberLauncherForActivityResult
        }
        try {
            val grantFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, grantFlags)
            val document = DocumentFile.fromTreeUri(context, uri)
            require(document != null && document.isDirectory && document.canRead() && document.canWrite()) {
                "Choose a folder that ProTask can read and write."
            }
            val folderLabel = WorkspaceAccess.displayName(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { null }
                ?: "Selected folder"
            val reconnectId = reconnectProjectId
            if (reconnectId != null) {
                val index = projects.indexOfFirst { it.id == reconnectId }
                if (index >= 0) {
                    val current = projects[index]
                    projects[index] = current.copy(
                        workspace = current.workspace.copy(treeUri = uri.toString(), folderLabel = folderLabel),
                    )
                    persistProjects()
                }
                reconnectProjectId = null
            } else {
                selectedTreeUri = uri.toString()
                selectedFolderLabel = folderLabel
            }
            folderPickerError = null
        } catch (error: Exception) {
            folderPickerError = error.message ?: "Could not keep access to that folder. Choose another folder."
            reconnectProjectId = null
        }
    }

    Surface(color = AppBg, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(ComposeWindowInsets.statusBars)
                .windowInsetsPadding(ComposeWindowInsets.navigationBars),
        ) {
            if (page == Page.PROJECTS) {
                HomeTopBar(onSettings = { activeSheet = Sheet.SETTINGS })
                ProjectsToolbar(
                    selected = projectFilter,
                    onFilter = { activeSheet = Sheet.PROJECTS },
                    onNewProject = {
                        selectedTreeUri = null
                        selectedFolderLabel = null
                        folderPickerError = null
                        activeSheet = Sheet.NEW_PROJECT
                    },
                )
                registryError?.let { error ->
                    Text(error, color = Color(0xFFFF9B8F), fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp))
                }
                LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (projects.isEmpty()) {
                        item {
                            EmptyProjects(onCreateProject = {
                                selectedTreeUri = null
                                selectedFolderLabel = null
                                folderPickerError = null
                                activeSheet = Sheet.NEW_PROJECT
                            })
                        }
                    } else {
                        items(projects, key = { it.id }) { project ->
                            val hasAccess = WorkspaceAccess.hasPersistedReadWriteGrant(context, project.workspace.treeUri)
                            ProjectGroup(
                                project = project,
                                hasFolderAccess = hasAccess,
                                onReconnectFolder = {
                                    reconnectProjectId = project.id
                                    folderPicker.launch(null)
                                },
                                onCreateConversation = {
                                    activeProject = project
                                    undoEdit = editJournal.latest(project.id)
                                    activeConversation = Conversation(title = "New conversation")
                                    sentMessages.clear()
                                    chatError = null
                                    page = Page.CHAT
                                },
                                onOpenConversation = { conversation ->
                                    activeProject = project
                                    undoEdit = editJournal.latest(project.id)
                                    activeConversation = conversation
                                    sentMessages.clear()
                                    val restoredMessages = conversationStore.messages(conversation.id)
                                    sentMessages.addAll(restoredMessages)
                                    val completedToolIds = restoredMessages.filter { it.role == "tool" }.mapNotNull { it.toolCallId }.toSet()
                                    val interruptedCalls = restoredMessages.flatMap { it.toolCalls.orEmpty() }
                                        .filter { it.id !in completedToolIds }
                                    interruptedCalls.forEach { call ->
                                        sentMessages.add(ChatMessage("tool", "Agent task was interrupted before its result was saved. Inspect the workspace and Undo panel before continuing.", call.id, call.name))
                                    }
                                    chatError = null
                                    page = Page.CHAT
                                    if (interruptedCalls.isNotEmpty()) persistActiveConversation()
                                },
                            )
                        }
                    }
                    item { Spacer(Modifier.height(18.dp)) }
                }
                MessageComposer(
                    value = draft,
                    model = selectedModel,
                    onValueChange = { draft = it },
                    onModelClick = { activeSheet = Sheet.MODELS },
                    onAddClick = { activeSheet = Sheet.ACTIONS },
                    onMicClick = { activeSheet = Sheet.ACTIONS },
                    onAgentClick = { startAgent(draft) },
                    onSend = { submitPrompt(draft) },
                )
            } else {
                ChatTopBar(
                    title = activeConversation?.title ?: activeProject?.name ?: "New conversation",
                    onBack = { page = Page.PROJECTS },
                    onInspector = { activeSheet = Sheet.INSPECTOR },
                    onMore = { activeSheet = Sheet.CONVERSATION_MENU },
                )
                ChatBody(
                    conversation = activeConversation,
                    messages = sentMessages,
                    modelConnected = providerConfig != null,
                    error = chatError,
                    generating = generationRunning,
                    pendingEdit = pendingWorkspaceEdit,
                    undoEdit = undoEdit,
                    onUndoEdit = { undoLastWorkspaceEdit() },
                    onApproveEdit = { resolveWorkspaceEdit(true) },
                    onRejectEdit = { resolveWorkspaceEdit(false) },
                    onStop = { generationJob?.cancel() },
                    onConnectModel = { activeSheet = Sheet.MODELS },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                MessageComposer(
                    value = draft,
                    model = selectedModel,
                    onValueChange = { draft = it },
                    onModelClick = { activeSheet = Sheet.MODELS },
                    onAddClick = { activeSheet = Sheet.ACTIONS },
                    onMicClick = { activeSheet = Sheet.ACTIONS },
                    onAgentClick = { startAgent(draft) },
                    onSend = { submitPrompt(draft) },
                )
            }
        }
    }

    activeSheet?.let { sheet ->
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = SheetBg,
            contentColor = TextMain,
            dragHandle = { SheetDragHandle() },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            when (sheet) {
                Sheet.NEW_PROJECT -> NewProjectSheet(
                    selectedFolderLabel = selectedFolderLabel,
                    pickerError = folderPickerError,
                    onBrowse = {
                        folderPickerError = null
                        folderPicker.launch(null)
                    },
                    onCreate = { name ->
                        val uri = selectedTreeUri?.let(Uri::parse)
                        if (uri == null || !WorkspaceAccess.hasPersistedReadWriteGrant(context, uri.toString())) {
                            folderPickerError = "Choose a folder first; ProTask needs persistent read and write access."
                        } else {
                            val label = selectedFolderLabel ?: "Selected folder"
                            val workspace = WorkspaceRepository.createProject(name, uri, label)
                            projects.add(0, Project(workspace))
                            persistProjects()
                            activeProject = projects.first()
                            selectedTreeUri = null
                            selectedFolderLabel = null
                            activeSheet = null
                        }
                    },
                    onClose = { activeSheet = null },
                )
                Sheet.QUICK_START -> NewProjectSheet(
                    quickStart = true,
                    selectedFolderLabel = selectedFolderLabel,
                    pickerError = folderPickerError,
                    onBrowse = {
                        folderPickerError = null
                        folderPicker.launch(null)
                    },
                    onCreate = { name ->
                        val uri = selectedTreeUri?.let(Uri::parse)
                        if (uri == null || !WorkspaceAccess.hasPersistedReadWriteGrant(context, uri.toString())) {
                            folderPickerError = "Choose a folder first; ProTask needs persistent read and write access."
                        } else {
                            val label = selectedFolderLabel ?: "Selected folder"
                            val workspace = WorkspaceRepository.createProject(name.ifBlank { "Quick Start" }, uri, label)
                            projects.add(0, Project(workspace))
                            persistProjects()
                            activeProject = projects.first()
                            selectedTreeUri = null
                            selectedFolderLabel = null
                            activeSheet = null
                        }
                    },
                    onClose = { activeSheet = null },
                )
                Sheet.SETTINGS -> SettingsSheet(
                    version = BuildConfig.VERSION_NAME,
                    onModels = { activeSheet = Sheet.MODELS },
                    onCustomizations = { activeSheet = Sheet.CUSTOMIZATIONS },
                    onSandbox = { activeSheet = Sheet.SANDBOX },
                    onBackup = { activeSheet = Sheet.BACKUP },
                )
                Sheet.SANDBOX -> SandboxSettingsSheet(
                    manager = sandboxManager,
                    smokeResult = sandboxSmokeResult,
                    smokeError = sandboxSmokeError,
                    smokeRunning = sandboxSmokeRunning,
                    onInstall = { sandboxManager.installUbuntu() },
                    onCancelInstall = { sandboxManager.cancelInstall() },
                    onSmokeTest = {
                        screenScope.launch {
                            sandboxSmokeRunning = true
                            sandboxSmokeResult = null
                            sandboxSmokeError = null
                            runCatching { sandboxManager.runSmokeTest() }
                                .onSuccess { sandboxSmokeResult = it }
                                .onFailure { sandboxSmokeError = it.message ?: "Ubuntu smoke test failed." }
                            sandboxSmokeRunning = false
                        }
                    },
                    onReset = {
                        screenScope.launch {
                            runCatching { sandboxManager.resetUbuntu() }
                                .onFailure { sandboxSmokeError = it.message ?: "Ubuntu reset failed." }
                            sandboxSmokeResult = null
                        }
                    },
                )
                Sheet.MODELS -> ModelsSheet(
                    selectedModel = selectedModel,
                    providerName = providerName,
                    initialConfig = providerConfig,
                    testRunning = providerCheckRunning,
                    testMessage = providerCheckMessage,
                    discoveredModels = discoveredModels,
                    onSelect = { model ->
                        selectedModel = model
                        providerConfig?.copy(modelId = model)?.let { updated -> runCatching { providerVault.save(updated) }.onSuccess { providerConfig = updated } }
                        activeSheet = null
                    },
                    onProviderName = { providerName = it },
                    onSave = { config ->
                        runCatching { providerVault.save(config) }
                            .onSuccess {
                                providerConfig = config
                                providerName = config.label
                                selectedModel = config.modelId
                                providerCheckMessage = "Encrypted provider settings saved on this device."
                                activeSheet = null
                            }
                            .onFailure { providerCheckMessage = it.message ?: "Could not save provider settings." }
                    },
                    onTest = { config ->
                        screenScope.launch {
                            providerCheckRunning = true
                            providerCheckMessage = null
                            try {
                                discoveredModels = withContext(Dispatchers.IO) { providerClient.testConnection(config) }
                                providerCheckMessage = "Connected successfully. Found ${discoveredModels.size} model(s)."
                            } catch (error: Exception) {
                                providerCheckMessage = error.message ?: "Connection test failed. Check the URL and credentials."
                            } finally {
                                providerCheckRunning = false
                            }
                        }
                    },
                    onDelete = {
                        providerVault.clear()
                        providerConfig = null
                        selectedModel = "No model connected"
                        providerCheckMessage = "Provider credentials removed from this device."
                    },
                )
                Sheet.PROJECTS -> ProjectFilterSheet(
                    selected = projectFilter,
                    onSelect = { projectFilter = it; activeSheet = null },
                )
                Sheet.INSPECTOR -> InspectorSheet()
                Sheet.WORKSPACE_FILES -> activeProject?.let { project ->
                    WorkspaceFilesSheet(
                        project = project.workspace,
                        initialPath = fileBrowserPath,
                        onNavigate = { fileBrowserPath = it },
                        onOpenFile = { path ->
                            screenScope.launch {
                                try {
                                    val text = withContext(Dispatchers.IO) { WorkspaceBridge(context, Uri.parse(project.workspace.treeUri)).readText(path) }
                                    require('\u0000' !in text) { "This looks like a binary file and cannot be edited as text." }
                                    selectedFilePath = path
                                    selectedFileOriginal = text
                                    activeSheet = Sheet.FILE_EDITOR
                                } catch (error: Exception) {
                                    chatError = error.message ?: "Could not open this workspace file."
                                }
                            }
                        },
                    )
                } ?: Text("Open a project to browse its files.", color = TextMuted, modifier = Modifier.padding(24.dp))
                Sheet.FILE_EDITOR -> {
                    val path = selectedFilePath
                    val original = selectedFileOriginal
                    if (path != null && original != null) WorkspaceFileEditorSheet(
                        path = path,
                        original = original,
                        onCancel = { activeSheet = Sheet.WORKSPACE_FILES },
                        onSave = { replacement ->
                            screenScope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val project = activeProject ?: error("No active project.")
                                        WorkspaceBridge(context, Uri.parse(project.workspace.treeUri)).writeTextIfUnchanged(path, original, replacement)
                                    }
                                    selectedFileOriginal = replacement
                                    activeSheet = Sheet.WORKSPACE_FILES
                                } catch (error: Exception) {
                                    chatError = error.message ?: "File was not saved."
                                }
                            }
                        },
                    ) else Text("No file is open.", color = TextMuted, modifier = Modifier.padding(24.dp))
                }
                Sheet.GIT -> activeProject?.let { project -> GitStatusSheet(project.workspace) } ?: Text("Open a project to inspect Git status.", color = TextMuted, modifier = Modifier.padding(24.dp))
                Sheet.BACKUP -> BackupSettingsSheet(
                    status = backupStatus,
                    onExport = { exportBackup.launch("protask-backup.json") },
                    onImport = { importBackup.launch(arrayOf("application/json", "text/json")) },
                    onDismiss = { activeSheet = Sheet.SETTINGS },
                )
                Sheet.ACTIONS -> ActionsSheet(
                    onNewProject = {
                        selectedTreeUri = null
                        selectedFolderLabel = null
                        activeSheet = Sheet.NEW_PROJECT
                    },
                    onQuickStart = {
                        selectedTreeUri = null
                        selectedFolderLabel = null
                        activeSheet = Sheet.QUICK_START
                    },
                    onModels = { activeSheet = Sheet.MODELS },
                    onFiles = { fileBrowserPath = ""; activeSheet = Sheet.WORKSPACE_FILES },
                    onGit = { activeSheet = Sheet.GIT },
                    onDismiss = { activeSheet = null },
                )
                Sheet.CUSTOMIZATIONS -> CustomizationsSheet(
                    projectName = activeProject?.name,
                    initialInstructions = activeProject?.let { conversationStore.projectInstructions(it.id) }.orEmpty(),
                    onSave = { text -> activeProject?.let { project ->
                        runCatching { conversationStore.saveProjectInstructions(project.id, text) }
                            .onFailure { chatError = it.message ?: "Could not save project instructions." }
                            .onSuccess { activeSheet = null }
                    } },
                )
                Sheet.CONVERSATION_MENU -> ConversationMenuSheet(activeConversation?.title ?: "Conversation")
            }
        }
    }
}

@Composable
private fun EmptyProjects(onCreateProject: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(top = 72.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = TextMuted, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(16.dp))
        Text("Choose a project folder", color = TextMain, fontSize = 17.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(7.dp))
        Text(
            "Projects stay in a folder you choose. ProTask remembers access across app restarts.",
            color = TextMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(Modifier.height(18.dp))
        TextButton(onClick = onCreateProject) { Text("Create your first project", color = Color(0xFFB7AEFF)) }
    }
}

@Composable
private fun HomeTopBar(onSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ProTaskMark()
        IconButton(onClick = onSettings) {
            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = TextMuted)
        }
    }
    HorizontalDivider(color = Color(0xFF19191C), thickness = 1.dp)
}

@Composable
private fun ProTaskMark() {
    Box(
        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
            .background(Brush.linearGradient(listOf(Accent, AccentBlue))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = "ProTask", tint = Color.White, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun ProjectsToolbar(selected: String, onFilter: () -> Unit, onNewProject: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(62.dp).padding(start = 22.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(selected, color = TextMuted, fontSize = 15.sp, modifier = Modifier.clickable(onClick = onFilter))
        IconButton(onClick = onFilter, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Outlined.ExpandMore, contentDescription = "Switch view", tint = TextMuted)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onFilter) {
            Icon(Icons.Outlined.FilterList, contentDescription = "Filter projects", tint = TextMuted)
        }
        IconButton(onClick = onNewProject) {
            Icon(Icons.Outlined.CreateNewFolder, contentDescription = "Create project", tint = TextMuted)
        }
    }
}

@Composable
private fun ProjectGroup(
    project: Project,
    hasFolderAccess: Boolean,
    onReconnectFolder: () -> Unit,
    onCreateConversation: () -> Unit,
    onOpenConversation: (Conversation) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 9.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(46.dp).padding(start = 22.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = TextMuted, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(project.name, color = TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (hasFolderAccess) project.workspace.folderLabel else "Folder access needed · tap to reconnect",
                    color = if (hasFolderAccess) Color(0xFF66656B) else Color(0xFFFF9B8F),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(onClick = if (hasFolderAccess) onCreateConversation else onReconnectFolder),
                )
            }
            IconButton(onClick = if (hasFolderAccess) onCreateConversation else onReconnectFolder, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = "New chat in ${project.name}", tint = TextMuted)
            }
        }
        if (project.conversations.isEmpty()) {
            Text(
                "No conversations yet",
                color = Color(0xFF66656B),
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 54.dp, top = 7.dp, bottom = 10.dp),
            )
        } else {
            project.conversations.forEach { conversation ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                        .clickable { onOpenConversation(conversation) }
                        .padding(start = 54.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(conversation.title, color = Color(0xFFB6B5BB), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(conversation.preview.ifBlank { "now" }, color = TextMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun MessageComposer(
    value: String,
    model: String,
    onValueChange: (String) -> Unit,
    onModelClick: () -> Unit,
    onAddClick: () -> Unit,
    onMicClick: () -> Unit,
    onAgentClick: () -> Unit,
    onSend: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(ComposerBg)
            .border(1.dp, Stroke, RoundedCornerShape(24.dp))
            .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 8.dp),
    ) {
        androidx.compose.foundation.text.BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
            textStyle = androidx.compose.ui.text.TextStyle(color = TextMain, fontSize = 15.sp, lineHeight = 21.sp),
            cursorBrush = SolidColor(Accent),
            minLines = 1,
            maxLines = 5,
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty()) {
                        Text("Ask anything, @ to mention, / for actions", color = TextMuted, fontSize = 15.sp)
                    }
                    innerTextField()
                }
            },
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onAddClick, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Add, contentDescription = "Attach or add", tint = TextMuted, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(
                model,
                color = if (model == "No model connected") TextMuted else Color(0xFFC5C1FF),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(20.dp)).clickable(onClick = onModelClick).padding(vertical = 8.dp),
            )
            IconButton(onClick = onMicClick, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.MicNone, contentDescription = "Voice input", tint = TextMuted, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(2.dp))
            IconButton(onClick = onAgentClick, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = "Run bounded workspace agent", tint = Color(0xFFC5C1FF), modifier = Modifier.size(19.dp))
            }
            IconButton(
                onClick = onSend,
                modifier = Modifier.size(40.dp).clip(CircleShape)
                    .background(if (value.isBlank()) SurfaceRaised else Accent),
            ) {
                Icon(Icons.Outlined.ArrowUpward, contentDescription = "Send", tint = if (value.isBlank()) TextMuted else Color.White)
            }
        }
    }
}

@Composable
private fun ChatTopBar(title: String, onBack: () -> Unit, onInspector: () -> Unit, onMore: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = TextMuted) }
        Text(title, color = TextMuted, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        IconButton(onClick = onMore) { Icon(Icons.Outlined.MoreVert, contentDescription = "Conversation menu", tint = TextMuted) }
        IconButton(onClick = onInspector) {
            Icon(Icons.Outlined.Description, contentDescription = "Open task panel", tint = TextMuted)
        }
    }
    HorizontalDivider(color = Color(0xFF19191C), thickness = 1.dp)
}

@Composable
private fun ChatBody(
    conversation: Conversation?,
    messages: List<ChatMessage>,
    modelConnected: Boolean,
    error: String?,
    generating: Boolean,
    pendingEdit: PendingWorkspaceEdit?,
    undoEdit: AppliedWorkspaceEdit?,
    onUndoEdit: () -> Unit,
    onApproveEdit: () -> Unit,
    onRejectEdit: () -> Unit,
    onStop: () -> Unit,
    onConnectModel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 24.dp, bottom = 24.dp),
    ) {
        if (conversation != null && conversation.title != "New conversation") {
            item {
                Text(
                    conversation.title,
                    color = TextMain,
                    fontSize = 16.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ComposerBg).padding(16.dp),
                )
            }
        }
        if (messages.isNotEmpty()) {
            items(messages) { message ->
                Text(
                    (if (message.role == "tool") "Workspace tool${message.toolName?.let { " · $it" } ?: ""}\n" else "") +
                        message.content.ifBlank { if (generating && message.role == "assistant") "…" else "" },
                    color = if (message.role == "tool") TextMuted else TextMain,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(if (message.role == "user") ComposerBg else Color(0xFF151518)).padding(16.dp),
                )
            }
        }
        pendingEdit?.let { edit ->
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).border(1.dp, Color(0xFF7A6840), RoundedCornerShape(18.dp)).background(Color(0xFF211E18)).padding(15.dp)) {
                    Text("Review proposed workspace edit", color = Color(0xFFFFD58C), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(edit.path, color = TextMain, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                    Text(edit.reason, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
                    Text("Before: ${edit.originalContent?.take(1200) ?: "(new file)"}", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 10.dp))
                    Text("After: ${edit.proposedContent.take(1200)}${if (edit.proposedContent.length > 1200) "…" else ""}", color = TextMain, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onRejectEdit) { Text("Deny", color = Color(0xFFFFB4AB)) }
                        Button(onClick = onApproveEdit, enabled = !generating, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Approve edit", color = Color.White) }
                    }
                }
            }
        }
        undoEdit?.let { edit ->
            item {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF1C1B25)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Changed ${edit.path}", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = onUndoEdit, enabled = !generating) { Text("Undo", color = Color(0xFFC5C1FF)) }
                }
            }
        }
        if (error != null) item {
            Text(error, color = Color(0xFFFF9B8F), fontSize = 12.sp, lineHeight = 17.sp)
        }
        if (generating) item {
            TextButton(onClick = onStop) { Text("Stop response", color = Color(0xFFFFB4AB)) }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .border(1.dp, Stroke, RoundedCornerShape(18.dp)).padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(9.dp))
                    Text("ProTask agent", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    if (modelConnected) "Send uses a streaming provider response. The sparkle button starts a bounded workspace-agent turn: reads/searches are limited and every file replacement requires your review. Arbitrary shell and Ubuntu access are not exposed." else "Connect a model to begin. Prompts are not sent until an encrypted provider configuration is saved.",
                    color = TextMuted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                )
                if (!modelConnected) {
                    TextButton(onClick = onConnectModel, contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 0.dp, top = 10.dp, end = 8.dp, bottom = 0.dp)) {
                        Text("Configure provider", color = Color(0xFFB7AEFF), fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceFilesSheet(
    project: WorkspaceProject,
    initialPath: String,
    onNavigate: (String) -> Unit,
    onOpenFile: (String) -> Unit,
) {
    val context = LocalContext.current
    var path by remember(project.id) { mutableStateOf(initialPath) }
    var entries by remember { mutableStateOf<List<WorkspaceEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    LaunchedEffect(project.treeUri, path) {
        loading = true
        error = null
        try {
            entries = withContext(Dispatchers.IO) { WorkspaceBridge(context, Uri.parse(project.treeUri)).list(path) }
            onNavigate(path)
        } catch (failure: Exception) {
            error = failure.message ?: "Could not read this folder."
        } finally {
            loading = false
        }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Text("Project files", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(project.name, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(path.ifBlank { "/" }, color = Color(0xFFC5C1FF), fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { path = path.substringBeforeLast('/', "") }, enabled = path.isNotEmpty()) { Text("Up", color = TextMuted) }
            TextButton(onClick = { path = "" }) { Text("Root", color = TextMuted) }
        }
        if (loading) Text("Loading…", color = TextMuted, fontSize = 12.sp)
        error?.let { Text(it, color = Color(0xFFFF9B8F), fontSize = 12.sp, lineHeight = 17.sp) }
        entries.filterNot { it.name.startsWith(".protask-") }.take(300).forEach { entry ->
            val child = listOf(path, entry.name).filter(String::isNotEmpty).joinToString("/")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {
                    if (entry.isDirectory) path = child else onOpenFile(child)
                }.padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (entry.isDirectory) Icons.Outlined.FolderOpen else Icons.Outlined.Description, contentDescription = null, tint = if (entry.isDirectory) Accent else TextMuted, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(entry.name, color = TextMain, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(if (entry.isDirectory) "Folder" else entry.sizeBytes?.let(::formatBytes) ?: "File", color = TextMuted, fontSize = 11.sp)
            }
        }
        Text("Text editor limit: 1 MB per file. Writes are staged, checked against the reviewed original, and saved only when you tap Save.", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun WorkspaceFileEditorSheet(path: String, original: String, onCancel: () -> Unit, onSave: (String) -> Unit) {
    var text by remember(path, original) { mutableStateOf(original) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 26.dp)) {
        Text(path, color = TextMain, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text("Review your changes before saving. If the file changed elsewhere, ProTask refuses to overwrite it.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 9.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { if (it.length <= 1_048_576) text = it },
            modifier = Modifier.fillMaxWidth().height(360.dp),
            minLines = 12,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = Stroke, focusedTextColor = TextMain, unfocusedTextColor = TextMain),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onCancel) { Text("Cancel", color = TextMuted) }
            Button(onClick = { onSave(text) }, enabled = text != original, colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Save file", color = Color.White) }
        }
    }
}

@Composable
private fun GitStatusSheet(project: WorkspaceProject) {
    val context = LocalContext.current
    val service = remember(context) { WorkspaceGitService(context) }
    val scope = rememberCoroutineScope()
    var snapshot by remember(project.id) { mutableStateOf<GitSnapshot?>(null) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var commitMessage by rememberSaveable(project.id) { mutableStateOf("") }
    var author by rememberSaveable(project.id) { mutableStateOf("ProTask user") }
    var email by rememberSaveable(project.id) { mutableStateOf("user@local") }

    fun refresh() {
        if (busy) return
        scope.launch {
            busy = true
            message = null
            try {
                snapshot = withContext(Dispatchers.IO) { service.status(project.id, Uri.parse(project.treeUri)) }
            } catch (error: Exception) {
                message = error.message ?: "Could not read Git status."
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(project.id) { refresh() }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Git status", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text(project.name, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
            }
            TextButton(onClick = { refresh() }, enabled = !busy) { Text("Refresh", color = Color(0xFFC5C1FF)) }
        }
        Text("Git runs offline on a bounded private mirror. Commit stages all unignored changed files shown and updates only this project's .git metadata; workspace files are rechecked before sync. Limits: 5,000 files, 150 MB total and 20 MB per file.", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(vertical = 10.dp))
        if (busy) Text("Scanning selected project…", color = TextMuted, fontSize = 13.sp)
        snapshot?.let { state ->
            if (!state.isRepository) {
                Text("No Git repository found. Creating a commit will initialize a .git folder in this selected workspace.", color = Color(0xFFFFD58C), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
            state.message?.let { Text(it, color = if (it.startsWith("Commit created") || it.startsWith("No changes")) Color(0xFFA9D7AE) else Color(0xFFFFD58C), fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp)) }
            if (state.changes.isNotEmpty()) {
                Text("Changed files (${state.changes.size})", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 9.dp, bottom = 5.dp))
                state.changes.forEach { change ->
                    Text("${change.status}  ${change.path}", color = if (change.status == "Conflict") Color(0xFFFF9B8F) else TextMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 3.dp))
                }
            } else if (state.isRepository) {
                Text("Working tree clean", color = Color(0xFFA9D7AE), fontSize = 13.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
            if (state.diff.isNotBlank()) {
                Text("Diff preview", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 12.dp, bottom = 5.dp))
                Text(state.diff.take(40_000), color = TextMuted, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF151518)).padding(10.dp))
            }
        }
        message?.let { Text(it, color = Color(0xFFFF9B8F), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 7.dp)) }
        Spacer(Modifier.height(12.dp))
        LabeledInput("Commit message", commitMessage, { commitMessage = it }, hint = "Describe this checkpoint")
        Spacer(Modifier.height(9.dp))
        LabeledInput("Author name", author, { author = it }, hint = "Your name")
        Spacer(Modifier.height(9.dp))
        LabeledInput("Author email", email, { email = it }, hint = "you@example.com", keyboardType = KeyboardType.Email)
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                scope.launch {
                    busy = true
                    message = null
                    try {
                        snapshot = withContext(Dispatchers.IO) { service.commit(project.id, Uri.parse(project.treeUri), commitMessage, author, email) }
                        commitMessage = ""
                    } catch (error: Exception) {
                        message = error.message ?: "Commit failed safely. Refresh and retry."
                    } finally {
                        busy = false
                    }
                }
            },
            enabled = !busy && commitMessage.isNotBlank() && snapshot?.let { !it.isRepository || it.changes.isNotEmpty() } == true,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
        ) { Text(if (busy) "Working…" else if (snapshot?.isRepository == false) "Initialize and commit" else "Commit all listed changes", color = Color.White) }
        Text("ProTask does not push or fetch. Commit is local and updates Git metadata only after safety checks.", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun BackupSettingsSheet(status: String?, onExport: () -> Unit, onImport: () -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text("Backup and restore", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Export project files, metadata, conversations, and project instructions as a portable JSON file. Restore merges history and never overwrites existing workspace files. Provider API keys, .git internals, and generated build/dependency folders are excluded. Backup is capped at 12 MB of project files and 30 MB total.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 14.dp))
        Button(onClick = onExport, modifier = Modifier.fillMaxWidth().height(47.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Export backup", color = Color.White) }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onImport, modifier = Modifier.fillMaxWidth().height(47.dp), colors = ButtonDefaults.buttonColors(containerColor = SurfaceRaised)) { Text("Restore backup", color = TextMain) }
        status?.let { Text(it, color = if (it.startsWith("Backup exported") || it.startsWith("Backup restored")) Color(0xFFA9D7AE) else Color(0xFFFF9B8F), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 12.dp)) }
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Done", color = TextMuted) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetDragHandle() {
    Box(Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(width = 36.dp, height = 4.dp).clip(CircleShape).background(Color(0xFF414146)))
    }
}

@Composable
private fun NewProjectSheet(
    quickStart: Boolean = false,
    selectedFolderLabel: String?,
    pickerError: String?,
    onBrowse: () -> Unit,
    onCreate: (String) -> Unit,
    onClose: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(if (quickStart) "Quick Start" else "") }
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
        Text(if (quickStart) "Quick Start" else "New Project", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            if (quickStart) "Choose a folder for this quick workspace."
            else "Select a folder you own. ProTask will remember its access across restarts.",
            color = TextMuted,
            fontSize = 14.sp,
            lineHeight = 20.sp,
        )
        Spacer(Modifier.height(22.dp))
        LabeledInput("Project name", name, { name = it }, hint = "e.g. ProTask Android")
        Spacer(Modifier.height(16.dp))
        Text("Project folder", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 7.dp))
        Row(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(ComposerBg).border(1.dp, Stroke, RoundedCornerShape(14.dp))
                .clickable(onClick = onBrowse).padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = if (selectedFolderLabel == null) TextMuted else Accent, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(11.dp))
            Text(
                selectedFolderLabel ?: "Tap to choose a folder",
                color = if (selectedFolderLabel == null) TextMuted else TextMain,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text("Browse", color = Color(0xFFB7AEFF), fontSize = 13.sp)
        }
        TextButton(onClick = onBrowse, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp, vertical = 5.dp)) {
            Text("Choose a different folder", color = Color(0xFFB7AEFF), fontSize = 12.sp)
        }
        Text(
            "Use the Android system picker to select or create the workspace folder. Access is limited to that folder.",
            color = TextMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        if (pickerError != null) {
            Text(pickerError, color = Color(0xFFFF8A80), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 9.dp))
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onCreate(name) },
            enabled = selectedFolderLabel != null,
            modifier = Modifier.fillMaxWidth().height(50.dp),
            shape = RoundedCornerShape(15.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
        ) { Text(if (quickStart) "Start quick session" else "Create project", color = Color.White, fontWeight = FontWeight.SemiBold) }
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Cancel", color = TextMuted) }
    }
}

@Composable
private fun LabeledInput(label: String, value: String, onValueChange: (String) -> Unit, hint: String, secret: Boolean = false, keyboardType: KeyboardType = KeyboardType.Text) {
    Column {
        Text(label, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 7.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(hint, color = Color(0xFF626168), fontSize = 14.sp) },
            singleLine = true,
            visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Accent,
                unfocusedBorderColor = Stroke,
                focusedTextColor = TextMain,
                unfocusedTextColor = TextMain,
                cursorColor = Accent,
                focusedContainerColor = ComposerBg,
                unfocusedContainerColor = ComposerBg,
            ),
        )
    }
}

@Composable
private fun SettingsSheet(version: String, onModels: () -> Unit, onCustomizations: () -> Unit, onSandbox: () -> Unit, onBackup: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 26.dp)) {
        Text("Settings", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 12.dp))
        SettingsRow("General", "App behavior and project defaults", Icons.Outlined.Tune) { }
        SettingsRow("Appearance", "Dark theme", Icons.Outlined.AutoAwesome) { }
        SettingsRow("Models", "API providers, keys and base URLs", Icons.Outlined.Search, onModels)
        SettingsRow("Local Sandbox", "Optional Ubuntu on this device", Icons.Outlined.Terminal, onSandbox)
        SettingsRow("Customizations", "Agent tools and permissions", Icons.Outlined.Lock, onCustomizations)
        SettingsRow("Backup and restore", "Portable chats and project data", Icons.Outlined.Description, onBackup)
        SettingsRow("Shortcuts", "Prototype command list", Icons.Outlined.Checklist) { }
        SettingsRow("About ProTask", "Prototype build $version", Icons.Outlined.AutoAwesome) { }
        Spacer(Modifier.height(18.dp))
        HorizontalDivider(color = Stroke)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 17.dp)) {
            ProTaskMark()
            Spacer(Modifier.width(12.dp))
            Column {
                Text("ProTask", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text("Android agent prototype · $version", color = TextMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SettingsRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable(onClick = onClick).padding(vertical = 13.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(15.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextMain, fontSize = 16.sp)
            Text(subtitle, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
        }
        Text("›", color = TextMuted, fontSize = 24.sp)
    }
}

@Composable
private fun ModelsSheet(
    selectedModel: String,
    providerName: String,
    initialConfig: ProviderConfig?,
    testRunning: Boolean,
    testMessage: String?,
    discoveredModels: List<ProviderModel>,
    onSelect: (String) -> Unit,
    onProviderName: (String) -> Unit,
    onSave: (ProviderConfig) -> Unit,
    onTest: (ProviderConfig) -> Unit,
    onDelete: () -> Unit,
) {
    var baseUrl by remember(initialConfig?.id) { mutableStateOf(initialConfig?.baseUrl.orEmpty()) }
    var apiKey by remember(initialConfig?.id) { mutableStateOf(initialConfig?.apiKey.orEmpty()) }
    var modelId by remember(initialConfig?.id) { mutableStateOf(initialConfig?.modelId.orEmpty()) }
    var providerLabel by remember(initialConfig?.id) { mutableStateOf(initialConfig?.label ?: providerName) }
    var showSaved by remember { mutableStateOf(false) }
    fun currentConfig() = ProviderConfig(
        label = providerLabel.trim().ifBlank { "My provider" },
        baseUrl = baseUrl.trim(), apiKey = apiKey.trim(), modelId = modelId.trim(),
    )

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text("Models and providers", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Use your own OpenAI-compatible endpoint. Requests go directly from this device to that provider.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
        Text("Provider protocol", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        ModelChoice("OpenAI Chat Completions", "Streaming responses and /models discovery", true) {}
        LabeledInput("Provider label", providerLabel, { providerLabel = it; onProviderName(it) }, hint = "My API")
        Spacer(Modifier.height(11.dp))
        LabeledInput("Base URL", baseUrl, { baseUrl = it }, hint = "https://api.example.com/v1", keyboardType = KeyboardType.Uri)
        Spacer(Modifier.height(11.dp))
        LabeledInput("API key", apiKey, { apiKey = it }, hint = "Stored encrypted on this device", secret = true)
        Spacer(Modifier.height(11.dp))
        LabeledInput("Model ID", modelId, { modelId = it }, hint = "e.g. model-name")
        if (discoveredModels.isNotEmpty()) {
            Spacer(Modifier.height(13.dp))
            Text("Discovered models — tap to use", color = TextMuted, fontSize = 12.sp)
            discoveredModels.take(30).forEach { model ->
                ModelChoice(model.id, "OpenAI-compatible model", model.id == selectedModel) { modelId = model.id; onSelect(model.id) }
            }
        }
        testMessage?.let {
            Text(it, color = if (it.startsWith("Connected") || it.startsWith("Encrypted") || it.startsWith("Provider credentials")) Color(0xFFA9D7AE) else Color(0xFFFF9B8F), fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(14.dp))
        Button(onClick = { onTest(currentConfig()) }, enabled = !testRunning && baseUrl.isNotBlank() && apiKey.isNotBlank(), modifier = Modifier.fillMaxWidth().height(47.dp), colors = ButtonDefaults.buttonColors(containerColor = SurfaceRaised)) {
            Text(if (testRunning) "Testing connection…" else "Test connection and find models", color = TextMain)
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onSave(currentConfig()); showSaved = true }, enabled = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelId.isNotBlank(), modifier = Modifier.fillMaxWidth().height(49.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
            Text(if (showSaved) "Save provider" else "Save encrypted provider", color = Color.White)
        }
        if (initialConfig != null) {
            TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Remove provider and API key", color = Color(0xFFFFB4AB)) }
        }
        Text("Credentials are encrypted with an Android Keystore key. ProTask has no model relay and never writes keys to the Ubuntu environment or project files. Network requests are sent to the Base URL above.", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun ModelChoice(name: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
            .background(if (selected) Color(0xFF201F2B) else Color.Transparent)
            .border(1.dp, if (selected) Color(0xFF514A83) else Stroke, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(name, color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(detail, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
        }
        if (selected) Text("✓", color = Accent, fontSize = 18.sp)
    }
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun ProjectFilterSheet(selected: String, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text("Browse", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 12.dp))
        listOf("Projects", "Recent", "Starred", "Archived").forEach { option ->
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onSelect(option) }.padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(option, color = if (option == selected) TextMain else TextMuted, modifier = Modifier.weight(1f), fontSize = 15.sp)
                if (option == selected) Text("✓", color = Accent)
            }
        }
    }
}

@Composable
private fun InspectorSheet() {
    var activeTab by rememberSaveable { mutableStateOf("Task") }
    val sections = listOf(
        "Subagents" to "0",
        "Files Changed" to "0",
        "Artifacts" to "0",
        "Uploads" to "0",
        "Background Tasks" to "0",
        "Terminals" to "0",
    )
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            listOf(
                Triple("Task", Icons.Outlined.Checklist, "Task"),
                Triple("Review", Icons.Outlined.Description, "Review"),
                Triple("Terminal", Icons.Outlined.Terminal, "Terminal"),
            ).forEach { (label, icon, tab) ->
                Box(
                    modifier = Modifier.size(43.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (activeTab == tab) SurfaceRaised else Color.Transparent)
                        .clickable { activeTab = tab },
                    contentAlignment = Alignment.Center,
                ) { Icon(icon, contentDescription = label, tint = if (activeTab == tab) TextMain else TextMuted, modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { }) { Icon(Icons.Outlined.Add, contentDescription = "Add task tool", tint = TextMuted) }
        }
        HorizontalDivider(color = Color(0xFF1C1C20), modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
        when (activeTab) {
            "Task" -> sections.forEach { (name, count) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, color = TextMuted, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(count, color = TextMuted, fontSize = 13.sp)
                    Text("  ›", color = TextMuted, fontSize = 18.sp)
                }
                HorizontalDivider(color = Color(0xFF1C1C20))
            }
            "Review" -> Box(Modifier.fillMaxWidth().height(280.dp), contentAlignment = Alignment.Center) {
                Text("No changes to review", color = TextMuted, fontSize = 14.sp)
            }
            else -> Column(Modifier.fillMaxWidth().height(280.dp).padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Terminals", color = TextMain, fontSize = 15.sp)
                    Spacer(Modifier.width(12.dp))
                    Text("Project  ⌄", color = TextMuted, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(SurfaceRaised).padding(horizontal = 9.dp, vertical = 6.dp))
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Outlined.Add, contentDescription = "New terminal", tint = TextMuted)
                }
                Spacer(Modifier.height(18.dp))
                Text("bash-5.3$  ▍", color = TextMuted, fontSize = 14.sp)
            }
        }
        Text("Task tools are visual placeholders in this prototype.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 14.dp))
    }
}

@Composable
private fun ActionsSheet(onNewProject: () -> Unit, onQuickStart: () -> Unit, onModels: () -> Unit, onFiles: () -> Unit, onGit: () -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text("Actions", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 12.dp))
        ActionRow("New project", "Create a workspace", Icons.Outlined.CreateNewFolder) { onNewProject() }
        ActionRow("Quick Start", "Start with a temporary project", Icons.Outlined.AutoAwesome) { onQuickStart() }
        ActionRow("Browse project files", "Read and edit text files with conflict checks", Icons.Outlined.FolderOpen) { onFiles() }
        ActionRow("Git status and commit", "Offline repository status, diff and commit", Icons.Outlined.Terminal) { onGit() }
        ActionRow("Attach files", "Attach workspace files to a prompt", Icons.Outlined.AttachFile) { onDismiss() }
        ActionRow("Choose model", "Select a provider or model", Icons.Outlined.Search) { onModels() }
    }
}

@Composable
private fun ActionRow(title: String, subtitle: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = TextMain, fontSize = 15.sp)
            Text(subtitle, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun CustomizationsSheet(projectName: String?, initialInstructions: String, onSave: (String) -> Unit) {
    var instructions by remember(initialInstructions) { mutableStateOf(initialInstructions) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).padding(bottom = 30.dp)) {
        Text("Project instructions", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text(projectName?.let { "Instructions for $it are included with future bounded agent turns." } ?: "Open a project to edit its instructions.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 7.dp, bottom = 16.dp))
        OutlinedTextField(
            value = instructions,
            onValueChange = { if (it.length <= 20_000) instructions = it },
            enabled = projectName != null,
            modifier = Modifier.fillMaxWidth().height(220.dp),
            placeholder = { Text("Coding conventions, build commands, architecture notes…") },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = Stroke, focusedTextColor = TextMain, unfocusedTextColor = TextMain),
        )
        Text("Stored locally with conversation history. API keys and provider settings are not exported with project instructions.", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(14.dp))
        Button(onClick = { onSave(instructions) }, enabled = projectName != null, modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Text("Save instructions", color = Color.White) }
    }
}

@Composable
private fun ConversationMenuSheet(title: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text(title, color = TextMuted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 12.dp))
        ActionRow("Rename", "Change conversation title", Icons.Outlined.Tune) { }
        ActionRow("Pin", "Keep this conversation nearby", Icons.Outlined.Checklist) { }
        ActionRow("Archive", "Move it out of the project list", Icons.Outlined.FolderOpen) { }
        HorizontalDivider(color = Stroke, modifier = Modifier.padding(vertical = 7.dp))
        ActionRow("Copy", "Copy link or conversation", Icons.Outlined.Description) { }
        Text("Conversation actions are visual placeholders in this prototype.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp))
    }
}
