package com.zatswahm.bubble.sound

import android.content.Context
import android.content.res.AssetManager
import android.util.Log
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.LibVosk
import org.vosk.LogLevel
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import kotlin.concurrent.thread
import org.json.JSONObject
import kotlin.text.Regex

class SpeechRecognitionHelper(private val context: Context) {
    
    private val TAG = "SpeechRecognition"
    private var isRecognizing = false
    private var pendingStartRecognition = false
    private var onTextRecognized: ((String) -> Unit)? = null
    private var sampleRate = 44100
    private var channelCount = 2
    
    // Vosk model and recognizer
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var modelInitialized = false
    
    init {
        // Don't initialize LibVosk here - it will fail if JNA native libs are missing
        // Initialize model in background thread (it can take time)
        thread(start = true) {
            initializeVoskModel()
        }
    }
    
    private fun initializeVoskModel() {
        try {
            Log.d(TAG, "Initializing Vosk model...")
            
            // Try to initialize LibVosk first (this will fail if JNA native libs are missing)
            try {
                LibVosk.setLogLevel(LogLevel.WARNINGS)
            } catch (e: UnsatisfiedLinkError) {
                Log.e(TAG, "JNA native libraries not found: ${e.message}", e)
                onTextRecognized?.invoke("❌ Vosk initialization failed\n\n" +
                        "JNA native libraries not found.\n\n" +
                        "This is a known issue with Vosk Android 0.3.45.\n\n" +
                        "Solutions:\n" +
                        "1. Try a different Vosk version\n" +
                        "2. Manually add JNA native libraries\n" +
                        "3. Use Google Cloud Speech-to-Text instead\n\n" +
                        "See VOSK_SETUP.md for details.")
                return
            } catch (e: NoClassDefFoundError) {
                Log.e(TAG, "Vosk classes not found: ${e.message}", e)
                onTextRecognized?.invoke("❌ Vosk library not found\n\n" +
                        "Please check your dependencies.")
                return
            }
            
            // Check if model exists in assets
            val modelPath = copyModelFromAssets()
            
            if (modelPath != null) {
                model = Model(modelPath)
                // Vosk works best with 16kHz mono audio
                recognizer = Recognizer(model, 16000.0f)
                modelInitialized = true
                Log.d(TAG, "✅ Vosk model initialized successfully")
                onTextRecognized?.invoke("✅ Vosk model loaded\n\nReady for transcription!")
                
                // Auto-start recognition if it was requested before model was ready
                if (pendingStartRecognition) {
                    pendingStartRecognition = false
                    startRecognition()
                }
            } else {
                Log.e(TAG, "❌ Vosk model not found in assets")
                onTextRecognized?.invoke("❌ Vosk model not found\n\n" +
                        "Please download a model from:\n" +
                        "https://alphacephei.com/vosk/models\n\n" +
                        "Recommended: vosk-model-small-en-us-0.15\n\n" +
                        "Extract and place in:\n" +
                        "app/src/main/assets/vosk-model/")
            }
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "Native library error: ${e.message}", e)
            onTextRecognized?.invoke("❌ Native library error\n\n" +
                    "${e.message}\n\n" +
                    "Vosk requires JNA native libraries.\n" +
                    "This is a known issue with Vosk Android.")
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing Vosk model: ${e.message}", e)
            onTextRecognized?.invoke("❌ Model initialization failed: ${e.message}")
        }
    }
    
    private fun copyModelFromAssets(): String? {
        try {
            val modelDir = File(context.filesDir, "vosk-model")
            if (!modelDir.exists()) {
                modelDir.mkdirs()
            }
            
            // Check if model already exists
            val confFile = File(modelDir, "conf/mfcc.conf")
            if (confFile.exists()) {
                Log.d(TAG, "Model already extracted to: ${modelDir.absolutePath}")
                return modelDir.absolutePath
            }
            
            // Try to copy from assets
            val assets = context.assets
            try {
                val assetFiles = assets.list("vosk-model")
                if (assetFiles != null && assetFiles.isNotEmpty()) {
                    Log.d(TAG, "Found model in assets, copying...")
                    copyAssetsRecursive(assets, "vosk-model", modelDir)
                    Log.d(TAG, "Model copied to: ${modelDir.absolutePath}")
                    return modelDir.absolutePath
                }
            } catch (e: Exception) {
                Log.w(TAG, "No model in assets: ${e.message}")
            }
            
            return null
        } catch (e: Exception) {
            Log.e(TAG, "Error copying model: ${e.message}", e)
            return null
        }
    }
    
    private fun copyAssetsRecursive(assets: AssetManager, assetPath: String, targetDir: File) {
        val files = assets.list(assetPath)
        files?.forEach { file ->
            val assetFilePath = if (assetPath.isEmpty()) file else "$assetPath/$file"
            val targetFile = File(targetDir, file)
            
            val subFiles = assets.list(assetFilePath)
            if (subFiles != null && subFiles.isNotEmpty()) {
                // It's a directory
                targetFile.mkdirs()
                copyAssetsRecursive(assets, assetFilePath, targetFile)
            } else {
                // It's a file
                assets.open(assetFilePath).use { input ->
                    FileOutputStream(targetFile).use { output ->
                        input.copyTo(output)
                    }
                }
            }
        }
    }
    
    fun setOnTextRecognizedListener(listener: (String) -> Unit) {
        onTextRecognized = listener
    }
    
    fun setAudioFormat(sampleRate: Int, channelCount: Int) {
        this.sampleRate = sampleRate
        this.channelCount = channelCount
    }
    
    private var bufferAccumulator = mutableListOf<ByteArray>()
    private var bufferAccumulatorLock = Any()
    private var lastPartialCheck = 0L
    private var isProcessing = false
    private var totalAudioProcessed = 0L
    
    fun processAudioBuffer(audioData: ByteArray) {
        if (!isRecognizing) {
            Log.w(TAG, "processAudioBuffer: Not recognizing, skipping")
            return
        }
        if (!modelInitialized) {
            Log.w(TAG, "processAudioBuffer: Model not initialized yet, skipping")
            return
        }
        if (recognizer == null) {
            Log.w(TAG, "processAudioBuffer: Recognizer is null, skipping")
            return
        }
        
        // Accumulate buffers for efficient processing
        synchronized(bufferAccumulatorLock) {
            bufferAccumulator.add(audioData.copyOf())
            
            // Process every ~0.5 seconds of audio for faster recognition
            // For 16kHz mono: 16000 samples/sec * 0.5 sec * 2 bytes = 16000 bytes
            // But we need to account for resampling from 44.1kHz stereo
            // 44.1kHz stereo -> 16kHz mono = ~2.75x reduction
            // So we want ~0.5 seconds = 16000 bytes resampled = ~44000 bytes original
            val targetSize = 44000 // ~0.5 seconds of original audio (will be ~0.5 sec after resampling)
            val totalSize = bufferAccumulator.sumOf { it.size }
            
            // Also check if we should process based on time (every 0.5 seconds for partial results)
            val now = System.currentTimeMillis()
            val shouldCheckPartial = (now - lastPartialCheck > 500)
            
            // Log accumulation status periodically (every 20 buffers to avoid spam)
            if (bufferAccumulator.size % 20 == 0 || shouldCheckPartial) {
                Log.d(TAG, "Audio accumulation: $totalSize bytes (target: $targetSize), buffers: ${bufferAccumulator.size}, timeSinceLastCheck: ${now - lastPartialCheck}ms")
            }
            
            if (totalSize >= targetSize || shouldCheckPartial) {
                if (!isProcessing && totalSize > 0) {
                    isProcessing = true
                    
                    Log.d(TAG, "Processing audio chunk: $totalSize bytes, checkPartial: $shouldCheckPartial")
                    
                    // Combine buffers
                    val combined = ByteArray(totalSize)
                    var offset = 0
                    bufferAccumulator.forEach { buffer ->
                        System.arraycopy(buffer, 0, combined, offset, buffer.size)
                        offset += buffer.size
                    }
                    bufferAccumulator.clear()
                    
                    totalAudioProcessed += totalSize
                    
                    // Process in background thread
                    thread(start = true) {
                        try {
                            processAudioChunk(combined, shouldCheckPartial)
                        } finally {
                            isProcessing = false
                        }
                    }
                } else {
                    Log.d(TAG, "Skipping processing: isProcessing=$isProcessing, totalSize=$totalSize")
                }
            }
        }
    }
    
    private fun processAudioChunk(audioData: ByteArray, checkPartial: Boolean) {
        try {
            if (audioData.isEmpty()) {
                Log.w(TAG, "processAudioChunk: Empty buffer")
                return
            }

            val recognizerInstance = recognizer ?: run {
                Log.w(TAG, "processAudioChunk: Recognizer not ready")
                return
            }

            // Convert to 16kHz mono if needed (Vosk requirement)
            val processedAudio = if (sampleRate != 16000 || channelCount != 1) {
                val resampled = resampleTo16kHzMono(audioData)
                Log.d(TAG, "Resampled: ${audioData.size} bytes -> ${resampled.size} bytes (${sampleRate}Hz ${channelCount}ch -> 16kHz mono)")
                resampled
            } else {
                audioData
            }

            if (processedAudio.isEmpty()) {
                Log.w(TAG, "processAudioChunk: Resampled buffer empty, skipping")
                return
            }

            // Call Vosk API directly - method name is acceptWaveForm (capital F)
            val hasFinal = recognizerInstance.acceptWaveForm(processedAudio, processedAudio.size)
            Log.d(TAG, "Vosk acceptWaveForm: hasFinal=$hasFinal, size=${processedAudio.size} bytes")

            if (hasFinal) {
                // Final result is ready
                val result = recognizerInstance.result
                Log.d(TAG, "Vosk final result: $result")
                parseVoskResult(result, isPartial = false)
                lastPartialCheck = System.currentTimeMillis()
            } else if (checkPartial) {
                // Check for partial result for live transcription
                val partial = recognizerInstance.partialResult
                Log.d(TAG, "Vosk partial result: $partial")
                if (partial.isNotEmpty() && partial != "{\"partial\" : \"\"}" && partial != "{\"partial\":\"\"}") {
                    parseVoskResult(partial, isPartial = true)
                }
                lastPartialCheck = System.currentTimeMillis()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in processAudioChunk: ${e.message}", e)
        }
    }
    
    
    private fun resampleTo16kHzMono(audioData: ByteArray): ByteArray {
        // Resample from source sample rate to 16kHz and convert to mono
        val targetSampleRate = 16000
        val ratio = sampleRate.toDouble() / targetSampleRate.toDouble()
        
        // Calculate number of frames (a frame = one sample per channel)
        val sourceBytes = audioData.size
        val sourceSamples = sourceBytes / 2 // 16-bit = 2 bytes per sample
        val sourceFrames = sourceSamples / channelCount
        val targetFrames = (sourceFrames / ratio).toInt()
        val result = ByteArray(targetFrames * 2) // 16-bit mono = 2 bytes per sample
        
        var resultIndex = 0
        for (i in 0 until targetFrames) {
            val sourceFrameIndex = (i * ratio).toInt()
            val sourceByteIndex = sourceFrameIndex * channelCount * 2
            
            if (sourceByteIndex + (channelCount * 2 - 1) < audioData.size) {
                if (channelCount == 2) {
                    // Stereo: average left and right channels
                    val leftLow = audioData[sourceByteIndex].toInt() and 0xFF
                    val leftHigh = (audioData[sourceByteIndex + 1].toInt() and 0xFF) shl 8
                    val left = (leftLow or leftHigh).let { if (it > 32767) it - 65536 else it }
                    
                    val rightLow = audioData[sourceByteIndex + 2].toInt() and 0xFF
                    val rightHigh = (audioData[sourceByteIndex + 3].toInt() and 0xFF) shl 8
                    val right = (rightLow or rightHigh).let { if (it > 32767) it - 65536 else it }
                    
                    val mono = ((left + right) / 2).coerceIn(-32768, 32767)
                    result[resultIndex] = (mono and 0xFF).toByte()
                    result[resultIndex + 1] = ((mono shr 8) and 0xFF).toByte()
                } else {
                    // Mono: just copy
                    result[resultIndex] = audioData[sourceByteIndex]
                    result[resultIndex + 1] = audioData[sourceByteIndex + 1]
                }
                resultIndex += 2
            }
        }
        
        val finalResult = result.copyOf(resultIndex)
        Log.d(TAG, "Resampling: ${audioData.size} bytes (${sampleRate}Hz ${channelCount}ch) -> ${finalResult.size} bytes (16kHz mono), ratio=$ratio")
        return finalResult
    }
    
    private fun parseVoskResult(jsonResult: String, isPartial: Boolean = false) {
        try {
            Log.d(TAG, "Parsing Vosk result (isPartial=$isPartial): $jsonResult")
            
            var text = ""
            var actualIsPartial = isPartial
            
            // Try parsing as JSON first
            try {
                val json = JSONObject(jsonResult)
                
                // Check for "text" field (final result)
                if (json.has("text")) {
                    text = json.getString("text")
                    actualIsPartial = false
                }
                // Check for "partial" field (partial result)
                else if (json.has("partial")) {
                    text = json.getString("partial")
                    actualIsPartial = true
                }
            } catch (e: Exception) {
                // JSON parsing failed, try regex extraction
                Log.d(TAG, "JSON parsing failed, trying regex: ${e.message}")
                
                // Try to extract text from "text" field
                val textPattern = "\"text\"\\s*:\\s*\"([^\"]*)\"".toRegex()
                val textMatch = textPattern.find(jsonResult)
                if (textMatch != null) {
                    text = textMatch.groupValues[1]
                    actualIsPartial = false
                } else {
                    // Try "partial" field
                    val partialPattern = "\"partial\"\\s*:\\s*\"([^\"]*)\"".toRegex()
                    val partialMatch = partialPattern.find(jsonResult)
                    if (partialMatch != null) {
                        text = partialMatch.groupValues[1]
                        actualIsPartial = true
                    }
                }
            }
            
            // Only display if we have actual text (not empty, not "null")
            if (text.isNotEmpty() && text != "null" && text.trim().isNotEmpty()) {
                val prefix = if (actualIsPartial) "⏳ " else "✅ "
                val displayText = "$prefix$text"
                Log.d(TAG, "$prefix Transcribed: '$text'")
                onTextRecognized?.invoke(displayText)
            } else {
                Log.d(TAG, "No valid text extracted. Raw: $jsonResult, Extracted: '$text'")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Vosk result: ${e.message}", e)
            Log.d(TAG, "Raw JSON: $jsonResult")
        }
    }
    
    fun startRecognition() {
        if (isRecognizing) {
            Log.w(TAG, "Recognition already started")
            return
        }
        
        if (!modelInitialized) {
            Log.w(TAG, "Vosk model not initialized yet, will start when ready")
            pendingStartRecognition = true
            onTextRecognized?.invoke("⏳ Loading Vosk model...\n\nPlease wait...")
            return
        }
        
        isRecognizing = true
        pendingStartRecognition = false
        
        // Reset recognizer for new session
        try {
            recognizer?.reset()
        } catch (e: Exception) {
            Log.e(TAG, "Error resetting recognizer: ${e.message}", e)
        }
        
        Log.d(TAG, "✅ Vosk speech recognition started (isRecognizing=$isRecognizing)")
        onTextRecognized?.invoke("🎤 Listening for audio...\n\n(Vosk offline recognition)")
    }
    
    fun stopRecognition() {
        isRecognizing = false
        
        // Get final result
        recognizer?.let {
            val finalResult = it.finalResult
            parseVoskResult(finalResult)
        }
        
        Log.d(TAG, "Speech recognition stopped")
    }
    
    fun release() {
        stopRecognition()
        recognizer?.close()
        recognizer = null
        model?.close()
        model = null
        modelInitialized = false
        Log.d(TAG, "Vosk released")
    }
}
