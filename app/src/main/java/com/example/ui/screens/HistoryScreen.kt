package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.database.ConversationEntity
import com.example.core.database.ProjectEntity
import com.example.ui.theme.LocalStudioColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    activeChats: List<ConversationEntity>,
    archivedChats: List<ConversationEntity>,
    activeProjects: List<ProjectEntity>,
    archivedProjects: List<ProjectEntity>,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onOpenChat: (String) -> Unit,
    onRenameChat: (String, String) -> Unit,
    onArchiveChat: (String, Boolean) -> Unit,
    onDeleteChat: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onArchiveProject: (String, Boolean) -> Unit,
    onDeleteProject: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 Active, 1 Archived, 2 Projects
    var query by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteChatTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var deleteProjTarget by remember { mutableStateOf<ProjectEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = { Text("Chat & Project History", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("history_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    TextButton(onClick = onNewChat, modifier = Modifier.testTag("history_new_button")) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search chats or projects…") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("history_search_input")
            )

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Active (${activeChats.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Archived (${archivedChats.size})") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Projects (${activeProjects.size + archivedProjects.size})") })
            }

            when (selectedTab) {
                0, 1 -> {
                    val source = if (selectedTab == 0) activeChats else archivedChats
                    val filtered = source.filter {
                        query.isBlank() || it.title.contains(query, ignoreCase = true) ||
                            it.lastMessagePreview.contains(query, ignoreCase = true)
                    }
                    if (filtered.isEmpty()) {
                        EmptyHistoryState(
                            icon = Icons.Outlined.ChatBubbleOutline,
                            title = if (selectedTab == 0) "No active conversations" else "No archived conversations",
                            subtitle = if (selectedTab == 0) "Start a new chat with Maya to see it here." else "Archived chats remain safely stored until restored."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { convo ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, LocalStudioColors.current.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenChat(convo.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(convo.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (convo.lastMessagePreview.isNotBlank()) {
                                                Text(convo.lastMessagePreview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            Text(
                                                "${convo.modelId} · ${convo.messageCount} msgs · ${dateFmt.format(Date(convo.updatedAt))}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = LocalStudioColors.current.mutedText
                                            )
                                        }
                                        IconButton(onClick = { renameTarget = convo; renameText = convo.title }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Rename chat")
                                        }
                                        IconButton(onClick = { onArchiveChat(convo.id, !convo.isArchived) }) {
                                            Icon(
                                                if (convo.isArchived) Icons.Outlined.RestoreFromTrash else Icons.Outlined.Archive,
                                                contentDescription = if (convo.isArchived) "Restore chat" else "Archive chat"
                                            )
                                        }
                                        IconButton(onClick = { deleteChatTarget = convo }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete chat", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    val all = (activeProjects + archivedProjects).filter {
                        query.isBlank() || it.name.contains(query, ignoreCase = true) ||
                            it.packageName.contains(query, ignoreCase = true)
                    }
                    if (all.isEmpty()) {
                        EmptyHistoryState(
                            icon = Icons.Outlined.FolderOpen,
                            title = "No saved projects",
                            subtitle = "Create a project inside the Coding Workspace."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(all, key = { it.id }) { proj ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, LocalStudioColors.current.border),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenProject(proj.id) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Outlined.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(proj.name + if (proj.isArchived) " (Archived)" else "", style = MaterialTheme.typography.titleMedium)
                                            Text("${proj.packageName} · ${proj.projectType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Status: ${proj.lastBuildStatus} · ${dateFmt.format(Date(proj.updatedAt))}", style = MaterialTheme.typography.labelSmall, color = LocalStudioColors.current.mutedText)
                                        }
                                        IconButton(onClick = { onArchiveProject(proj.id, !proj.isArchived) }) {
                                            Icon(
                                                if (proj.isArchived) Icons.Outlined.RestoreFromTrash else Icons.Outlined.Archive,
                                                contentDescription = if (proj.isArchived) "Restore project" else "Archive project"
                                            )
                                        }
                                        IconButton(onClick = { deleteProjTarget = proj }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete project", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { convo ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Chat") },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    onRenameChat(convo.id, renameText)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    deleteChatTarget?.let { convo ->
        AlertDialog(
            onDismissRequest = { deleteChatTarget = null },
            title = { Text("Delete Conversation?") },
            text = { Text("Permanently remove '${convo.title}' and its local messages?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteChat(convo.id)
                    deleteChatTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteChatTarget = null }) { Text("Cancel") } }
        )
    }

    deleteProjTarget?.let { proj ->
        AlertDialog(
            onDismissRequest = { deleteProjTarget = null },
            title = { Text("Delete Project?") },
            text = { Text("Delete '${proj.name}' and all its workspace files? This cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProject(proj.id)
                    deleteProjTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteProjTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EmptyHistoryState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(24.dp)) {
            Icon(icon, contentDescription = null, tint = LocalStudioColors.current.mutedText)
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
