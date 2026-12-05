# JARVIS

A standalone Android voice assistant with a minimal, mature interface. The app is independent of ORACLE; a versioned integration can be added later without modifying the ORACLE repository.

## Current milestone

This initial foundation provides a native Android app, a minimal assistant screen, user-initiated speech recognition, Android text-to-speech playback for the displayed reply, and a CI workflow that builds a debug APK.

**Always-on wake-word detection is not implemented yet.** It will be added as a separate milestone with on-device detection, explicit opt-in, an ongoing microphone foreground-service notification, and clear pause/stop controls. The app does not secretly record or claim to listen continuously.

## Stack

- Kotlin, Jetpack Compose, Material 3
- min SDK 26; compile/target SDK 35
- JDK 17; Gradle 8.9
- GitHub Actions debug build

## Build

Open in Android Studio with JDK 17 and Android SDK 35, or run:

```bash
gradle :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## Privacy and architecture

Voice input currently starts only after the user taps the microphone and grants Android microphone permission. Speech output is user-triggered with the SAY control and uses Android's installed text-to-speech engine. Future wake-word operation must use a visible foreground service and respect Android background-start restrictions. Provider secrets must remain on a secure backend, never inside the APK.

## Roadmap

1. Buildable Android foundation and CI.
2. Voice input/output and conversation state.
3. Secure AI backend and provider routing.
4. On-device wake word and foreground service.
5. Local memory, approved actions, and optional ORACLE bridge.
