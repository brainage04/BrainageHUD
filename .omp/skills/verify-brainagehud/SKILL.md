---
name: verify-brainagehud
description: Check BrainageHUD waypoint keys, command feedback and world markers on a Fabric client connected to a dedicated server.
---

# Verify BrainageHUD

## Doctor

Use a fresh checkout for each run. Read `skill://verify-brainagehud/features/README.md` before launch. Check both wrappers and Nomad capacity:

```bash
sibling=/srv/agent-ssd1/verify-siblings/hudrendererlib-main/HudRendererLib
test -x ./gradlew && test -x "$sibling/gradlew" && test ! -e waypoint-proof && nomad-heavy --status
```

Check the 12G reservation against the `gametests` gate in `~/agent-work/verify/repos/BrainageHUD.toml`. Require a ready node that can fit it. After a failure, check the log below and repeat Doctor in a new checkout.

## Launch

Run once for all three recipes. The flat server is ready when the player `joined the game`.

```bash
proof=~/agent-work/BrainageHUD/verify/waypoints/$(date +%s)
mkdir -p "$proof"
nomad-heavy --mem 12G --checkout "$PWD" --sibling "$sibling" --fetch waypoint-proof --cleanup -- bash -ec '
  mkdir waypoint-proof
  (cd ../HudRendererLib && ./gradlew --no-daemon --console=plain -q publishAllPublicationsToLocalRepository)
  ./gradlew --no-daemon --console=plain runAllGameTests
  cp fabric/build/run/clientGameTest/screenshots/*_{waypoints-screen,chat-feedback,waypoints-in-world}.png waypoint-proof/
' > "$proof/run.log" 2>&1
```

## Drive

Follow `waypoints`, `chat-feedback` and `waypoints-in-world` in `BrainageHUDClientGameTest.java`. The client presses `B` and `U`, changes World Centre visibility, runs chat commands and views the markers. Keep the same world throughout.

## Evidence

If the copy fails, read the absolute paths in the screenshot messages. The reference run wrote numbered files under `fabric/build/run/clientGameTest/screenshots/` (`~/agent-work/ui-prompts-5654/verify/BrainageHUD/run.log:248,361,367,379,442`).

Require exit zero. Check `run.log` for the join, `Waypoints screen screenshot`, `Chat feedback screenshot`, `Waypoints in world screenshot` and `BUILD SUCCESSFUL` in order. Open each numbered image and compare it with its recipe. Report missing images separately from failed game assertions.

## Cleanup

Move the fetched directory with `mv waypoint-proof "$proof/"` even after a partial capture. Nomad removes the remote checkout. Discard only your disposable checkout. Reopen `"$proof/run.log"` and the three images under `"$proof/waypoint-proof"` after cleanup.
