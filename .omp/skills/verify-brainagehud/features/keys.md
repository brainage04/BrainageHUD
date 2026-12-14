# Create and manage a waypoint

A player can mark the current block and manage World Centre visibility without entering coordinates.

## Sub-features

- `quick` saves the current position.
- `visibility` hides and restores World Centre.

## How to get to it (user POV)

Press `B` in the world. Open Manage Waypoints with `U` or `/waypoints`.

## Driving it with Fabric GameTest

Preconditions: Start with the default bindings and no saved waypoints.

- **Mark.** The launch batch presses `B` at `12, -60, -9`. Check `waypoints-screen.png` for Waypoint 1 after `U`.
- **Toggle.** Select World Centre. Check that **Edit** and **Delete** are disabled. The client clicks **Hide**, checks for **Show** and clicks it. Require the later world view to show the marker.

## Gotchas

The screen image precedes the toggle. It proves neither the restored state nor the slash command route.
