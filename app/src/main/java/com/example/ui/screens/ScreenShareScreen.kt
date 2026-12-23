package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.StopScreenShare
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.service.ScreenShareService
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenShareScreen(
    isLiveVoiceActive: Boolean,
    onBack: () -> Unit,
    onSendFrameToChat: (String, ByteArray) -> Unit,
    onSendFrameToLiveVoice: (ByteArray) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current
    val shareState by ScreenShareService.state.collectAsState()
    var promptText by remember { mutableStateOf("Describe what is on this screen and suggest improvements.") }

    val projectionManager = remember(context) {
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    val captureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val data = result.data
            if (result.resultCode == Activity.RESULT_OK && data != null) {
                ScreenShareService.start(context, result.resultCode, data)
                onNotify("Screen sharing started with visible ongoing notification.")
            } else {
                onNotify("Screen sharing permission was cancelled.")
            }
        }
    )

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ ->
            // Start projection intent even if notification denied; Android still enforces MediaProjection consent.
            captureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    )

    fun startWithConsent() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            captureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("screenshare_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                title = { Text("Screen Sharing", style = MaterialTheme.typography.titleLarge) }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Status Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (shareState.isSharing) studioColors.successContainer.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (shareState.isSharing) studioColors.success else studioColors.border
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (shareState.isSharing) Icons.Outlined.ScreenShare else Icons.Outlined.StopScreenShare,
                            contentDescription = null,
                            tint = if (shareState.isSharing) studioColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (shareState.isSharing) "Active Session" else "Session Stopped",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                shareState.statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            shareState.error?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                // Controls
                if (!shareState.isSharing) {
                    Button(
                        onClick = ::startWithConsent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_screenshare_button")
                    ) {
                        Icon(Icons.Outlined.ScreenShare, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start Screen Sharing")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { ScreenShareService.requestCaptureFrame(context) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("capture_frame_button")
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Capture Frame")
                        }
                        OutlinedButton(
                            onClick = { ScreenShareService.stop(context) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("stop_screenshare_button")
                        ) {
                            Icon(Icons.Outlined.StopScreenShare, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Stop")
                        }
                    }
                }

                // Captured Frame Actions
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, studioColors.border)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Send Captured Frame to Maya",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (shareState.lastFrameJpeg != null) {
                                "Ready to send: ${shareState.lastCapturedSizeKb} KB JPEG snapshot."
                            } else {
                                "No frame captured yet. Start a session, navigate to the screen you want analyzed, then tap Capture Frame."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            label = { Text("Question about this screen") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("screenshare_prompt_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    val bytes = shareState.lastFrameJpeg
                                    if (bytes != null) {
                                        onSendFrameToChat(promptText, bytes)
                                    } else {
                                        onNotify("Capture a frame first.")
                                    }
                                },
                                enabled = shareState.lastFrameJpeg != null,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("send_frame_chat_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Analyze in Chat")
                            }
                            OutlinedButton(
                                onClick = {
                                    val bytes = shareState.lastFrameJpeg
                                    if (bytes != null && isLiveVoiceActive) {
                                        onSendFrameToLiveVoice(bytes)
                                        onNotify("Sent screen frame to active Live Voice session.")
                                    } else if (!isLiveVoiceActive) {
                                        onNotify("Start a Live Voice session first to stream frames.")
                                    } else {
                                        onNotify("Capture a frame first.")
                                    }
                                },
                                enabled = shareState.lastFrameJpeg != null,
                                modifier = Modifier.testTag("send_frame_voice_button")
                            ) {
                                Icon(Icons.Outlined.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Live Voice")
                            }
                        }
                    }
                }

                // Consent & Privacy Notice
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, studioColors.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Outlined.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "Consent & Data Flow: Maya uses Android's official MediaProjection foreground service. " +
                                "Screen frames are captured only when you tap Capture Frame, and sent directly to Google's Gemini API " +
                                "using your own API key only when you tap Analyze in Chat or Live Voice. Stop anytime from here or the ongoing notification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
