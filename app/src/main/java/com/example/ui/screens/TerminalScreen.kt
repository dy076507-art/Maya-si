package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.builder.ProjectValidationResult
import com.example.core.builder.ToolchainReport
import com.example.core.database.BuildRecordEntity
import com.example.core.database.ProjectEntity
import com.example.core.database.TerminalSessionEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TerminalScreen(
    activeProject: ProjectEntity?,
    history: List<TerminalSessionEntity>,
    buildRecords: List<BuildRecordEntity>,
    isRunning: Boolean,
    toolchainReport: ToolchainReport?,
    validationResult: ProjectValidationResult?,
    onBack: () -> Unit,
    onRunCommand: (String) -> Unit,
    onStopProcess: () -> Unit,
    onClearOutput: () -> Unit,
    onValidateProject: () -> Unit,
    onGenerateCiWorkflow: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    var commandText by remember { mutableStateOf("") }
    var showBuildSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val orderedHistory = remember(history) { history.reversed() }

    LaunchedEffect(orderedHistory.size) {
        if (orderedHistory.isNotEmpty()) {
            listState.animateScrollToItem(orderedHistory.lastIndex)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = studioColors.terminalBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("terminal_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = {
                    Column {
                        Text("Maya Terminal", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "${activeProject?.name ?: "No project"} · Sandboxed shell",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showBuildSheet = true }, modifier = Modifier.testTag("build_engine_button")) {
                        Icon(Icons.Outlined.Build, contentDescription = "Build Engine & CI", tint = studioColors.warning)
                    }
                    IconButton(onClick = { showHistorySheet = true }, modifier = Modifier.testTag("build_history_button")) {
                        Icon(Icons.Outlined.History, contentDescription = "Build History")
                    }
                    IconButton(onClick = onClearOutput, modifier = Modifier.testTag("clear_terminal_button")) {
                        Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear terminal output")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
        ) {
            if (isRunning) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Quick commands bar
            val quickCommands = listOf("help", "tree", "ls", "check-toolchain", "validate-project", "generate-ci", "env")
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
            ) {
                items(quickCommands) { cmd ->
                    Surface(
                        onClick = { onRunCommand(cmd) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, studioColors.border)
                    ) {
                        Text(
                            cmd,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Honest sandbox notice strip
            Surface(
                color = Color(0xFF1A160B),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.WarningAmber, contentDescription = null, tint = studioColors.warning, modifier = Modifier.size(16.dp))
                    Text(
                        "Real app-private execution only (no Termux, no fake Gradle logs). Use Build Engine → CI Workflow for real APK builds.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFDE68A)
                    )
                }
            }

            // Console output
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (orderedHistory.isEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(8.dp)) {
                            Icon(Icons.Outlined.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                "Maya Workspace Terminal Ready\nTap a command chip above or type 'help' below.",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.5.sp,
                                color = Color(0xFF94A3B8),
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
                items(orderedHistory, key = { it.id }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0A0F1A),
                        border = BorderStroke(0.5.dp, Color(0xFF1F2A40)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "$ ${entry.command}",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "exit=${entry.exitCode} · ${entry.durationMs}ms",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 10.sp,
                                    color = if (entry.exitCode == 0) studioColors.success else MaterialTheme.colorScheme.error
                                )
                            }
                            if (entry.stdout.isNotBlank()) {
                                Text(
                                    entry.stdout,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = Color(0xFFE2E8F0),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                            if (entry.stderr.isNotBlank()) {
                                Text(
                                    entry.stderr,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                    color = Color(0xFFFCA5A5),
                                    modifier = Modifier.horizontalScroll(rememberScrollState())
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = studioColors.border)

            // Command composer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandText,
                    onValueChange = { commandText = it },
                    placeholder = { Text("Enter workspace command (e.g. tree, ls, validate-project)") },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_command_input")
                )
                if (isRunning) {
                    IconButton(onClick = onStopProcess, modifier = Modifier.testTag("terminal_stop_button")) {
                        Icon(Icons.Outlined.Stop, contentDescription = "Stop process", tint = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Button(
                        onClick = {
                            if (commandText.isNotBlank()) {
                                onRunCommand(commandText)
                                commandText = ""
                            }
                        },
                        modifier = Modifier.testTag("terminal_run_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run")
                    }
                }
            }
        }
    }

    if (showBuildSheet) {
        ModalBottomSheet(onDismissRequest = { showBuildSheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Android Build Engine & CI", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Active Project: ${activeProject?.name ?: "None"} (${activeProject?.packageName ?: "-"})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )

                toolchainReport?.let { rep ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (rep.canCompileLocally) studioColors.successContainer else studioColors.warningContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                if (rep.canCompileLocally) "Local toolchain found" else "Local JDK/SDK/Gradle unavailable in sandbox",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(rep.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                validationResult?.let { v ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (v.isValid) studioColors.successContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(v.formatText(), fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, modifier = Modifier.padding(12.dp))
                    }
                }

                Button(onClick = onValidateProject, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Validate Project Structure & Manifest")
                }
                OutlinedButton(onClick = onGenerateCiWorkflow, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Build, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Generate GitHub Actions APK Workflow")
                }
                OutlinedButton(onClick = { showBuildSheet = false; onOpenDownloads() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Import, Verify & Save Built APK to Downloads")
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }, containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(20.dp).height(420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Build & Validation History", style = MaterialTheme.typography.titleLarge)
                if (buildRecords.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No build records yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(buildRecords, key = { it.id }) { rec ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(rec.buildType, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            rec.status,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (rec.status == "SUCCESS") studioColors.success else MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Text(rec.stageSummary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
