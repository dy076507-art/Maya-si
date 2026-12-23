package com.example.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

data class ScreenShareState(
    val isSharing: Boolean = false,
    val statusText: String = "Not sharing",
    val lastCapturedSizeKb: Int = 0,
    val lastFrameJpeg: ByteArray? = null,
    val error: String? = null
)

/**
 * Explicit consent-based MediaProjection foreground service.
 * Never captures or transmits frames secretly: shows a persistent notification with Stop.
 */
class ScreenShareService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSharing()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CAPTURE_ONE -> {
                captureSingleFrame()
                return START_STICKY
            }
            ACTION_START -> {
                createChannelIfNeeded()
                startForeground(NOTIFICATION_ID, buildNotification())
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode != Activity.RESULT_OK || data == null) {
                    _state.value = ScreenShareState(error = "Screen capture permission was denied.")
                    stopSelf()
                    return START_NOT_STICKY
                }
                val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                val projection = mgr.getMediaProjection(resultCode, data)
                if (projection == null) {
                    _state.value = ScreenShareState(error = "Unable to initialize MediaProjection session.")
                    stopSelf()
                    return START_NOT_STICKY
                }
                mediaProjection = projection
                projection.registerCallback(object : MediaProjection.Callback() {
                    override fun onStop() {
                        stopSharing()
                        stopSelf()
                    }
                }, Handler(Looper.getMainLooper()))
                setupVirtualDisplay(projection)
                _state.value = ScreenShareState(
                    isSharing = true,
                    statusText = "Screen sharing active (visible consent session)"
                )
            }
        }
        return START_STICKY
    }

    private fun setupVirtualDisplay(projection: MediaProjection) {
        val dm = getSystemService(DisplayManager::class.java)
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = resources.displayMetrics
        val width = (metrics.widthPixels / 2).coerceIn(360, 720)
        val height = (metrics.heightPixels / 2).coerceIn(640, 1280)
        val dpi = display?.let { metrics.densityDpi } ?: metrics.densityDpi

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        virtualDisplay = projection.createVirtualDisplay(
            "MayaScreenShare",
            width,
            height,
            dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader!!.surface,
            null,
            Handler(Looper.getMainLooper())
        )
    }

    private fun captureSingleFrame() {
        val reader = imageReader ?: return
        runCatching {
            val image = reader.acquireLatestImage() ?: return
            try {
                val plane = image.planes[0]
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * image.width
                val bitmap = Bitmap.createBitmap(
                    image.width + rowPadding / pixelStride,
                    image.height,
                    Bitmap.Config.ARGB_8888
                )
                bitmap.copyPixelsFromBuffer(buffer)
                val cropped = Bitmap.createBitmap(bitmap, 0, 0, image.width, image.height)
                val baos = ByteArrayOutputStream()
                cropped.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                val bytes = baos.toByteArray()
                bitmap.recycle()
                cropped.recycle()
                _state.value = _state.value.copy(
                    lastFrameJpeg = bytes,
                    lastCapturedSizeKb = bytes.size / 1024,
                    statusText = "Captured frame (${bytes.size / 1024} KB)"
                )
            } finally {
                image.close()
            }
        }
    }

    private fun stopSharing() {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        _state.value = ScreenShareState(isSharing = false, statusText = "Stopped")
    }

    override fun onDestroy() {
        stopSharing()
        super.onDestroy()
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.screen_share_channel_name),
                NotificationManager.IMPORTANCE_LOW
            )
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, ScreenShareService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.screen_share_notification_title))
            .setContentText(getString(R.string.screen_share_notification_body))
            .setOngoing(true)
            .addAction(0, getString(R.string.screen_share_stop), stopPending)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.maya.SCREEN_SHARE_START"
        const val ACTION_STOP = "com.example.maya.SCREEN_SHARE_STOP"
        const val ACTION_CAPTURE_ONE = "com.example.maya.SCREEN_SHARE_CAPTURE_ONE"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"
        private const val CHANNEL_ID = "maya_screen_share"
        private const val NOTIFICATION_ID = 4401

        private val _state = MutableStateFlow(ScreenShareState())
        val state: StateFlow<ScreenShareState> = _state.asStateFlow()

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun requestCaptureFrame(context: Context) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_CAPTURE_ONE
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenShareService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
