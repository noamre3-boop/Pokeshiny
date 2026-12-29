# SHINY HUNTER AI — Android Overlay Companion

A floating Android companion for Pokémon GO / PGSharp.

## Features
- Launches the standard Pokémon GO Android package and shows a draggable floating panel above it (after the user grants Android's Display over other apps permission).
- Minimizable overlay with latest detected Pokémon/Shiny notification and a shortcut to settings.
- Notification-based detection with Shiny Only enabled by default.
- Optional sound and vibration, monitoring toggle, duplicate-alert cooldown, and local hunt history.
- Test notification for checking Android notification delivery.

## Detection limits and safety
There is no official public PGSharp companion API used by this project. Detection is based only on user-visible Android notifications posted by the Pokémon GO / PGSharp app. The overlay can display a Pokémon name or location only if PGSharp includes it in the notification text. No game memory, game network traffic, screen scraping, app injection, game tapping, location spoofing, or automatic catching is used. It cannot know every Shiny spawn location or guarantee every encounter is detected.

The launcher currently targets the standard Android Pokémon GO package name `com.nianticlabs.pokemongo`. Some modified builds may use another package; in that case the game must be opened manually and the overlay can be started from this app.

## Build
Workflow: `.github/workflows/shiny-hunter-ai.yml`.
Use JDK 17, Gradle 8.9, Android SDK Platform 35:
`gradle assembleDebug`

## Setup
1. Install and open Shiny Hunter AI 1.1.0. This overlay build uses a separate Android package ID so it can be installed next to an earlier debug build without a signing-key update conflict.
2. Grant Android notification access.
3. Grant Display over other apps permission.
4. In PGSharp, enable the Shiny Scanner / Shiny notification option available in your version.
5. Tap **OPEN PGSHARP + FLOATING PANEL**.
6. Keep **Shiny Only filter** enabled to ignore regular Pokémon notifications.

All notification processing and history storage are local to the device.
