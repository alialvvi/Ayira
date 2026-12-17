# Aaiyra AI Assistant

Real-time voice and workspace Android assistant built with Jetpack Compose, Material 3, Firebase AI Logic, Firebase Auth (Jetpack Credential Manager Google Sign-In), Cloud Firestore, and a foreground wake-word listener service.

## Features
- **Live Voice Studio (`LiveVoiceScreen`)**: Custom `Canvas` reactive `NeuralOrb`, real-time Android `SpeechRecognizer` partial transcripts, streaming Gemini inference (`gemini-4-hydrogen` with automatic `gemini-3.5-flash-lite` failover), and low-latency sentence-by-sentence `TextToSpeech` playback with barge-in.
- **Hands-Free Wake-Word Service (`WakeWordService`)**: Foreground microphone service (`foregroundServiceType="microphone"`) detecting `"Hey Aaiyra"` or custom wake phrases.
- **Super Owner Dashboard (`OwnerDashboardScreen`)**: Role-gated governance controls (`/owner_configs/system`), App Check & model routing telemetry, and real-time Firestore audit trail (`/users/{uid}/audit_logs`).
- **Zero-Trust Security (`firestore.rules`)**: Per-user isolation, verified email bootstrap owner guard (`email_verified == true`), strict field/type/size validation, and emulator test suite (`firestore.test.js`).

## GitHub Actions CI/CD (`.github/workflows/android-build.yml`)
Configure the following GitHub Repository Secrets in `alialvvi/Ghost-Ai` before running the workflow:
- `FIREBASE_CONFIGURATION`: Contents of `app/google-services.json` (if not committed).
- `KEYSTORE_BASE64`: Base64-encoded release `.jks` keystore (optional; required for signed production release APK & GitHub Release creation).
- `KEYSTORE_PASSWORD`: Release keystore password.
- `KEY_ALIAS`: Key alias (`upload`).
- `KEY_PASSWORD`: Key password.

### Output Artifacts
- `APK_DOWNLOAD/AAIYRA_ASSISTANT_TEST.apk` (Debug test build)
- `APK_DOWNLOAD/AAIYRA_ASSISTANT_RELEASE.apk` (Signed release build when signing secrets are provided)
- `APK_DOWNLOAD/AAIYRA_ASSISTANT_SOURCE.zip` (Clean source archive)
