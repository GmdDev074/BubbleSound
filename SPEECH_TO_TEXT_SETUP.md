# Speech-to-Text Setup Guide

## Google Cloud Speech-to-Text Integration

The app now uses Google Cloud Speech-to-Text API for real-time transcription.

### Setup Steps:

1. **Get Google Cloud API Key:**
   - Go to https://console.cloud.google.com
   - Create a new project or select existing one
   - Enable "Cloud Speech-to-Text API"
   - Go to "APIs & Services" > "Credentials"
   - Click "Create Credentials" > "API Key"
   - Copy the API key

2. **Add API Key to Code:**
   - Open `app/src/main/java/com/zatswahm/bubble/sound/SpeechRecognitionHelper.kt`
   - Find line: `private val GOOGLE_CLOUD_API_KEY = "YOUR_API_KEY_HERE"`
   - Replace `YOUR_API_KEY_HERE` with your actual API key
   - Example: `private val GOOGLE_CLOUD_API_KEY = "AIzaSyAbc123..."`

3. **Rebuild and Run:**
   - Sync Gradle files
   - Rebuild the app
   - Start capture and play audio
   - Transcribed text will appear in MainActivity

### How It Works:

1. Audio is captured from system playback (YouTube, etc.)
2. Audio chunks are saved as WAV files every ~3 seconds
3. WAV files are sent to Google Cloud Speech-to-Text API
4. Transcribed text is displayed in MainActivity's TextView
5. Confidence scores are shown when available

### API Costs:

- Google Cloud Speech-to-Text has a free tier:
  - First 60 minutes per month: FREE
  - After that: ~$0.006 per 15 seconds
- For testing, the free tier should be sufficient

### Alternative Options (if you don't want to use Google Cloud):

1. **Azure Speech Services** - Similar setup, different provider
2. **Vosk (Offline)** - No API key needed, but requires native libraries
3. **Whisper (Offline)** - High accuracy, but complex setup

### Troubleshooting:

- **"API key not configured"** - Add your API key to SpeechRecognitionHelper.kt
- **"API error: 403"** - Check API key and ensure Speech-to-Text API is enabled
- **"API error: 429"** - You've exceeded quota, wait or upgrade plan
- **No transcription** - Check internet connection and API key validity

