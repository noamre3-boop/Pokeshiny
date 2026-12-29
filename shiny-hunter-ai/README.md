# SHINY HUNTER AI — Android Companion

Android companion for monitoring user-visible Pokémon GO / PGSharp notifications and logging only messages that clearly indicate a Shiny.

## What it does
- Android notification listener (requires the user to grant Notification Access).
- Filters notifications containing "shiny", the ✨ symbol, or "sparkle".
- Posts a separate local alert and stores a local history.
- Includes a test alert and Start/Pause toggle.

## Limits
There is no official public PGSharp companion API used here. Detection depends on PGSharp posting a notification containing a Shiny indicator. This app does not read game memory or traffic, inspect the screen, tap the game, spoof location, or catch Pokémon. It cannot guarantee that every Shiny encounter will be detected.

## Build

Automated APK workflow: `.github/workflows/shiny-hunter-ai.yml` (push to this project or run manually from Actions).

Use JDK 17, Gradle 8.9, and Android SDK Platform 35:
    gradle assembleDebug
The APK is generated at app/build/outputs/apk/debug/app-debug.apk.

## Install and test
1. Install the debug APK on Android 8.0+.
2. Open the app and grant Notification Access.
3. Enable PGSharp Shiny Scanner and its Shiny notification option, if available in your version.
4. Enable monitoring in Shiny Hunter AI.
5. Use "Send Test Shiny Alert" to verify local notifications.
6. Confirm a real PGSharp Shiny notification is captured; wording and package behavior may differ by PGSharp version.

All notification processing and history storage are local to the device.
