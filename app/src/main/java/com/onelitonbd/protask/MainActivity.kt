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
import com.onelitonbd.protask.sandbox.PRootSandboxManager
import com.onelitonbd.protask.sandbox.SandboxSettingsSheet
import com.onelitonbd.protask.sandbox.UbuntuInstallWorker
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

private data class Conversation(val title: String, val preview: String = "")
private data class Project(
    val workspace: WorkspaceProject,
    val conversations: List<Conversation> = emptyList(),
) {
    val id: String get() = workspace.id
    val name: String get() = workspace.name
}
private enum class Page { PROJECTS, CHAT }
private enum class Sheet { NEW_PROJECT, QUICK_START, SETTINGS, SANDBOX, MODELS, PROJECTS, INSPECTOR, ACTIONS, CUSTOMIZATIONS, CONVERSATION_MENU }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProTaskApp() {
    val context = LocalContext.current
    val repository = remember(context) { WorkspaceRepository(context) }
    val sandboxManager = remember(context) { PRootSandboxManager(context) }
    val screenScope = rememberCoroutineScope()
    var sandboxSmokeResult by rememberSaveable { mutableStateOf<String?>(null) }
    var sandboxSmokeError by rememberSaveable { mutableStateOf<String?>(null) }
    var sandboxSmokeRunning by remember { mutableStateOf(false) }
    val projects = remember(repository) {
        mutableStateListOf<Project>().apply {
            addAll(repository.loadProjects().map(::Project))
        }
    }
    var page by rememberSaveable { mutableStateOf(Page.PROJECTS) }
    var activeProject by remember { mutableStateOf(projects.firstOrNull()) }
    var activeConversation by remember { mutableStateOf<Conversation?>(null) }
    var activeSheet by remember { mutableStateOf<Sheet?>(null) }
    var selectedModel by rememberSaveable { mutableStateOf("No model connected") }
    var providerName by rememberSaveable { mutableStateOf("OpenAI-compatible") }
    var draft by rememberSaveable { mutableStateOf("") }
    var projectFilter by rememberSaveable { mutableStateOf("Projects") }
    var selectedTreeUri by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedFolderLabel by rememberSaveable { mutableStateOf<String?>(null) }
    var folderPickerError by rememberSaveable { mutableStateOf<String?>(null) }
    var registryError by rememberSaveable { mutableStateOf<String?>(null) }
    var reconnectProjectId by remember { mutableStateOf<String?>(null) }
    val sentMessages = remember { mutableStateListOf<String>() }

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
                                    activeConversation = Conversation("New conversation")
                                    sentMessages.clear()
                                    page = Page.CHAT
                                },
                                onOpenConversation = { conversation ->
                                    activeProject = project
                                    activeConversation = conversation
                                    sentMessages.clear()
                                    page = Page.CHAT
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
                    onSend = {
                        val message = draft.trim()
                        if (message.isNotEmpty()) {
                            val project = activeProject ?: projects.firstOrNull()
                            if (project == null) {
                                activeSheet = Sheet.NEW_PROJECT
                            } else {
                                activeProject = project
                                activeConversation = Conversation(message, "now")
                                sentMessages.clear()
                                sentMessages.add(message)
                                draft = ""
                                page = Page.CHAT
                            }
                        }
                    },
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
                    modelConnected = selectedModel != "No model connected",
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
                    onSend = {
                        val message = draft.trim()
                        if (message.isNotEmpty()) {
                            sentMessages.add(message)
                            draft = ""
                        }
                    },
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
                    onSelect = { model -> selectedModel = model; activeSheet = null },
                    onProviderName = { providerName = it },
                )
                Sheet.PROJECTS -> ProjectFilterSheet(
                    selected = projectFilter,
                    onSelect = { projectFilter = it; activeSheet = null },
                )
                Sheet.INSPECTOR -> InspectorSheet()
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
                    onDismiss = { activeSheet = null },
                )
                Sheet.CUSTOMIZATIONS -> CustomizationsSheet()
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
            Spacer(Modifier.width(3.dp))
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
    messages: List<String>,
    modelConnected: Boolean,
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
                Text(message, color = TextMain, fontSize = 16.sp, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(ComposerBg).padding(16.dp))
            }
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
                    if (modelConnected) "Provider selected for the UI preview. This build does not send API requests yet; agent execution will be enabled in a later build." else "Connect a model to begin. This prototype shows the workspace and agent workflow UI; it does not send prompts to a provider yet.",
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
private fun SettingsSheet(version: String, onModels: () -> Unit, onCustomizations: () -> Unit, onSandbox: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 26.dp)) {
        Text("Settings", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 12.dp))
        SettingsRow("General", "App behavior and project defaults", Icons.Outlined.Tune) { }
        SettingsRow("Appearance", "Dark theme", Icons.Outlined.AutoAwesome) { }
        SettingsRow("Models", "API providers, keys and base URLs", Icons.Outlined.Search, onModels)
        SettingsRow("Local Sandbox", "Optional Ubuntu on this device", Icons.Outlined.Terminal, onSandbox)
        SettingsRow("Customizations", "Agent tools and permissions", Icons.Outlined.Lock, onCustomizations)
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
    onSelect: (String) -> Unit,
    onProviderName: (String) -> Unit,
) {
    var baseUrl by rememberSaveable { mutableStateOf("") }
    var apiKey by rememberSaveable { mutableStateOf("") }
    var modelId by rememberSaveable { mutableStateOf("") }
    var showSaved by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text("Models", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Bring your own provider. Nothing is sent in this prototype.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
        Text("Available in prototype", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        ModelChoice("No model connected", "UI preview only", selectedModel == "No model connected") { onSelect("No model connected") }
        ModelChoice("OpenAI-compatible", "Your endpoint · key · model ID", selectedModel == "OpenAI-compatible") {
            onSelect("OpenAI-compatible")
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = Stroke)
        Spacer(Modifier.height(15.dp))
        Text("Custom provider", color = TextMain, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(12.dp))
        LabeledInput("Provider label", providerName, onProviderName, hint = "My API")
        Spacer(Modifier.height(12.dp))
        LabeledInput("Base URL", baseUrl, { baseUrl = it }, hint = "https://api.example.com/v1", keyboardType = KeyboardType.Uri)
        Spacer(Modifier.height(12.dp))
        LabeledInput("API key", apiKey, { apiKey = it }, hint = "Paste a provider key", secret = true)
        Spacer(Modifier.height(12.dp))
        LabeledInput("Model ID", modelId, { modelId = it }, hint = "e.g. model-name")
        Spacer(Modifier.height(8.dp))
        Text("Prototype note: these values stay on screen only and are not persisted or used for requests yet.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { showSaved = true },
            modifier = Modifier.fillMaxWidth().height(49.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Accent),
        ) { Text(if (showSaved) "Saved for this preview" else "Save provider preview", color = Color.White) }
        if (selectedModel != "No model connected") {
            TextButton(onClick = { onSelect("OpenAI-compatible") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Use OpenAI-compatible preview", color = Color(0xFFC5C1FF))
            }
        }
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
private fun ActionsSheet(onNewProject: () -> Unit, onQuickStart: () -> Unit, onModels: () -> Unit, onDismiss: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
        Text("Actions", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 12.dp))
        ActionRow("New project", "Create a workspace", Icons.Outlined.CreateNewFolder) { onNewProject() }
        ActionRow("Quick Start", "Start with a temporary project", Icons.Outlined.AutoAwesome) { onQuickStart() }
        ActionRow("Attach files", "File picker coming in a later build", Icons.Outlined.AttachFile) { onDismiss() }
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
private fun CustomizationsSheet() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 30.dp)) {
        Text("Customizations", color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        Text("Agent behavior will be configurable as the runtime is added.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp, bottom = 20.dp))
        ActionRow("Permission mode", "Ask before making changes", Icons.Outlined.Lock) { }
        ActionRow("Project instructions", "AGENTS.md support planned", Icons.Outlined.Description) { }
        ActionRow("Tools", "Files · terminal · Git", Icons.Outlined.Terminal) { }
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
