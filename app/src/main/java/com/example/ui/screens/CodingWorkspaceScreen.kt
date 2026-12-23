package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.FormatIndentIncrease
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.MenuOpen
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.R
import com.example.core.database.ProjectEntity
import com.example.core.workspace.AiFileProposal
import com.example.core.workspace.ContentSearchHit
import com.example.core.workspace.WorkspaceNode
import com.example.ui.components.SyntaxHighlighter
import com.example.ui.state.EditorTab
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors
import kotlinx.coroutines.launch
import java.io.File
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodingWorkspaceScreen(
    activeProject: ProjectEntity?,
    projects: List<ProjectEntity>,
    tree: List<WorkspaceNode>,
    openTabs: List<EditorTab>,
    activeTabPath: String?,
    searchHits: List<ContentSearchHit>,
    aiProposals: List<AiFileProposal>,
    isAiCodingBusy: Boolean,
    editorFontSizeSp: Float,
    editorWordWrap: Boolean,
    onBack: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenPreview: () -> Unit,
    onSelectProject: (String) -> Unit,
    onCreateProject: (String, String, String) -> Unit,
    onDuplicateProject: (ProjectEntity) -> Unit,
    onArchiveProject: (String, Boolean) -> Unit,
    onDeleteProject: (String) -> Unit,
    onOpenFile: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onUpdateContent: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onFormat: () -> Unit,
    onReplace: (String, String) -> Unit,
    onCreateFile: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRenameEntry: (String, String) -> Unit,
    onCopyEntry: (String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onImportAssetBytes: (String, ByteArray) -> Unit,
    onSearchCode: (String) -> Unit,
    onRequestAiEdit: (String) -> Unit,
    onApplyProposal: (AiFileProposal) -> Unit,
    onDismissProposals: () -> Unit,
    onExportZip: suspend () -> Result<File>,
    onImportZip: (String, InputStream) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val studioColors = LocalStudioColors.current

    var showExplorerSheet by remember { mutableStateOf(false) }
    var showProjectPicker by remember { mutableStateOf(false) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showReplaceDialog by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var highlightMode by remember { mutableStateOf(false) }
    var renameNode by remember { mutableStateOf<WorkspaceNode?>(null) }
    var deleteNode by remember { mutableStateOf<WorkspaceNode?>(null) }
    var deleteProjTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val imageImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
                    val name = "assets/img_${System.currentTimeMillis()}.jpg"
                    onImportAssetBytes(name, bytes)
                }
            }
        }
    )
    val fileImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching
                    val rawName = uri.lastPathSegment?.substringAfterLast('/')?.replace(Regex("[^A-Za-z0-9._-]"), "_")
                        ?: "imported_${System.currentTimeMillis()}.txt"
                    onImportAssetBytes("imported/$rawName", bytes)
                }
            }
        }
    )
    val zipImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            if (uri != null) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.let { stream ->
                        val title = uri.lastPathSegment?.substringAfterLast('/')?.removeSuffix(".zip") ?: "Imported ZIP"
                        onImportZip(title, stream)
                    }
                }
            }
        }
    )

    val activeTab = openTabs.firstOrNull { it.relativePath == activeTabPath }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("workspace_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = {
                    Box {
                        Column(modifier = Modifier.clickable { showProjectPicker = true }) {
                            Text(
                                text = activeProject?.name ?: "Coding Workspace",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = activeProject?.packageName ?: "Tap to switch project",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        DropdownMenu(expanded = showProjectPicker, onDismissRequest = { showProjectPicker = false }) {
                            projects.forEach { proj ->
                                DropdownMenuItem(
                                    text = { Text("${proj.name} (${if (proj.projectType == "WEB_PREVIEW") "Web" else "Android"})") },
                                    onClick = { showProjectPicker = false; onSelectProject(proj.id) }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("New Project") },
                                leadingIcon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                                onClick = { showProjectPicker = false; showNewProjectDialog = true }
                            )
                            activeProject?.let { proj ->
                                DropdownMenuItem(
                                    text = { Text("Duplicate Active") },
                                    leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                    onClick = { showProjectPicker = false; onDuplicateProject(proj) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Archive Active") },
                                    leadingIcon = { Icon(Icons.Outlined.Archive, contentDescription = null) },
                                    onClick = { showProjectPicker = false; onArchiveProject(proj.id, true) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Active") },
                                    leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = { showProjectPicker = false; deleteProjTarget = proj }
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenPreview, modifier = Modifier.testTag("workspace_preview_button")) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = "Open Phone Preview", tint = studioColors.success)
                    }
                    IconButton(onClick = onOpenTerminal, modifier = Modifier.testTag("workspace_terminal_button")) {
                        Icon(Icons.Outlined.Terminal, contentDescription = "Open Terminal")
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                onExportZip().fold(
                                    onSuccess = { zipFile ->
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", zipFile)
                                        val send = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/zip"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(send, "Export Project ZIP"))
                                        onNotify("Exported ${zipFile.name} (${zipFile.length() / 1024} KB)")
                                    },
                                    onFailure = { onNotify("ZIP export failed: ${it.message}") }
                                )
                            }
                        },
                        modifier = Modifier.testTag("export_zip_button")
                    ) {
                        Icon(Icons.Outlined.FolderZip, contentDescription = "Export project as ZIP")
                    }
                }
            )
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            val isWide = maxWidth >= 700.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (isWide) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(0.5.dp, studioColors.border),
                        modifier = Modifier
                            .width(260.dp)
                            .fillMaxHeight()
                    ) {
                        ExplorerPanel(
                            tree = tree,
                            activePath = activeTabPath,
                            onSelectFile = onOpenFile,
                            onNewFile = { showNewFileDialog = true },
                            onNewFolder = { showNewFolderDialog = true },
                            onImportImage = { imageImporter.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            onImportFile = { fileImporter.launch(arrayOf("*/*")) },
                            onImportZip = { zipImporter.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                            onSearchCode = { showSearchSheet = true },
                            onRename = { renameNode = it },
                            onCopy = { onCopyEntry(it.relativePath) },
                            onDelete = { deleteNode = it }
                        )
                    }
                }

                // Main Editor column
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Editor toolbar
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!isWide) {
                                IconButton(onClick = { showExplorerSheet = true }, modifier = Modifier.testTag("open_explorer_button")) {
                                    Icon(Icons.Outlined.MenuOpen, contentDescription = "Open project explorer")
                                }
                            }
                            IconButton(onClick = { showAiSheet = true }, modifier = Modifier.testTag("ai_code_edit_button")) {
                                Icon(Icons.Outlined.AutoAwesome, contentDescription = "AI code assistant", tint = MaterialTheme.colorScheme.secondary)
                            }
                            IconButton(onClick = onSave, enabled = activeTab != null, modifier = Modifier.testTag("save_file_button")) {
                                Icon(
                                    Icons.Outlined.Save,
                                    contentDescription = "Save file",
                                    tint = if (activeTab?.isDirty == true) studioColors.warning else MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(onClick = onUndo, enabled = (activeTab?.undoStack?.isNotEmpty() == true)) {
                                Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                            }
                            IconButton(onClick = onRedo, enabled = (activeTab?.redoStack?.isNotEmpty() == true)) {
                                Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                            }
                            IconButton(onClick = { showReplaceDialog = true }, enabled = activeTab != null) {
                                Icon(Icons.Outlined.FindReplace, contentDescription = "Search and replace")
                            }
                            IconButton(onClick = onFormat, enabled = activeTab != null) {
                                Icon(Icons.Outlined.FormatIndentIncrease, contentDescription = "Format code")
                            }
                            TextButton(onClick = { highlightMode = !highlightMode }) {
                                Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (highlightMode) "Edit" else "Highlight")
                            }
                        }
                    }

                    // File Tabs bar
                    if (openTabs.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(openTabs, key = { it.relativePath }) { tab ->
                                val selected = tab.relativePath == activeTabPath
                                Surface(
                                    onClick = { onOpenFile(tab.relativePath) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else studioColors.borderSubtle
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = tab.fileName + if (tab.isDirty) " •" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (tab.isDirty) studioColors.warning else MaterialTheme.colorScheme.onSurface
                                        )
                                        IconButton(onClick = { onCloseTab(tab.relativePath) }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "Close tab", modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = studioColors.borderSubtle)

                    // Code Editor area with line numbers
                    if (activeTab == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Outlined.Code, contentDescription = null, tint = studioColors.mutedText)
                                Text("Select a file from the Project Explorer", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(onClick = { showExplorerSheet = true }) { Text("Browse Project Files") }
                            }
                        }
                    } else {
                        val lines = remember(activeTab.content) { activeTab.content.lines() }
                        val vScroll = rememberScrollState()
                        val hScroll = rememberScrollState()

                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(studioColors.codeBackground)
                                .verticalScroll(vScroll)
                                .padding(vertical = 10.dp)
                        ) {
                            // Line numbers gutter
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 10.dp)
                                    .background(studioColors.codeBackground),
                                horizontalAlignment = Alignment.End
                            ) {
                                lines.indices.forEach { idx ->
                                    Text(
                                        text = "${idx + 1}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = editorFontSizeSp.sp,
                                        lineHeight = (editorFontSizeSp * 1.45f).sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (editorWordWrap) Modifier else Modifier.horizontalScroll(hScroll))
                                    .padding(end = 16.dp)
                            ) {
                                if (highlightMode) {
                                    val annotated = remember(activeTab.content, activeTab.extension) {
                                        SyntaxHighlighter.highlight(activeTab.content, activeTab.extension)
                                    }
                                    Text(
                                        text = annotated,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontSize = editorFontSizeSp.sp,
                                        lineHeight = (editorFontSizeSp * 1.45f).sp,
                                        color = Color(0xFFE2E8F0)
                                    )
                                } else {
                                    BasicTextField(
                                        value = activeTab.content,
                                        onValueChange = onUpdateContent,
                                        textStyle = TextStyle(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontSize = editorFontSizeSp.sp,
                                            lineHeight = (editorFontSizeSp * 1.45f).sp,
                                            color = Color(0xFFE2E8F0)
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("code_editor_textfield")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Explorer Modal Sheet (compact screens)
    if (showExplorerSheet) {
        ModalBottomSheet(onDismissRequest = { showExplorerSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Box(Modifier.fillMaxWidth().height(480.dp)) {
                ExplorerPanel(
                    tree = tree,
                    activePath = activeTabPath,
                    onSelectFile = { onOpenFile(it); showExplorerSheet = false },
                    onNewFile = { showNewFileDialog = true },
                    onNewFolder = { showNewFolderDialog = true },
                    onImportImage = { imageImporter.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onImportFile = { fileImporter.launch(arrayOf("*/*")) },
                    onImportZip = { zipImporter.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                    onSearchCode = { showSearchSheet = true },
                    onRename = { renameNode = it },
                    onCopy = { onCopyEntry(it.relativePath) },
                    onDelete = { deleteNode = it }
                )
            }
        }
    }

    // AI Coding Assistant Sheet (applies REAL file changes with backup!)
    if (showAiSheet) {
        var prompt by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showAiSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("AI Coding Assistant", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Ask Maya to create, fix, or refactor project files. Proposed edits are saved with automatic backup snapshots before modifying disk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Describe code change…") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ai_code_prompt_input")
                )
                Button(
                    onClick = { onRequestAiEdit(prompt) },
                    enabled = prompt.isNotBlank() && !isAiCodingBusy,
                    modifier = Modifier.fillMaxWidth().testTag("ai_generate_changes_button")
                ) {
                    if (isAiCodingBusy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Generate File Changes")
                }

                if (aiProposals.isNotEmpty()) {
                    Text("Proposed Changes (${aiProposals.size})", style = MaterialTheme.typography.titleSmall)
                    aiProposals.forEach { prop ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("${prop.action}: ${prop.relativePath}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                if (prop.explanation.isNotBlank()) Text(prop.explanation, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onApplyProposal(prop) }) { Text("Apply to File") }
                                    TextButton(onClick = onDismissProposals) { Text("Dismiss All") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Search in Source Code Sheet
    if (showSearchSheet) {
        var q by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showSearchSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(20.dp).height(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Search Inside Source Code", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Symbol or text…") }, modifier = Modifier.weight(1f))
                    Button(onClick = { onSearchCode(q) }) { Text("Search") }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(searchHits) { hit ->
                        Surface(
                            onClick = { onOpenFile(hit.relativePath); showSearchSheet = false },
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text("${hit.relativePath}:${hit.lineNumber}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(hit.linePreview, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        var name by remember { mutableStateOf("") }
        var pkg by remember { mutableStateOf("com.maya.myapp") }
        var isWeb by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text("New Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Project Name") }, singleLine = true)
                    OutlinedTextField(value = pkg, onValueChange = { pkg = it }, label = { Text("Package Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { isWeb = false }, modifier = Modifier.weight(1f)) {
                            Text(if (!isWeb) "✓ Android" else "Android")
                        }
                        OutlinedButton(onClick = { isWeb = true }, modifier = Modifier.weight(1f)) {
                            Text(if (isWeb) "✓ Web" else "Web")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateProject(name, pkg, if (isWeb) "WEB_PREVIEW" else "ANDROID_COMPOSE")
                    showNewProjectDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewProjectDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNewFileDialog) {
        var path by remember { mutableStateOf("app/src/main/java/NewFile.kt") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("Create File") },
            text = { OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("Relative path") }, singleLine = true) },
            confirmButton = { Button(onClick = { onCreateFile(path); showNewFileDialog = false }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") } }
        )
    }

    if (showNewFolderDialog) {
        var path by remember { mutableStateOf("assets") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = { OutlinedTextField(value = path, onValueChange = { path = it }, label = { Text("Relative folder path") }, singleLine = true) },
            confirmButton = { Button(onClick = { onCreateFolder(path); showNewFolderDialog = false }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    if (showReplaceDialog) {
        var find by remember { mutableStateOf("") }
        var repl by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReplaceDialog = false },
            title = { Text("Search & Replace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = find, onValueChange = { find = it }, label = { Text("Find") }, singleLine = true)
                    OutlinedTextField(value = repl, onValueChange = { repl = it }, label = { Text("Replace with") }, singleLine = true)
                }
            },
            confirmButton = { Button(onClick = { onReplace(find, repl); showReplaceDialog = false }) { Text("Replace All") } },
            dismissButton = { TextButton(onClick = { showReplaceDialog = false }) { Text("Cancel") } }
        )
    }

    renameNode?.let { node ->
        var next by remember(node) { mutableStateOf(node.relativePath) }
        AlertDialog(
            onDismissRequest = { renameNode = null },
            title = { Text("Rename / Move") },
            text = { OutlinedTextField(value = next, onValueChange = { next = it }, singleLine = true) },
            confirmButton = { Button(onClick = { onRenameEntry(node.relativePath, next); renameNode = null }) { Text("Apply") } },
            dismissButton = { TextButton(onClick = { renameNode = null }) { Text("Cancel") } }
        )
    }

    deleteNode?.let { node ->
        AlertDialog(
            onDismissRequest = { deleteNode = null },
            title = { Text("Delete ${node.name}?") },
            text = { Text("Remove '${node.relativePath}' from the project workspace?") },
            confirmButton = { Button(onClick = { onDeleteEntry(node.relativePath); deleteNode = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteNode = null }) { Text("Cancel") } }
        )
    }

    deleteProjTarget?.let { proj ->
        AlertDialog(
            onDismissRequest = { deleteProjTarget = null },
            title = { Text("Delete Project?") },
            text = { Text("Permanently delete '${proj.name}' and all its files?") },
            confirmButton = { Button(onClick = { onDeleteProject(proj.id); deleteProjTarget = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleteProjTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ExplorerPanel(
    tree: List<WorkspaceNode>,
    activePath: String?,
    onSelectFile: (String) -> Unit,
    onNewFile: () -> Unit,
    onNewFolder: () -> Unit,
    onImportImage: () -> Unit,
    onImportFile: () -> Unit,
    onImportZip: () -> Unit,
    onSearchCode: () -> Unit,
    onRename: (WorkspaceNode) -> Unit,
    onCopy: (WorkspaceNode) -> Unit,
    onDelete: (WorkspaceNode) -> Unit
) {
    var filter by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Project Explorer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row {
                IconButton(onClick = onNewFile) { Icon(Icons.Outlined.NoteAdd, contentDescription = "New file", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = onNewFolder) { Icon(Icons.Outlined.CreateNewFolder, contentDescription = "New folder", modifier = Modifier.size(18.dp)) }
                IconButton(onClick = onSearchCode) { Icon(Icons.Outlined.Search, contentDescription = "Search in code", modifier = Modifier.size(18.dp)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onImportImage, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Img", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(onClick = onImportFile, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("File", style = MaterialTheme.typography.labelSmall)
            }
            OutlinedButton(onClick = onImportZip, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                Icon(Icons.Outlined.FolderZip, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("ZIP", style = MaterialTheme.typography.labelSmall)
            }
        }
        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text("Filter files…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val shown = tree.filter { filter.isBlank() || it.relativePath.contains(filter, ignoreCase = true) }
            items(shown, key = { it.relativePath }) { node ->
                val isSelected = node.relativePath == activePath
                var rowMenu by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else Color.Transparent, RoundedCornerShape(8.dp))
                        .clickable { if (!node.isDirectory) onSelectFile(node.relativePath) }
                        .padding(start = (6 + node.depth * 12).dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (node.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description,
                        contentDescription = null,
                        tint = if (node.isDirectory) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = node.name,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        IconButton(onClick = { rowMenu = true }) {
                            Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = "File actions", modifier = Modifier.size(15.dp))
                        }
                        DropdownMenu(expanded = rowMenu, onDismissRequest = { rowMenu = false }) {
                            DropdownMenuItem(text = { Text("Rename / Move") }, onClick = { rowMenu = false; onRename(node) })
                            DropdownMenuItem(text = { Text("Duplicate") }, onClick = { rowMenu = false; onCopy(node) })
                            DropdownMenuItem(text = { Text("Delete") }, onClick = { rowMenu = false; onDelete(node) })
                        }
                    }
                }
            }
        }
    }
}
