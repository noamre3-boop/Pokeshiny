# Test Plan — Floating Companion

1. Install on Android 8.0+ and open without crashing.
2. Grant Notification Access and verify the permission status in the app.
3. Grant Display over other apps permission.
4. Tap OPEN PGSHARP + FLOATING PANEL; verify the standard Pokémon GO package launches and the draggable panel remains visible.
5. Drag the panel by its title, minimize it, restore it, and close it.
6. Send the in-app test alert and verify the notification and floating panel update.
7. Post a Pokémon GO / PGSharp notification containing "Shiny"; verify a Shiny alert and history entry.
8. With Shiny Only enabled, post a regular Pokémon notification; verify it is ignored.
9. Disable Shiny Only and verify a Pokémon notification is logged as a non-Shiny notification.
10. Test sound, vibration, monitoring pause, cooldown, and history clear settings.
11. Test on the target Samsung device and verify overlay behavior when battery optimization or background limits are enabled.
