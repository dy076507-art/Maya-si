package com.example.core.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.os.Build
import android.util.Base64
import android.util.Log
import com.example.core.network.GeminiModelParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

enum class LiveSessionStatus(val label: String) {
    IDLE("Ready"),
    CONNECTING("Connecting to Gemini Live…"),
    LISTENING("Listening live"),
    SPEAKING("Maya is speaking"),
    PAUSED("Paused"),
    RECONNECTING("Reconnecting…"),
    ERROR("Connection error")
}

data class LiveTranscriptLine(
    val id: String,
    val speaker: String, // "You" | "Maya" | "System"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class LiveVoiceState(
    val status: LiveSessionStatus = LiveSessionStatus.IDLE,
    val activeModel: String = "",
    val micAmplitude: Float = 0f,
    val isMuted: Boolean = false,
    val isBluetoothActive: Boolean = false,
    val transcripts: List<LiveTranscriptLine> = emptyList(),
    val errorMessage: String? = null,
    val reconnectAttempt: Int = 0
)

/**
 * Genuine bidirectional Gemini Live API engine over official BidiGenerateContent WebSocket.
 * Input audio: 16 kHz, Mono, 16-bit PCM little-endian.
 * Output audio: 24 kHz, Mono, 16-bit PCM little-endian.
 */
class GeminiLiveVoiceEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val okHttpClient = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _state = MutableStateFlow(LiveVoiceState())
    val state: StateFlow<LiveVoiceState> = _state.asStateFlow()

    private var webSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var recordJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentKey: String = ""
    private var currentModel: String = ""
    private var currentSystemPrompt: String = ""
    private var currentSpeed: Float = 1.0f
    private var preferBluetooth: Boolean = true
    private var userStopped: Boolean = true
    private var setupComplete: Boolean = false
    private var lineCounter = 0

    fun startSession(
        apiKey: String,
        modelId: String,
        systemInstruction: String,
        voiceSpeed: Float,
        useBluetooth: Boolean
    ) {
        if (apiKey.isBlank()) {
            _state.value = _state.value.copy(
                status = LiveSessionStatus.ERROR,
                errorMessage = "Configure a valid Gemini API key first."
            )
            return
        }
        if (modelId.isBlank()) {
            _state.value = _state.value.copy(
                status = LiveSessionStatus.ERROR,
                errorMessage = "No verified Live API model (bidiGenerateContent) selected. Open Profile & Models to refresh and pick a Live model."
            )
            return
        }
        stopSession()
        userStopped = false
        currentKey = apiKey.trim()
        currentModel = modelId.removePrefix("models/")
        currentSystemPrompt = systemInstruction
        currentSpeed = voiceSpeed.coerceIn(0.6f, 2.0f)
        preferBluetooth = useBluetooth
        _state.value = LiveVoiceState(
            status = LiveSessionStatus.CONNECTING,
            activeModel = currentModel,
            transcripts = emptyList()
        )
        requestAudioFocusAndRouting()
        initAudioTrack()
        connectWebSocket()
    }

    private fun connectWebSocket() {
        setupComplete = false
        val wsUrl = "$LIVE_WS_URL?key=$currentKey"
        val request = Request.Builder().url(wsUrl).build()
        webSocket = okHttpClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                sendSetupMessage(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!userStopped) {
                    scheduleReconnect("Session closed ($code): ${GeminiModelParser.sanitizeErrorText(reason, currentKey)}")
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (userStopped) return
                val detail = GeminiModelParser.sanitizeErrorText(
                    t.localizedMessage ?: "Live WebSocket error",
                    currentKey
                )
                Log.e(TAG, "Live WS failure: $detail")
                scheduleReconnect(detail)
            }
        })
    }

    private fun sendSetupMessage(ws: WebSocket) {
        val setup = JSONObject().put(
            "setup",
            JSONObject().apply {
                put("model", "models/$currentModel")
                put(
                    "generationConfig",
                    JSONObject().apply {
                        put("responseModalities", JSONArray().put("AUDIO"))
                        put(
                            "speechConfig",
                            JSONObject().put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", "Aoede")
                                )
                            )
                        )
                    }
                )
                if (currentSystemPrompt.isNotBlank()) {
                    put(
                        "systemInstruction",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", currentSystemPrompt))
                        )
                    )
                }
                put("inputAudioTranscription", JSONObject())
                put("outputAudioTranscription", JSONObject())
            }
        )
        ws.send(setup.toString())
    }

    private fun handleServerMessage(raw: String) {
        runCatching {
            val root = JSONObject(raw)
            if (root.has("setupComplete")) {
                setupComplete = true
                _state.value = _state.value.copy(
                    status = LiveSessionStatus.LISTENING,
                    errorMessage = null,
                    reconnectAttempt = 0
                )
                appendTranscript("System", "Connected to $currentModel (16kHz in / 24kHz out).")
                startMicStreaming()
                return
            }

            val serverContent = root.optJSONObject("serverContent") ?: return
            if (serverContent.optBoolean("interrupted", false)) {
                flushAudioPlayback()
                _state.value = _state.value.copy(status = LiveSessionStatus.LISTENING)
            }

            serverContent.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                appendTranscript("You", it)
            }
            serverContent.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotBlank() }?.let {
                appendTranscript("Maya", it)
            }

            val modelTurn = serverContent.optJSONObject("modelTurn")
            val parts = modelTurn?.optJSONArray("parts")
            if (parts != null) {
                for (i in 0 until parts.length()) {
                    val part = parts.optJSONObject(i) ?: continue
                    val txt = part.optString("text")
                    if (txt.isNotBlank()) {
                        appendTranscript("Maya", txt)
                    }
                    val inline = part.optJSONObject("inlineData")
                    val mime = inline?.optString("mimeType").orEmpty()
                    val data = inline?.optString("data").orEmpty()
                    if (mime.startsWith("audio/pcm") && data.isNotEmpty()) {
                        val pcm = Base64.decode(data, Base64.DEFAULT)
                        playPcmChunk(pcm)
                    }
                }
            }

            if (serverContent.optBoolean("turnComplete", false)) {
                if (!_state.value.isMuted && _state.value.status != LiveSessionStatus.PAUSED) {
                    _state.value = _state.value.copy(status = LiveSessionStatus.LISTENING)
                }
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed parsing live frame: ${err.message}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicStreaming() {
        if (recordJob?.isActive == true) return
        val minBuf = AudioRecord.getMinBufferSize(
            INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)
        try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                _state.value = _state.value.copy(
                    status = LiveSessionStatus.ERROR,
                    errorMessage = "Microphone could not be initialized. Check audio permissions and retry."
                )
                return
            }
            audioRecord = recorder
            recorder.startRecording()
            recordJob = scope.launch {
                val buffer = ByteArray(1600) // ~50ms at 16kHz 16-bit mono
                while (isActive && !userStopped && setupComplete) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        val amp = computeAmplitude(buffer, read)
                        if (!_state.value.isMuted && _state.value.status != LiveSessionStatus.PAUSED) {
                            _state.value = _state.value.copy(micAmplitude = amp)
                            val b64 = Base64.encodeToString(buffer.copyOf(read), Base64.NO_WRAP)
                            val msg = JSONObject().put(
                                "realtimeInput",
                                JSONObject().put(
                                    "mediaChunks",
                                    JSONArray().put(
                                        JSONObject()
                                            .put("mimeType", "audio/pcm;rate=16000")
                                            .put("data", b64)
                                    )
                                )
                            )
                            webSocket?.send(msg.toString())
                        } else {
                            _state.value = _state.value.copy(micAmplitude = 0f)
                        }
                    }
                }
            }
        } catch (se: SecurityException) {
            _state.value = _state.value.copy(
                status = LiveSessionStatus.ERROR,
                errorMessage = "Microphone permission is required for Gemini Live voice."
            )
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                status = LiveSessionStatus.ERROR,
                errorMessage = "Audio capture failed: ${e.localizedMessage ?: "unknown error"}"
            )
        }
    }

    private fun initAudioTrack() {
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(OUTPUT_SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(minBuf * 2)
            .build()
            .apply {
                runCatching {
                    playbackParams = PlaybackParams().setSpeed(currentSpeed)
                }
                play()
            }
    }

    private fun playPcmChunk(pcm: ByteArray) {
        if (_state.value.status == LiveSessionStatus.PAUSED) return
        _state.value = _state.value.copy(status = LiveSessionStatus.SPEAKING)
        runCatching {
            audioTrack?.write(pcm, 0, pcm.size)
        }
    }

    fun interruptSpeaking() {
        flushAudioPlayback()
        _state.value = _state.value.copy(status = LiveSessionStatus.LISTENING)
    }

    fun toggleMute() {
        val muted = !_state.value.isMuted
        _state.value = _state.value.copy(isMuted = muted, micAmplitude = 0f)
    }

    fun togglePause() {
        val nowPaused = _state.value.status != LiveSessionStatus.PAUSED
        if (nowPaused) {
            runCatching { audioTrack?.pause() }
            _state.value = _state.value.copy(status = LiveSessionStatus.PAUSED, micAmplitude = 0f)
        } else {
            runCatching { audioTrack?.play() }
            _state.value = _state.value.copy(status = LiveSessionStatus.LISTENING)
        }
    }

    fun setVoiceSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.6f, 2.0f)
        runCatching {
            audioTrack?.playbackParams = PlaybackParams().setSpeed(currentSpeed)
        }
    }

    fun sendTextTurn(prompt: String) {
        val ws = webSocket ?: return
        if (!setupComplete || prompt.isBlank()) return
        val msg = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                    )
                )
                .put("turnComplete", true)
        )
        ws.send(msg.toString())
        appendTranscript("You", prompt)
    }

    fun sendScreenFrame(jpegBytes: ByteArray) {
        val ws = webSocket ?: return
        if (!setupComplete || jpegBytes.isEmpty()) return
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val msg = JSONObject().put(
            "realtimeInput",
            JSONObject().put(
                "mediaChunks",
                JSONArray().put(
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", b64)
                )
            )
        )
        ws.send(msg.toString())
        appendTranscript("System", "Shared one screen frame (${jpegBytes.size / 1024} KB).")
    }

    private fun flushAudioPlayback() {
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        }
    }

    private fun scheduleReconnect(reason: String) {
        val attempt = _state.value.reconnectAttempt + 1
        if (attempt > 3) {
            _state.value = _state.value.copy(
                status = LiveSessionStatus.ERROR,
                errorMessage = "Could not maintain Live session: $reason"
            )
            releaseAudio()
            return
        }
        _state.value = _state.value.copy(
            status = LiveSessionStatus.RECONNECTING,
            reconnectAttempt = attempt,
            errorMessage = reason
        )
        recordJob?.cancel()
        runCatching { audioRecord?.stop(); audioRecord?.release() }
        audioRecord = null
        scope.launch {
            delay(1500L * attempt)
            if (!userStopped) {
                connectWebSocket()
            }
        }
    }

    fun stopSession() {
        userStopped = true
        setupComplete = false
        recordJob?.cancel()
        recordJob = null
        runCatching { webSocket?.close(1000, "User stopped") }
        webSocket = null
        releaseAudio()
        _state.value = _state.value.copy(
            status = LiveSessionStatus.IDLE,
            micAmplitude = 0f,
            reconnectAttempt = 0
        )
    }

    private fun releaseAudio() {
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        releaseAudioFocusAndRouting()
    }

    private fun requestAudioFocusAndRouting() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT || change == AudioManager.AUDIOFOCUS_LOSS) {
                        togglePause()
                    }
                }
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        }
        var btConnected = false
        if (preferBluetooth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val btDevice = audioManager.availableCommunicationDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
            }
            if (btDevice != null) {
                btConnected = runCatching { audioManager.setCommunicationDevice(btDevice) }.getOrDefault(false)
            }
        }
        _state.value = _state.value.copy(isBluetoothActive = btConnected)
    }

    private fun releaseAudioFocusAndRouting() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        }
        focusRequest = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { audioManager.clearCommunicationDevice() }
        }
        _state.value = _state.value.copy(isBluetoothActive = false)
    }

    private fun appendTranscript(speaker: String, text: String) {
        val current = _state.value.transcripts
        val last = current.lastOrNull()
        val updated = if (last != null && last.speaker == speaker && speaker != "System" &&
            (System.currentTimeMillis() - last.timestamp) < 4000L
        ) {
            current.dropLast(1) + last.copy(text = (last.text + " " + text.trim()).trim())
        } else {
            lineCounter++
            (current + LiveTranscriptLine(id = "ln_$lineCounter", speaker = speaker, text = text.trim())).takeLast(80)
        }
        _state.value = _state.value.copy(transcripts = updated)
    }

    private fun computeAmplitude(pcm: ByteArray, length: Int): Float {
        var sum = 0.0
        var count = 0
        var i = 0
        while (i + 1 < length) {
            val sample = ((pcm[i + 1].toInt() shl 8) or (pcm[i].toInt() and 0xFF)).toShort().toDouble()
            sum += sample * sample
            count++
            i += 2
        }
        if (count == 0) return 0f
        val rms = sqrt(sum / count) / 32768.0
        return (rms * 5.0).toFloat().coerceIn(0f, 1f)
    }

    companion object {
        private const val TAG = "GeminiLiveVoice"
        private const val INPUT_SAMPLE_RATE = 16000
        private const val OUTPUT_SAMPLE_RATE = 24000
        private const val LIVE_WS_URL =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
    }
}
