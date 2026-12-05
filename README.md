# JARVIS

A standalone Android voice assistant with a minimal, mature interface. The app is independent of ORACLE; a versioned integration can be added later without modifying the ORACLE repository.

## Current milestone (v0.3.5)

The app provides a native Android assistant screen, user-initiated speech recognition, Android text-to-speech playback, and a configurable HTTPS chat-backend adapter. The chat screen keeps the latest exchange in view, supports multi-line messages, clears the composer after submission, lets users clear locally saved conversation history after confirmation, and includes an optional Web Search request switch, automatic voice replies using Android TextToSpeech, and locally remembered preferences. When no backend URL is configured, JARVIS clearly reports that setup is still needed rather than pretending placeholder text is an AI answer.

**A live AI backend is not deployed or configured yet.** The app expects a trusted server endpoint; provider credentials must stay on that server and must never be embedded in the APK. Build configuration now rejects non-HTTPS backend URLs and escapes URL characters before generating BuildConfig.

**Always-on wake-word detection is not implemented yet.** It will be added as a separate milestone with on-device detection, explicit opt-in, an ongoing microphone foreground-service notification, and clear pause/stop controls. The app does not secretly record or claim to listen continuously.

## Stack

- Kotlin, Jetpack Compose, Material 3
- min SDK 26; compile/target SDK 35
- JDK 17; Gradle 8.9
- GitHub Actions debug build

## Backend contract

Configure the server's base URL as a Gradle project property:

```bash
gradle -PJARVIS_API_BASE_URL=https://your-trusted-server.example :app:assembleDebug
```

The app sends a JSON POST to `{JARVIS_API_BASE_URL}/chat`:

```json
{"message":"Hello JARVIS"}
```

When Web Search is enabled, the app adds `"webSearch": true` to the request. The backend must explicitly implement web retrieval and return a grounded answer with source links; the switch alone does not perform searches. When disabled, the field is `false`.

The server should return:

```json
{"reply":"Hello. How can I help?"}
```

Use HTTPS. The backend should authenticate clients, validate requests, apply rate limits, and hold all model-provider API keys. Do not put provider keys or other secrets in Gradle properties that are packaged into the app, source code, or the APK. The base URL is configuration, not a credential.

## Build

Open in Android Studio with JDK 17 and Android SDK 35, or run:

```bash
gradle :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Privacy and architecture

The app now exposes a privacy disclosure in the chat screen. Conversation history is stored in app-private SharedPreferences as AES-GCM encrypted data. The AES-256 key is generated and held by Android Keystore and is not stored in preferences or source control. Existing v0.3.4 plain history is migrated to encrypted storage on first load. If encrypted history cannot be opened, JARVIS preserves the stored data rather than silently deleting it. When a backend is configured, the latest user message plus up to 20 recent messages are sent to that HTTPS endpoint. Clearing history deletes the local copy only; it cannot erase data already transmitted to a server. Connect only a backend you trust.

Voice input currently starts only after the user taps the microphone and grants Android microphone permission. Speech output can be user-triggered with the SAY control or enabled for automatic replies using the VOICE ON/OFF control. It uses Android's installed text-to-speech engine; the preference is stored locally. Future wake-word operation must use a visible foreground service and respect Android background-start restrictions.

## Roadmap

1. Buildable Android foundation and CI.
2. Voice input/output and conversation state.
3. Secure AI backend deployment, provider routing, and real web-search integration.
4. On-device wake word and foreground service.
5. Local memory, approved actions, and optional ORACLE bridge.
