# Vosk Speech Recognition Setup

## Overview
Vosk is an offline speech recognition library that works without internet or API keys.

## Setup Steps

### 1. Download Vosk Model

1. Go to: https://alphacephei.com/vosk/models
2. Download a model (recommended for English):
   - **Small model (39MB)**: `vosk-model-small-en-us-0.15`
   - **Medium model (1.4GB)**: `vosk-model-en-us-0.22` (more accurate)
   - **Large model (1.8GB)**: `vosk-model-en-us-0.22-lgraph` (best accuracy)

### 2. Extract and Place Model

1. Extract the downloaded ZIP file
2. You should see a folder like `vosk-model-small-en-us-0.15`
3. Rename it to `vosk-model`
4. Copy the entire `vosk-model` folder to:
   ```
   app/src/main/assets/vosk-model/
   ```

### 3. Folder Structure

Your project should look like:
```
app/
  src/
    main/
      assets/
        vosk-model/
          am/
          conf/
          graph/
          ivector/
          (other files)
```

### 4. Rebuild and Run

1. Sync Gradle files
2. Rebuild the app
3. Run the app
4. The model will be extracted to device storage on first run
5. Start capture and play audio - transcription will appear!

## Model Sizes

- **Small (39MB)**: Fast, good for testing, lower accuracy
- **Medium (1.4GB)**: Better accuracy, slower
- **Large (1.8GB)**: Best accuracy, slowest

## Features

✅ **Offline** - No internet required
✅ **No API keys** - Completely free
✅ **Real-time** - Processes audio as it's captured
✅ **Multiple languages** - Download models for different languages

## Troubleshooting

- **"Model not found"**: Make sure `vosk-model` folder is in `app/src/main/assets/`
- **Slow transcription**: Try a smaller model
- **Poor accuracy**: Try a larger model
- **App crashes**: Check model is properly extracted and files are complete

## Notes

- First run may take time to extract the model
- Model is extracted to: `/data/data/com.zatswahm.bubble.sound/files/vosk-model/`
- Audio is automatically resampled to 16kHz mono (Vosk requirement)

