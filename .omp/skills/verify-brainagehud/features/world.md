# Find a marker in the world

The world view shows a nearby waypoint, a distant marker and World Centre at once.

## Sub-features

- `near` identifies the saved point.
- `centre` shows the beam meeting the ground.

## How to get to it (user POV)

Close Manage Waypoints and look toward the saved point with World Centre visible.

## Driving it with Fabric GameTest

Preconditions: Restore World Centre and keep Waypoint 1.

- **Look south.** The batch places the player at `12.5, -60, -20.5` facing south. Open `waypoints-in-world.png` and locate Waypoint 1 and the distant distance label.
- **Check depth.** Inspect the white beam at ground level. Require the batch to finish after the ground check.

## Gotchas

The fixture supplies Far Base and moves the player. This view does not verify adding Far Base through chat or walking to the marker.
