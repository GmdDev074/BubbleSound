# BubbleSound 🎤

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Android](https://img.shields.io/badge/Platform-Android-green.svg)](https://www.android.com/)
[![Kotlin](https://img.shields.io/badge/Language-Kotlin-blue.svg)](https://kotlinlang.org/)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-29-orange.svg)](https://developer.android.com/)

**Repository**: [https://github.com/GmdDev074/BubbleSound](https://github.com/GmdDev074/BubbleSound)

A powerful Android application that captures audio from other apps (like YouTube, Instagram) using MediaProjection API and converts it to text in real-time using offline speech recognition (Vosk). Features a floating overlay bubble that stays visible while capturing audio from any app.

## ✨ Features

- 🎯 **Audio Capture from Any App**: Capture audio playback from YouTube, Instagram, Spotify, and other apps using Android's MediaProjection API
- 🎤 **Real-time Speech-to-Text**: Offline speech recognition powered by Vosk - no internet required
- 🫧 **Floating Overlay Bubble**: Draggable floating bubble that stays visible over other apps
- 📱 **Live Transcription**: See transcribed text update in real-time as audio plays
- 🔒 **Privacy-First**: All processing happens offline - no data sent to external servers
- 🎨 **Clean UI**: Simple, intuitive interface for easy operation
- 📊 **Transcript History**: View complete transcription history during capture session

## 🎯 Use Cases

### 1. **Video Content Transcription**
- Transcribe YouTube videos, lectures, or tutorials while watching
- Capture subtitles from videos that don't have them
- Create notes from educational content

### 2. **Social Media Content**
- Transcribe Instagram stories, reels, or live streams
- Capture audio from TikTok videos
- Document important information from social media posts

### 3. **Podcast & Audio Content**
- Transcribe podcast episodes for note-taking
- Create transcripts from Spotify audio content
- Document important audio information

### 4. **Accessibility**
- Help users with hearing impairments by providing text transcripts
- Create accessible content from audio-only sources
- Support for language learning by showing text alongside audio

### 5. **Content Creation**
- Generate captions for your own content
- Create transcripts for video editing
- Document interviews or conversations

### 6. **Research & Note-Taking**
- Transcribe research videos or documentaries
- Create notes from audio lectures
- Document information from audio sources

## 📋 Requirements

- **Android Version**: Android 10 (API 29) or higher
- **Permissions Required**:
  - `SYSTEM_ALERT_WINDOW` - For floating overlay
  - `FOREGROUND_SERVICE` - For background audio capture
  - `FOREGROUND_SERVICE_MEDIA_PROJECTION` - For MediaProjection
  - `RECORD_AUDIO` - For audio capture
  - `RECORD_BACKGROUND_AUDIO` - For capturing audio from other apps
- **Vosk Model**: Download and add a Vosk speech recognition model (see Setup)

## 🚀 Installation

### Prerequisites

1. **Android Studio** (latest version recommended)
2. **Android SDK** with API 29+ installed
3. **Vosk Model** downloaded (see [VOSK_SETUP.md](VOSK_SETUP.md))

### Setup Steps

1. **Clone the repository**
   ```bash
   git clone https://github.com/GmdDev074/BubbleSound.git
   cd BubbleSound
   ```

2. **Download Vosk Model**
   - Visit [Vosk Models](https://alphacephei.com/vosk/models)
   - Download a model (recommended: `vosk-model-small-en-us-0.15` for English)
   - Extract and rename the folder to `vosk-model`
   - Place it in: `app/src/main/assets/vosk-model/`
   - See [VOSK_SETUP.md](VOSK_SETUP.md) for detailed instructions

3. **Open in Android Studio**
   - Open the project in Android Studio
   - Sync Gradle files
   - Wait for dependencies to download

4. **Build and Run**
   - Connect an Android device (API 29+) or start an emulator
   - Click "Run" or press `Shift+F10`
   - The app will install and launch

## 📖 Usage

### First Time Setup

1. **Grant Overlay Permission**
   - Tap "Request Overlay Permission"
   - Enable "Display over other apps" for BubbleSound
   - Return to the app

2. **Start Capture**
   - Tap "Start Capture"
   - Grant MediaProjection permission when prompted
   - A floating bubble icon will appear

3. **Capture Audio**
   - Open YouTube, Instagram, or any app with audio
   - Play the audio/video
   - Return to BubbleSound to see live transcription
   - The floating bubble indicates capture is active

4. **View Transcription**
   - Transcribed text appears in real-time
   - Partial results show with ⏳ prefix
   - Final results show with ✅ prefix
   - All text is saved during the session

5. **Stop Capture**
   - Tap "Stop Capture" to end the session
   - Final transcript remains visible

### Tips

- Keep the app in the foreground for best performance
- Ensure audio is playing from the target app
- For better accuracy, use a larger Vosk model
- The floating bubble can be dragged around the screen

## 🏗️ Architecture

### Components

- **MainActivity**: UI and permission handling
- **CaptureService**: Foreground service managing MediaProjection and audio capture
- **SpeechRecognitionHelper**: Vosk integration and audio processing
- **Floating Overlay**: Draggable bubble UI component

### Key Technologies

- **MediaProjection API**: Screen and audio capture
- **AudioPlaybackCapture**: Captures audio from other apps
- **Vosk**: Offline speech recognition engine
- **Foreground Service**: Ensures capture continues in background
- **BroadcastReceiver**: Communication between service and activity

## 🔧 Technical Details

### Audio Processing Pipeline

1. **Capture**: Audio captured at 44.1kHz stereo via AudioPlaybackCapture
2. **Resampling**: Converted to 16kHz mono (Vosk requirement)
3. **Buffering**: Accumulated in ~0.5 second chunks
4. **Recognition**: Processed by Vosk model
5. **Display**: Results broadcast to MainActivity for display

### Android 15+ Compatibility

The app includes optimizations for Android 15 (API 35):
- Overlay removal before MediaProjection initialization
- Reduced audio parameters to lower CPU usage
- Enhanced error handling for system restrictions

## 📁 Project Structure

```
BubbleSound/
├── app/
│   ├── src/main/
│   │   ├── java/com/zatswahm/bubble/sound/
│   │   │   ├── MainActivity.kt          # Main UI
│   │   │   ├── CaptureService.kt        # Audio capture service
│   │   │   └── SpeechRecognitionHelper.kt # Vosk integration
│   │   ├── assets/
│   │   │   └── vosk-model/              # Vosk model files
│   │   ├── res/                         # Resources
│   │   └── AndroidManifest.xml
│   └── build.gradle.kts
├── VOSK_SETUP.md                        # Vosk setup guide
└── README.md                            # This file
```

## ⚠️ Known Issues & Limitations

### Android 15+ Restrictions
- Some devices may block MediaProjection when combined with overlays
- System may show "This feature slows down your phone" warning
- Workaround: Disable power-saving mode, restart device

### Performance
- Larger Vosk models provide better accuracy but slower processing
- Real-time transcription may lag on older devices
- Battery usage increases during active capture

### Compatibility
- Some OEMs (Xiaomi, Oppo, Vivo) may have additional restrictions
- Not all apps support AudioPlaybackCapture
- DRM-protected content cannot be captured

## 🤝 Contributing

Contributions are welcome! Please feel free to submit a Pull Request.

1. Fork the repository
2. Create your feature branch (`git checkout -b feature/AmazingFeature`)
3. Commit your changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

## 📝 License

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

## 🙏 Acknowledgments

- [Vosk](https://alphacephei.com/vosk/) - Offline speech recognition engine
- [Android MediaProjection API](https://developer.android.com/reference/android/media/projection/MediaProjection) - Audio capture capabilities
- All contributors and users of this project

## 📧 Contact

For issues, questions, or suggestions, please open an issue on [GitHub](https://github.com/GmdDev074/BubbleSound/issues).

---

**Note**: This app is for educational and personal use. Ensure you have permission to capture and transcribe audio content. Respect copyright and privacy laws in your jurisdiction.

