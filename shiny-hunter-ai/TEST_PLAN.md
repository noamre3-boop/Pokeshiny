# Test Plan

1. Install on Android 8.0+ and launch without crashing.
2. Grant Notification Access and verify status changes to MONITOR READY.
3. Send the in-app test alert and confirm it appears in Android's notification shade.
4. Post a notification from Pokémon GO / PGSharp containing "Shiny" and confirm a local alert plus history entry.
5. Post a normal Pokémon notification and confirm it is ignored.
6. Disable monitoring and confirm subsequent notifications are ignored.
7. Clear history and confirm the count returns to zero.
8. Reboot and confirm Android retains the notification-listener permission; re-open the app to verify status.
