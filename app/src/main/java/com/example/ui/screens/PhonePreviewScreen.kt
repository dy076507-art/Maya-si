package com.example.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.core.database.ProjectEntity
import com.example.ui.theme.LocalStudioColors

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhonePreviewScreen(
    activeProject: ProjectEntity?,
    onLoadPreviewHtml: ((String, String?) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val studioColors = LocalStudioColors.current
    var htmlPayload by remember { mutableStateOf<String?>(null) }
    var previewKind by remember { mutableStateOf<String?>(null) }
    var consoleError by remember { mutableStateOf<String?>(null) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var reloadNonce by remember { mutableStateOf(0) }

    LaunchedEffect(activeProject?.id, reloadNonce) {
        consoleError = null
        onLoadPreviewHtml { html, kind ->
            htmlPayload = html
            previewKind = kind
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("preview_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = {
                    Column {
                        Text(activeProject?.name ?: "Phone Preview", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (previewKind == "WEB_PREVIEW") "WebView Live Preview (Not Native APK)" else "Native Project Inspector (Not Emulated)",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (previewKind == "WEB_PREVIEW") studioColors.success else studioColors.warning
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { reloadNonce++ }, modifier = Modifier.testTag("preview_reload_button")) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Reload preview")
                    }
                    IconButton(onClick = { webViewRef?.goBack() }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Exit preview")
                    }
                }
            )
        }
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val frameWidth = maxWidth.coerceAtMost(380.dp)
            val frameHeight = (maxHeight - 44.dp).coerceAtLeast(320.dp)

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Viewport: ${frameWidth.value.toInt()}dp × ${frameHeight.value.toInt()}dp · Interactive WebView Frame",
                    style = MaterialTheme.typography.labelSmall,
                    color = studioColors.mutedText
                )

                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = Color(0xFF0A0F1A),
                    border = BorderStroke(3.dp, Color(0xFF2B3954)),
                    modifier = Modifier
                        .width(frameWidth)
                        .height(frameHeight)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top notch bar
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .background(Color(0xFF05070C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 64.dp, height = 6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF1E293B))
                            )
                        }

                        if (!consoleError.isNullOrBlank()) {
                            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    consoleError!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    webViewClient = WebViewClient()
                                    webChromeClient = object : WebChromeClient() {
                                        override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                            if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                                consoleError = "JS Error: ${msg.message()}"
                                            }
                                            return true
                                        }
                                    }
                                    webViewRef = this
                                }
                            },
                            update = { view ->
                                htmlPayload?.let { html ->
                                    view.loadDataWithBaseURL("https://preview.maya.local/", html, "text/html", "UTF-8", null)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
