# Contributing to BubbleSound

Thank you for your interest in contributing to BubbleSound! This document provides guidelines and instructions for contributing.

## How to Contribute

### Reporting Bugs

If you find a bug, please open an issue with:
- **Clear title and description**
- **Steps to reproduce** the bug
- **Expected behavior** vs **Actual behavior**
- **Device information** (Android version, device model)
- **Screenshots** if applicable
- **Logcat output** if relevant

### Suggesting Features

Feature suggestions are welcome! Please open an issue with:
- **Clear description** of the feature
- **Use case** - why this feature would be useful
- **Possible implementation** approach (if you have ideas)

### Pull Requests

1. **Fork the repository**
2. **Create a feature branch** (`git checkout -b feature/AmazingFeature`)
3. **Make your changes**
   - Follow the existing code style
   - Add comments for complex logic
   - Update documentation if needed
4. **Test your changes**
   - Test on multiple Android versions if possible
   - Ensure no crashes or regressions
5. **Commit your changes** (`git commit -m 'Add some AmazingFeature'`)
   - Use clear, descriptive commit messages
6. **Push to the branch** (`git push origin feature/AmazingFeature`)
7. **Open a Pull Request**
   - Provide a clear description of changes
   - Reference any related issues

## Code Style

- Follow Kotlin coding conventions
- Use meaningful variable and function names
- Add comments for complex logic
- Keep functions focused and small
- Use `Log.d()` for debugging (remove before PR if not needed)

## Testing

Before submitting a PR, please test:
- ✅ App builds without errors
- ✅ All permissions work correctly
- ✅ Audio capture works on your device
- ✅ Transcription appears correctly
- ✅ No crashes or ANRs
- ✅ Works on Android 10+ (API 29+)

## Areas for Contribution

- 🐛 Bug fixes
- ✨ New features
- 📚 Documentation improvements
- 🎨 UI/UX enhancements
- ⚡ Performance optimizations
- 🌍 Multi-language support
- 🧪 Test coverage
- 🔒 Security improvements

## Questions?

Feel free to open an issue for any questions about contributing!

Thank you for contributing to BubbleSound! 🎉

