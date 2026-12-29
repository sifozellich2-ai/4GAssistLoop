# 4G Assist Loop

Standalone Android app (Kotlin + Jetpack Compose) replicating the Tasker airplane-mode loop verified on Xiaomi Android 15 (SDK 35).

## Mechanism
- Uses `android.settings.VOICE_CONTROL_AIRPLANE_MODE` (`Category: VOICE`) to toggle airplane mode cleanly without root.
- Registers as a Digital Assistant (`VoiceInteractionService` + `ASSIST` activity) and provides a Quick Settings Tile (`LoopTileService`).
- Runs as a `specialUse` Foreground Service with a persistent notification and **Stop** action.
- Includes Shizuku gate & battery optimization check.

## Build & Install via ADB
```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
