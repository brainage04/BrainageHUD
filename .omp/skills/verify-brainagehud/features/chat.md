# Check waypoint feedback

Players can distinguish invalid coordinates from a successful save and read the saved position back in chat.

## Sub-features

- `usage` explains an invalid add.
- `list` shows saved names and dimensions.

## How to get to it (user POV)

Open chat and enter `/waypoints add` or `/waypoints list`.

## Driving it with Fabric GameTest

Preconditions: Keep Waypoint 1 from the key sequence.

- **Reject.** The batch sends `/waypoints add` and `/waypoints add Base 1 two 3`. Check `chat-feedback.png` for red usage text.
- **List.** After `/waypoints list`, check the white header and `Waypoint 1 12, -60, -9 (Overworld)` against the green creation message.

## Gotchas

The list entry has no mod prefix. A usage message alone cannot prove the list still contains the saved point.
