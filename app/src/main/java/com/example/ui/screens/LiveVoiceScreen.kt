package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.BluetoothAudio
import androidx.compose.material.icons.outlined.CallEnd
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.voice.LiveSessionStatus
import com.example.core.voice.LiveVoiceState
import com.example.ui.theme.LocalStudioColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveVoiceScreen(
    voiceState: LiveVoiceState,
    selectedLiveModel: String,
    voiceSpeed: Float,
    isApiConnected: Boolean,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onInterrupt: () -> Unit,
    onSendTextTurn: (String) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onOpenModels: () -> Unit,
    onOpenApiSetup: () -> Unit
) {
    val context = LocalContext.current
    val studioColors = LocalStudioColors.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedExplicitly by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasMicPermission = granted
            permissionDeniedExplicitly = !granted
            if (granted) onStart()
        }
    )

    DisposableEffect(Unit) {
        onDispose { onStop() }
    }

    val pulseScale by animateFloatAsState(
        targetValue = 1f + (voiceState.micAmplitude * 0.28f),
        label = "voice_orb_pulse"
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    Column {
                        Text("Gemini Live Voice", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = selectedLiveModel.ifBlank { "No verified Live model selected" },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { onStop(); onBack() }, modifier = Modifier.testTag("voice_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    if (voiceState.isBluetoothActive) {
                        Icon(
                            Icons.Outlined.BluetoothAudio,
                            contentDescription = "Bluetooth audio active",
                            tint = primaryColor,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))

            // Animated orb using actual microphone amplitude
            Box(
                modifier = Modifier.size(188.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.22f + voiceState.micAmplitude * 0.3f),
                        radius = size.minDimension * 0.44f * pulseScale,
                        style = Stroke(width = 3f)
                    )
                    drawCircle(
                        color = secondaryColor.copy(alpha = 0.18f + voiceState.micAmplitude * 0.25f),
                        radius = size.minDimension * 0.49f * (1f + voiceState.micAmplitude * 0.16f),
                        style = Stroke(width = 2f)
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.img_voice_orb),
                    contentDescription = "Gemini Live Voice orb",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(144.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = voiceState.status.label,
                style = MaterialTheme.typography.titleMedium,
                color = when (voiceState.status) {
                    LiveSessionStatus.LISTENING, LiveSessionStatus.SPEAKING -> studioColors.success
                    LiveSessionStatus.ERROR -> MaterialTheme.colorScheme.error
                    LiveSessionStatus.CONNECTING, LiveSessionStatus.RECONNECTING -> studioColors.warning
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = "BidiGenerateContent WebSocket · English, Hindi & Hinglish",
                style = MaterialTheme.typography.labelSmall,
                color = studioColors.mutedText
            )

            // Actionable configuration or permission banners
            if (!isApiConnected) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("API key required", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                        OutlinedButton(onClick = onOpenApiSetup) { Text("Setup API") }
                    }
                }
            } else if (selectedLiveModel.isBlank()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = studioColors.warningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Select a verified Live Audio model",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = onOpenModels) { Text("Models") }
                    }
                }
            }

            if (permissionDeniedExplicitly && !hasMicPermission) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Microphone permission denied. Enable Microphone in Android App Settings to speak naturally with Maya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        OutlinedButton(onClick = {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                            )
                        }) { Text("Open App Settings") }
                    }
                }
            }

            voiceState.errorMessage?.let { err ->
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Voice speed slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Speed", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = voiceSpeed,
                    onValueChange = onSpeedChange,
                    valueRange = 0.7f..1.8f,
                    modifier = Modifier.weight(1f)
                )
                Text("${String.format("%.1f", voiceSpeed)}×", style = MaterialTheme.typography.labelMedium)
            }

            // Live transcripts list
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, studioColors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (voiceState.transcripts.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.RecordVoiceOver, contentDescription = null, tint = studioColors.mutedText)
                            Text(
                                "Tap Start Live to stream real-time audio",
                                style = MaterialTheme.typography.bodySmall,
                                color = studioColors.mutedText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(voiceState.transcripts, key = { it.id }) { line ->
                            Column {
                                Text(
                                    line.speaker,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (line.speaker) {
                                        "Maya" -> primaryColor
                                        "You" -> secondaryColor
                                        else -> studioColors.mutedText
                                    }
                                )
                                Text(line.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Optional text prompt into active Live session
            if (voiceState.status == LiveSessionStatus.LISTENING || voiceState.status == LiveSessionStatus.SPEAKING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = { Text("Send text turn to live session…") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (textInput.isNotBlank()) {
                            onSendTextTurn(textInput)
                            textInput = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send text to live session")
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            // Primary transport controls
            val active = voiceState.status != LiveSessionStatus.IDLE && voiceState.status != LiveSessionStatus.ERROR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!active) {
                    Button(
                        onClick = {
                            if (hasMicPermission) onStart()
                            else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        enabled = isApiConnected && selectedLiveModel.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("start_live_voice_button")
                    ) {
                        Icon(Icons.Outlined.Mic, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start Gemini Live Voice")
                    }
                } else {
                    IconButton(onClick = onToggleMute, modifier = Modifier.testTag("voice_mute_button")) {
                        Icon(
                            if (voiceState.isMuted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                            contentDescription = "Mute microphone",
                            tint = if (voiceState.isMuted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = onTogglePause, modifier = Modifier.testTag("voice_pause_button")) {
                        Icon(
                            if (voiceState.status == LiveSessionStatus.PAUSED) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                            contentDescription = "Pause or resume audio"
                        )
                    }
                    IconButton(onClick = onInterrupt, modifier = Modifier.testTag("voice_interrupt_button")) {
                        Icon(
                            Icons.Outlined.StopCircle,
                            contentDescription = "Interrupt Maya speaking",
                            tint = studioColors.warning
                        )
                    }
                    Surface(
                        onClick = onStop,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("stop_live_voice_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.CallEnd, contentDescription = "End live voice session", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}
