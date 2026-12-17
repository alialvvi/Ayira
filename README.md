# Aaiyra AI Assistant

Real-time voice and workspace Android assistant built with Jetpack Compose, Material 3, Firebase AI Logic (`Firebase.ai` + App Check), Room local persistence, a foreground wake-word listener service, and a floating companion overlay — launching directly into the Assistant Dashboard with zero login or signup barriers.

## Key Features
- **Direct Assistant Launch**: Opens straight into the Live Voice Studio (`LiveVoiceScreen`) on first launch with persistent local conversation history and voice settings stored in Room (`AaiyraDatabase`).
- **Live Voice Studio**: Custom `Canvas` reactive `NeuralOrb`, real-time Android `SpeechRecognizer` partial transcripts, streaming Gemini inference (`gemini-4-hydrogen` with automatic `gemini-3.5-flash-lite` failover), English / Urdu (`ur-PK`) / Roman Urdu voice & persona modes, and sentence-by-sentence `TextToSpeech` playback with instant barge-in interruption.
- **Hands-Free Wake-Word & Floating Companion**: Foreground microphone service (`WakeWordService`, `foregroundServiceType="microphone"`) detecting `"Hey Aaiyra"` or custom wake phrases, plus an optional `SYSTEM_ALERT_WINDOW` floating orb overlay (`FloatingCompanionService`).
- **Confirmed Native Device Actions (`NativeActionExecutor`)**: Voice or text commands to launch installed apps, open the Phone dialer, draft WhatsApp messages, or compose Gmail emails — always requiring explicit user confirmation first.
- **Permissions Center & Network Monitor**: Dedicated runtime permissions hub (`RECORD_AUDIO`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`) inside Settings plus live `ConnectivityManager` reconnection banners.
- **Zero-Trust Security**: Owner administrative controls remain disabled in unauthenticated direct-access builds without verified backend authorization, and `firestore.rules` enforces strict zero-trust isolation.

## GitHub Actions CI/CD (`.github/workflows/android-build.yml`)
Repository: `alialvvi/Ayira` (branch `main`), configured with `android-actions/setup-android@v4` (`platform-tools`, `platforms;android-36.1`, `platforms;android-36`, `build-tools;36.0.0`, automatic SDK license acceptance).

Configure the following GitHub Repository Secrets in `alialvvi/Ayira` before running the workflow:
- `FIREBASE_CONFIGURATION`: Contents of `app/google-services.json` (if not committed).
- `KEYSTORE_BASE64`: Base64-encoded release `.jks` keystore (optional; required for signed production release APK & GitHub Release creation).
- `KEYSTORE_PASSWORD`: Release keystore password.
- `KEY_ALIAS`: Key alias (`upload`).
- `KEY_PASSWORD`: Key password.

### Output Artifacts
- `APK_DOWNLOAD/AAIYRA_ASSISTANT_TEST.apk` (Debug test build)
- `APK_DOWNLOAD/AAIYRA_ASSISTANT_RELEASE.apk` (Signed release build when signing secrets are provided)
- `APK_DOWNLOAD/AAIYRA_ASSISTANT_SOURCE.zip` (Clean source archive)
