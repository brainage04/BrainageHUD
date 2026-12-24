# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The client-only mod has unit tests in `fabric/src/test` and a Fabric production client GameTest in `fabric/src/gametest`. The client scenario starts and stops its own dedicated-server fixture. NeoForge server GameTests are disabled. A NeoForge client GameTest in `neoforge/src/gametest` runs the subtitle scenario that both loaders share.

## Recordings

Recordings use a 1920x1080 window at GUI scale 2. The recorded scenes differ from a plain run in these ways:

- Command scenes expand chat and label the exact command, so long enchantment lists stay visible
- The lighting scene hides the Reach HUD and waypoint labels, so its brightness measurement samples terrain and not overlaid text
- Window-resize checks and large diagnostic screenshots run only outside recordings, so resizing does not crop the video
