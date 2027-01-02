# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The client-only mod has unit tests in `fabric/src/test` and a Fabric production client GameTest in `fabric/src/gametest`. The client scenario starts and stops its own dedicated-server fixture. NeoForge server GameTests are disabled. A NeoForge client GameTest in `neoforge/src/gametest` runs the subtitle scenario that both loaders share.

## Forge builds

Use the wrapper inside `legacy/forge189` or `legacy/forge1710` with a recent Gradle JVM and a Java 8 toolchain. Run `./gradlew build` there. Install only the remapped jar from `build/libs`. On Linux, `xvfb-run -a -s '-screen 0 1920x1080x24' ./gradlew runClientChecks` runs the 1.8.9 import and gameplay checks. `./gradlew runClientChecks` in 1.7.10 starts its own Xvfb and launches the remapped mod. Both need `xdotool`, Xauth and working OpenGL.

The Forge builds share the renderer, editor, settings and waypoint model in `legacy/common`. All targets compile the Java 8-compatible movement and number formatting sources under `common`. When modern panel defaults change, run `./gradlew :fabric:exportLegacyDefaults` and review the generated JSON alongside `LegacyLayoutParityTest`. Never export from an installed player's configuration.

## Comparing movement

Use JDK 25, the pinned HudRendererLib from `gradle.properties`, Python 3 with Pillow 10.1 or newer, a dedicated 1920×1080 graphics-card X display, `xdotool` and FFmpeg with `libx264rgb` and `drawtext`. Name the display with `BRAINAGEHUD_DISPLAY=:1`, `GTR_RECORDING_DISPLAY=:1` or `/etc/gametest-recording-display` (`:1 NVIDIA`); the script rejects display `:0`, missing displays, wrong sizes and software rasterizers — there is no Xvfb fallback outside GitHub Actions CI. Run `tools/check-movement.sh /absolute/path/to/new-output` at the repository root, or dispatch the **Forge and HUD parity** workflow (its GitHub-hosted runner has no GPU and uses Xvfb software OpenGL). Each client renders at 1920×1080 and GUI scale 3.

`movement-comparison.mp4` shows real gameplay and the original-size label above it. The review film retimes each interval to one second. `comparison.tsv` measures the native screenshots and three lossless video frames preceding each checkpoint. Missing captures, incorrect text bounds, different letter shapes and colour drift fail the comparison; the raw pixel column includes the underlying terrain. The full settings, layout editor and waypoint images are for visual review, not assertions that the game versions render identical menus.

`panels.mp4` compares the other 16 HUD elements and world waypoints. Each scene shows the 300 ms immediately before the named event at 5× slow motion. All four views use the same crop. `panel-comparison.tsv` includes differences in origin and size at the checkpoint and the raw RGB difference for the still and six video samples. Live counters, timers, textures and names can change, so a difference is a review signal, not a failed test. Missing scenes, invalid bounds or incomplete video samples fail the run.

## Recordings

A recorded run films `BrainageHudShowcase` (in `fabric/src/recording`) and skips the checks of the client GameTests. A plain run does the opposite.

- The film uses GUI scale 2, one below the recording standard, so several HUD elements and the config editor fit on the screen
- The element stacks at the sides start below the recorder's debug panel and captions
- The scenery is `brainagehud-scenery.mcfunction` in `fabric/src/recording/resources`, which runs before the player joins
