package com.zatswahm.bubble.sound

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.zatswahm.bubble.sound.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val TAG = "MainActivity"
    private val transcriptBuilder = StringBuilder()
    private var lastPartialLine = ""
    private val textReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            Log.d(TAG, "📥 Broadcast received: action=${intent?.action}")
            if (intent?.action == "com.zatswahm.bubble.sound.RECOGNIZED_TEXT") {
                val text = intent.getStringExtra("text")
                Log.d(TAG, "📥 Text extracted from broadcast: ${text?.take(50)}...")
                text?.let { 
                    Log.d(TAG, "📥 Calling handleRecognizedText with: ${it.take(50)}...")
                    handleRecognizedText(it) 
                } ?: Log.w(TAG, "📥 No text found in broadcast")
            } else {
                Log.w(TAG, "📥 Unknown action: ${intent?.action}")
            }
        }
    }

    private val requestProjection = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            Log.d(TAG, "MediaProjection permission granted, starting service")
            Log.d(TAG, "Result code: ${result.resultCode}, Result data: ${result.data}")
            val serviceIntent = Intent(this, CaptureService::class.java)
            serviceIntent.putExtra("resultCode", result.resultCode)
            serviceIntent.putExtra("resultData", result.data)
            Log.d(TAG, "Starting service with resultCode=${result.resultCode}")
            try {
                startForegroundService(serviceIntent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start foreground service: ${e.message}", e)
                showErrorDialog("Failed to start capture service. Please try again.")
            }
        } else {
            val reason = when (result.resultCode) {
                Activity.RESULT_CANCELED -> "MediaProjection permission was cancelled"
                else -> "MediaProjection permission denied (code: ${result.resultCode})"
            }
            Log.w(TAG, "$reason. resultCode=${result.resultCode}, data=${result.data}")
            
            // On Android 15 (API 35), the system may block MediaProjection
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                showErrorDialog(
                    "MediaProjection is blocked by the system.\n\n" +
                    "Android 15+ has strict restrictions on:\n" +
                    "• Overlay + MediaProjection + AudioPlaybackCapture\n\n" +
                    "This is a SYSTEM-LEVEL restriction, not a code error.\n\n" +
                    "Try:\n" +
                    "1. Disable power-saving mode\n" +
                    "2. Restart your device\n" +
                    "3. Check if other screen recording apps work\n" +
                    "4. Some OEMs (Xiaomi/Oppo/Vivo) may block this completely\n\n" +
                    "Note: The app has been optimized for Android 15 with:\n" +
                    "• Lower CPU usage (32kHz, mono)\n" +
                    "• Overlay removal before MediaProjection\n" +
                    "• RECORD_BACKGROUND_AUDIO permission"
                )
            } else {
                showErrorDialog("MediaProjection permission was denied. Please grant permission to use audio capture.")
            }
        }
    }
    
    private fun showErrorDialog(message: String) {
        android.app.AlertDialog.Builder(this)
            .setTitle("MediaProjection Error")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        // Register broadcast receiver for recognized text
        val filter = IntentFilter("com.zatswahm.bubble.sound.RECOGNIZED_TEXT")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(textReceiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(textReceiver, filter)
        }

        binding.btnOverlay.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Log.d(TAG, "Requesting SYSTEM_ALERT_WINDOW permission...")
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Log.d(TAG, "Overlay permission already granted ✓")
            }
        }

        binding.btnStart.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                requestOverlayPermission()
                return@setOnClickListener
            }
            clearTranscript()
            startMediaProjectionRequest()
        }

        binding.btnStop.setOnClickListener {
            stopService(Intent(this, CaptureService::class.java))
            lastPartialLine = ""
            updateTranscriptView()
        }
    }

    private fun startMediaProjectionRequest() {
        val mpManager = getSystemService(MEDIA_PROJECTION_SERVICE) as android.media.projection.MediaProjectionManager
        val intent = mpManager.createScreenCaptureIntent()
        requestProjection.launch(intent)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(textReceiver)
        } catch (e: Exception) {
            // Receiver might not be registered
        }
    }

    private fun handleRecognizedText(text: String) {
        Log.d(TAG, "📱 handleRecognizedText called with: $text")
        runOnUiThread {
            try {
                val trimmed = text.trim()
                Log.d(TAG, "📱 Processing trimmed text: $trimmed")
                when {
                    trimmed.startsWith("⏳") -> {
                        lastPartialLine = trimmed
                        Log.d(TAG, "📱 Updated partial line: $lastPartialLine")
                    }
                    trimmed.startsWith("✅") -> {
                        val clean = trimmed.removePrefix("✅").trim()
                        if (clean.isNotEmpty()) {
                            transcriptBuilder.append(clean).append('\n')
                            Log.d(TAG, "📱 Added final text to transcript. Total length: ${transcriptBuilder.length}")
                        }
                        lastPartialLine = ""
                    }
                    trimmed.isNotEmpty() -> {
                        transcriptBuilder.append(trimmed).append('\n')
                        Log.d(TAG, "📱 Added text to transcript. Total length: ${transcriptBuilder.length}")
                        lastPartialLine = ""
                    }
                }
                updateTranscriptView()
            } catch (e: Exception) {
                Log.e(TAG, "📱 Error in handleRecognizedText: ${e.message}", e)
            }
        }
    }

    private fun updateTranscriptView() {
        try {
            val displayText = buildString {
                append(transcriptBuilder.toString())
                if (lastPartialLine.isNotEmpty()) {
                    append(lastPartialLine)
                }
            }.trimEnd()

            val finalText = if (displayText.isEmpty()) {
                getString(R.string.recognized_text_placeholder)
            } else {
                displayText
            }
            
            Log.d(TAG, "📝 Updating TextView with ${finalText.length} characters")
            binding.tvRecognizedText.text = finalText
            binding.scrollView.post { 
                binding.scrollView.fullScroll(android.view.View.FOCUS_DOWN)
                Log.d(TAG, "📝 Scrolled to bottom")
            }
        } catch (e: Exception) {
            Log.e(TAG, "📝 Error updating transcript view: ${e.message}", e)
        }
    }

    private fun clearTranscript() {
        transcriptBuilder.clear()
        lastPartialLine = ""
        binding.tvRecognizedText.text = getString(R.string.recognized_text_placeholder)
    }

    private fun requestOverlayPermission() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        startActivity(intent)
    }
}
