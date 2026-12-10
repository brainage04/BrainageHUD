# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

Run Gradle with `heavy --mem 6G`.

The client-only mod has unit tests in `fabric/src/test` and a Fabric production client GameTest in `fabric/src/gametest`. The client scenario starts and stops its own dedicated-server fixture. NeoForge server GameTests are disabled, and `build` still compiles and packages both loaders.

## Recordings

Recordings use a 1920x1080 window at GUI scale 2. The recorded scenes differ from a plain run in these ways:

- The fixture moves HUDs clear of the title card and restores their settings afterwards
- Command scenes expand chat and label the exact command, so long enchantment lists stay visible
- The lighting scene hides the Reach HUD and waypoint labels, so its brightness measurement samples terrain and not overlaid text
- Window-resize checks and large diagnostic screenshots run only outside recordings, so resizing does not crop the video
