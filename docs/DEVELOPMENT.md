# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The client-only mod has unit tests in `fabric/src/test` and a Fabric production client GameTest in `fabric/src/gametest`. The client scenario starts and stops its own dedicated-server fixture. NeoForge server GameTests are disabled. A NeoForge client GameTest in `neoforge/src/gametest` runs the subtitle scenario that both loaders share.

## Recordings

A recorded run films `BrainageHudShowcase` (in `fabric/src/recording`) and skips the checks of the client GameTests. A plain run does the opposite.

- The film uses GUI scale 2, one below the recording standard, so several HUD elements and the config editor fit on the screen
- The element stacks at the sides start below the recorder's debug panel and captions
- The scenery is `brainagehud-scenery.mcfunction` in `fabric/src/recording/resources`, which runs before the player joins
