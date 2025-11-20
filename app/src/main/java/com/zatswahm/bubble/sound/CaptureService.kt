package com.zatswahm.bubble.sound

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.media.*
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.view.*
import android.widget.ImageView
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import kotlin.concurrent.thread

class CaptureService : Service() {

    private val TAG = "CaptureService"
    private val CHANNEL_ID = "capture_service_channel"
    private var mediaProjection: MediaProjection? = null
    private var audioRecord: AudioRecord? = null
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var isCapturing = false
    private var speechRecognitionHelper: SpeechRecognitionHelper? = null
    private var recognizedText: String = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(1, buildNotification("Preparing capture..."))
        
        // Initialize speech recognition
        speechRecognitionHelper = SpeechRecognitionHelper(this)
        speechRecognitionHelper?.setOnTextRecognizedListener { text ->
            recognizedText = text
            Log.d(TAG, "🎤 Recognized text: $text")
            // Update notification with recognized text
            updateNotification("Capturing: ${text.take(50)}...")
            // Broadcast text to MainActivity
            broadcastRecognizedText(text)
        }
    }
    
    private fun broadcastRecognizedText(text: String) {
        val intent = Intent("com.zatswahm.bubble.sound.RECOGNIZED_TEXT")
        intent.putExtra("text", text)
        intent.setPackage(packageName) // Make broadcast explicit for Android 8.0+
        sendBroadcast(intent)
        Log.d(TAG, "📤 Broadcast sent: ${text.take(50)}...")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "onStartCommand called. intent=$intent")
        
        val resultCode = intent?.getIntExtra("resultCode", -1) ?: -1
        val resultData = intent?.getParcelableExtra<Intent>("resultData", Intent::class.java)

        Log.d(TAG, "Extracted: resultCode=$resultCode, resultData=$resultData")
        Log.d(TAG, "Intent extras: ${intent?.extras?.keySet()}")

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            Log.w(TAG, "No valid MediaProjection data received. resultCode=$resultCode (expected ${Activity.RESULT_OK}), resultData=$resultData")
            Log.w(TAG, "Please start capture from MainActivity to grant MediaProjection permission.")
            return START_STICKY
        }

        Log.d(TAG, "MediaProjection data received, initializing...")
        
        // Option 2: On Android 15+, remove overlay before starting MediaProjection
        val isAndroid15Plus = Build.VERSION.SDK_INT >= 35
        if (isAndroid15Plus && overlayView != null) {
            Log.d(TAG, "Android 15+ detected: Removing overlay before MediaProjection")
            removeOverlay()
            // Wait a moment for overlay to be fully removed
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                initializeMediaProjection(resultCode, resultData)
                // Re-add overlay after MediaProjection starts
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    showOverlayBubble()
                }, 500)
            }, 300)
        } else {
            initializeMediaProjection(resultCode, resultData)
            showOverlayBubble()
        }

        return START_STICKY
    }

    private fun initializeMediaProjection(resultCode: Int, data: Intent) {
        val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        try {
            mediaProjection = mpManager.getMediaProjection(resultCode, data)
            mediaProjection?.let {
                Log.d(TAG, "MediaProjection created successfully")
                startAudioCapture(it)
                updateNotification("Capturing audio...")
            } ?: run {
                Log.e(TAG, "Failed to create MediaProjection - returned null")
                updateNotification("Failed to start capture")
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException creating MediaProjection: ${e.message}", e)
            updateNotification("MediaProjection blocked by system")
        } catch (e: Exception) {
            Log.e(TAG, "Exception creating MediaProjection: ${e.message}", e)
            updateNotification("Error starting capture")
        }
    }

    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    private fun startAudioCapture(mp: MediaProjection) {
        if (isCapturing) return
        isCapturing = true

        // Configure AudioPlaybackCapture
        val config = AudioPlaybackCaptureConfiguration.Builder(mp)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
            .build()

        // Use 44.1kHz stereo for better audio quality (Vosk will resample to 16kHz mono)
        // Note: Vosk requires 16kHz mono, but we capture at higher quality and resample
        val sampleRate = 44100
        val channelConfig = AudioFormat.CHANNEL_IN_STEREO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val channelCount = if (channelConfig == AudioFormat.CHANNEL_IN_STEREO) 2 else 1

        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
        // Use a reasonable buffer size (at least 8192, doubled for better performance)
        val bufferSize = minBuffer.coerceAtLeast(8192) * 2

        Log.d(TAG, "AudioCapture Config: sampleRate=$sampleRate, channels=$channelCount, bufferSize=$bufferSize bytes")
        
        // Configure speech recognition with audio format
        speechRecognitionHelper?.setAudioFormat(sampleRate, channelCount)
        speechRecognitionHelper?.startRecognition()

        val audioFormat = AudioFormat.Builder()
            .setEncoding(encoding)
            .setSampleRate(sampleRate)
            .setChannelMask(channelConfig)
            .build()

        audioRecord = AudioRecord.Builder()
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(bufferSize)
            .setAudioPlaybackCaptureConfig(config)
            .build()

        try {
            audioRecord?.startRecording()
            Log.d(TAG, "AudioRecord started successfully. State: ${audioRecord?.recordingState}")
            Log.d(TAG, "AudioRecord sample rate: ${audioRecord?.sampleRate} Hz")
            Log.d(TAG, "AudioRecord channel count: ${audioRecord?.channelCount}")
            Log.d(TAG, "AudioRecord buffer size: ${audioRecord?.bufferSizeInFrames} frames")
        } catch (e: Exception) {
            Log.e(TAG, "startRecording failed: ${e.message}", e)
            isCapturing = false
            return
        }

        // Read loop
        thread(start = true) {
            val buffer = ByteArray(bufferSize)
            var totalBytesRead = 0L
            var bufferCount = 0
            val startTime = System.currentTimeMillis()
            
            Log.d(TAG, "AudioCapture: Starting read loop...")
            
            while (isCapturing && audioRecord != null) {
                try {
                    val read = audioRecord!!.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        totalBytesRead += read
                        bufferCount++
                        
                        // Send audio buffer to speech recognition
                        val audioChunk = ByteArray(read)
                        System.arraycopy(buffer, 0, audioChunk, 0, read)
                        speechRecognitionHelper?.processAudioBuffer(audioChunk)
                        
                        // Log every 50 buffers to track audio processing
                        if (bufferCount % 50 == 0) {
                            Log.d(TAG, "AudioCapture: Sent buffer #$bufferCount to speech recognition (${audioChunk.size} bytes)")
                        }
                        
                        // Log every 50 buffers to avoid spam (roughly every 2-3 seconds)
                        if (bufferCount % 50 == 0) {
                            val elapsed = System.currentTimeMillis() - startTime
                            val bytesPerSecond = (totalBytesRead * 1000) / elapsed
                            val samplesPerSecond = bytesPerSecond / 2 // 16-bit = 2 bytes per sample
                            
                            Log.d(TAG, "AudioCapture: Buffer #$bufferCount | $read bytes | " +
                                    "Total: ${totalBytesRead / 1024}KB | " +
                                    "Rate: ~${bytesPerSecond / 1024}KB/s | " +
                                    "~${samplesPerSecond / 1000}K samples/s")
                        }
                    } else if (read == AudioRecord.ERROR_INVALID_OPERATION) {
                        Log.e(TAG, "AudioCapture: ERROR_INVALID_OPERATION")
                        break
                    } else if (read == AudioRecord.ERROR_BAD_VALUE) {
                        Log.e(TAG, "AudioCapture: ERROR_BAD_VALUE")
                        break
                    } else {
                        Log.w(TAG, "AudioCapture: read=$read (no data)")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "AudioCapture: Exception in read loop: ${e.message}", e)
                    break
                }
            }
            Log.d(TAG, "AudioCapture: Read loop ended. Total buffers: $bufferCount, Total bytes: $totalBytesRead")
        }
    }

    private fun stopAudioCapture() {
        isCapturing = false
        speechRecognitionHelper?.stopRecognition()
        try {
            audioRecord?.stop()
            audioRecord?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping AudioRecord: ${e.message}", e)
        }
        audioRecord = null
        mediaProjection?.stop()
        mediaProjection = null
    }

    private fun showOverlayBubble() {
        if (overlayView != null) {
            Log.d(TAG, "Overlay already shown")
            return
        }
        
        // Check overlay permission
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !android.provider.Settings.canDrawOverlays(this)) {
            Log.e(TAG, "SYSTEM_ALERT_WINDOW permission not granted")
            return
        }
        
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        windowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        windowParams?.gravity = Gravity.TOP or Gravity.START
        windowParams?.x = 100
        windowParams?.y = 300

        // Create a simple circular ImageView programmatically
        val circle = ImageView(this).apply {
            setImageResource(android.R.drawable.presence_audio_online)
            layoutParams = ViewGroup.LayoutParams(120, 120)
            setPadding(20, 20, 20, 20)
            // More visible background - semi-transparent blue
            setBackgroundColor(0x800000FF.toInt()) // Semi-transparent blue background
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            // Make it more visible
            elevation = 10f
        }

        overlayView = circle
        
        windowParams?.let { params ->
            try {
                windowManager?.addView(overlayView, params)
                Log.d(TAG, "Overlay bubble added successfully at (${params.x}, ${params.y})")
                Log.d(TAG, "Floating bubble is now visible on screen")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to add overlay: ${e.message}", e)
                overlayView = null
                windowParams = null
            }
        } ?: run {
            Log.e(TAG, "windowParams is null, cannot add overlay")
            overlayView = null
        }

        // Make it draggable
        var initialX = 0
        var initialY = 0
        var downX = 0f
        var downY = 0f

        overlayView?.setOnTouchListener(object : View.OnTouchListener {
            private var lastAction = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                val params = windowParams ?: return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = params.x
                        initialY = params.y
                        downX = event.rawX
                        downY = event.rawY
                        lastAction = event.action
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        params.x = initialX + (event.rawX - downX).toInt()
                        params.y = initialY + (event.rawY - downY).toInt()
                        windowManager?.updateViewLayout(overlayView, params)
                        lastAction = event.action
                        return true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (lastAction == MotionEvent.ACTION_DOWN) {
                            // clicked
                            // optionally open activity or toggle capture
                        }
                        lastAction = event.action
                        return true
                    }
                }
                return false
            }
        })
    }

    private fun removeOverlay() {
        overlayView?.let {
            try {
                windowManager?.removeView(it)
            } catch (e: Exception) {
                Log.e(TAG, "remove overlay error: ${e.message}", e)
            }
            overlayView = null
            windowParams = null
        }
    }

    override fun onDestroy() {
        stopAudioCapture()
        removeOverlay()
        speechRecognitionHelper?.release()
        speechRecognitionHelper = null
        stopForeground(true)
        super.onDestroy()
    }

    // Notification handling
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Capture Service", NotificationManager.IMPORTANCE_LOW)
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Audio Capture Service")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(1, buildNotification(text))
    }
}
