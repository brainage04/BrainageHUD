# BrainageHUD

BrainageHUD adds configurable HUD elements, waypoints and enchantment information. Choose the client jar for Fabric or NeoForge 26.4.1, Forge 1.8.9 or Forge 1.7.10.

## Features

- **Position HUD**: block and chunk positions, C and E counters, direction (including +/- X/Z), rotation (wrapped or unwrapped/true, always or when holding certain items), light levels, biome
- **Network HUD**: ping + TPS (green/yellow/red for good/meh/bad)
- **Performance HUD**: FPS, RAM + CPU usage, GPU usage + frame times
- **Date/Time HUD**: date, time (12/24 hour), timezone
- **Motion HUD**: X/Y/Z speed, horizontal speed in blocks per second/tick
- **Entity HUD**: entities loaded (grouped into creatures, water creatures, ambient mobs, monsters, others)
- **Projectile HUD**: counters for arrows, snowballs, eggs, ender pearls and wind charges (inventory and per slot)
- **Food HUD**: counters for all food items (inventory and per slot)
- **Reach HUD**: name, distance and coordinates of the block/entity you are looking at
- **Toggle Sprint HUD**: movement state (walking/sneaking/sprinting, vanilla/toggled)
- **Armor Info HUD**: durability, names, icons of armor, main hand and off hand items
- **Keystrokes HUD**: WASD, Space, left and right mouse buttons (LMB/RMB), clicks per second (CPS)
- **Enchant Info HUD**: held item's current + missing enchants in a compact or full format, with enchantments that cannot be combined grouped together in the missing list (e.g. `Fortune / Silk Touch`), blacklisted enchantments never listed as missing, and enchantments at their maximum level shown in bold in item tooltips
- **Item Log HUD**: the items you gain or lose as `[icon] +3x Item Name` or `[icon] -3x Item Name`, one row per item type with its net change, fading out after a few seconds
- **Status Effect HUD**: active status effects with icons, levels and remaining duration
- **Subtitles HUD**: the game's subtitles with their direction arrows, in place of the game's own box (switches Show Subtitles on once)
- **Fishing HUD**: open water status (decides whether treasure can be caught) + chance of catching a fish, treasure or junk while a bobber is thrown
- **Waypoints**: saved per world, drawn in your current dimension in their own colors with a beacon beam, a spinning gem and a name and distance label, plus a built-in World Center waypoint in every dimension

## Requirements

### Forge 1.8.9 and 1.7.10

Use Java 8 and Forge 11.15.1.2318 (1.8.9) or 10.13.4.1614 (1.7.10). Install only the matching BrainageHUD jar. The modern libraries below aren't needed.

Remove the standalone ToggleSprint jar before launching, **not** its `config/togglesprint` folder. On first launch BrainageHUD imports compatible settings and waypoints into `config/brainagehud`. It leaves the source files alone. Existing key bindings in `options.txt` keep their original names. Right Ctrl toggles sprint and Right Shift toggles sneak by default. The HUD reports what the player is actually doing, not just whether a toggle is on.

Open settings with Numpad Minus, renderer options with Numpad Enter, or the layout editor with Numpad Plus. Drag a panel or select it and use the arrow keys. Right-click a panel for settings. **Save & Close** keeps the new layout; **Undo & Close** or Escape discards the changes. Use B to create a waypoint and U to manage waypoints.

Legacy clients use their own font, buttons and settings controls. They don't have offhand slots or wind charges. Sound names and fishing chances follow the installed game, and GPU timing requires driver support.

### Minecraft 26.4.1

- Minecraft 26.4.1
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.20.0+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.4.0.0-beta+
- [HudRendererLib](https://github.com/brainage04/HudRendererLib) 1.0.0+ ([download the latest release](https://github.com/brainage04/HudRendererLib/releases/latest))
- [Cloth Config](https://modrinth.com/mod/cloth-config) 26.4.173+ ([download the latest release](https://modrinth.com/mod/cloth-config/versions))
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional on Fabric, adds a config button in the mods list) ([download the latest release](https://modrinth.com/mod/modmenu/versions))

## Commands/Keybinds

These are the 26.4.1 controls. Sprint and sneak toggles on 26.4.1 use Minecraft's own accessibility options.

- `/waypoints`, `U` (Manage Waypoints) - opens the Manage Waypoints screen (add, edit, hide/show and delete waypoints)
- `/waypoints add <name> [<x> <y> <z>]`, `B` (Create Waypoint) - adds a waypoint, where you stand when you give no coordinates or press `B` (quote names with spaces, up to 64 characters with no formatting codes, quotes or control characters)
- `/waypoints remove <name>`
- `/waypoints list`
- `/getenchants [<item>]` - lists every enchantment the held or given item can get, except blacklisted ones, grouping ones that conflict
- `/getenchantinfo <enchantment>` - shows an enchantment's ID, maximum level, conflicts and applicable items (accepts an ID like `minecraft:fortune` or `fortune`, or a case-insensitive name with spaces in quotes, and a partial name lists every match)
- `/blacklistedenchants add | remove <enchantment-id>` - edits the Enchant Info blacklist (takes an ID like `minecraft:fortune`)
- `/blacklistedenchants query` - shows the Enchant Info blacklist
- `K` (Toggle Enchant Info Compact) - switches Enchant Info between compact and full lines
- `/fullbright <amount>` - brightens (0 to 1, where 1 fully lights caves and night-time terrain) or darkens (0 to -1, where -1 is black) every light level, and 0 turns it off
- `/brainagehudconfig`, `Numpad Minus` (Open Config) - opens the config editor
- `/hudelementeditor`, `Numpad Plus` (Open Element Editor, in the HudRendererLib category) - opens [HudRendererLib's HUD element editor](https://github.com/brainage04/HudRendererLib#commandskeybinds)
- `/hudrendererlibconfig`, `Numpad Enter` (Open Config, in the HudRendererLib category) - opens [HudRendererLib's config editor](https://github.com/brainage04/HudRendererLib#commandskeybinds)
- `Inventory Stats` (unbound) - lists every occupied inventory slot in chat with its item, count and item data

The other keys are in the BrainageHUD category of the controls screen.

## Config

Every setting is in the config editor, grouped by the editor's own categories. Each category with settings of its own is collapsed below.

On Fabric and NeoForge, an invalid setting falls back to its default where possible. If the config or waypoints file can't be read, the next save keeps a copy beside it with the suffix `.unreadable`. On legacy Forge, BrainageHUD leaves unreadable files in place and skips saving them.

Every HUD element has the same Core Settings:

- **Enabled**
- **X Coordinate**
- **Y Coordinate**
- **Element Anchor**
- **Element Name**

Elements can be linked in the HUD element editor. By default, Performance, Network and Status Effect hang below Position. Date/Time is beside Keystrokes, with Item Log below it. Food, Entity and Motion stand on Projectile at the bottom right. Enchant Info is beside Position, and Fishing is below Reach. A linked element follows the one it hangs on, so its X Coordinate, Y Coordinate and Element Anchor only count once it is unlinked. A list that has too little room gets shorter and says how many lines are left out.

Every HUD element also has Style Overrides, which override the global settings in [HudRendererLib's config editor](https://github.com/brainage04/HudRendererLib#config):

- **Text Color**
- **Text Style**: what keeps text readable on a bright background: the game's shadow (Shadow), the outline of a glowing sign (Outline), or a box behind the element (Backdrop). The global default is Backdrop.
- **Backdrop Opacity**: how dark the box of the Backdrop style is
- **Padding**
- **Max Width**
- **Number Spacing**: keeps an element as wide as its longest numbers need (Spaces), also with leading zeros (Fill), or not at all (Off). The default is Spaces for the Position, Food, Entity, Projectile, Motion, Toggle Sprint and Armor Info HUDs, and Global for the others
- **Lines**: for each kind of line, whether its name is shown and how many spaces are behind the name. By default X, Y and Z have one space, and direction, rotation and light show no name
- **Text Alignment**: where the name and the value of each line go. Edges puts them at both edges of the element. Center, Left and Right keep them together. The default is Automatic: Edges for the lists (Position, Performance, Network, Food, Entity, Projectile, Motion, Toggle Sprint and Armor Info HUDs), and for the others the side of the screen that the element is on

Waypoints are saved per world (singleplayer save or server address) in `config/brainagehud/waypoints.json`.

<details>
<summary>Position HUD</summary>

- **C Counter**: shows how many of the 16x16x16 chunk sections around the player are rendered, out of all of them, as on the F3 debug screen
- **E Counter**: shows how many entities are rendered, out of all loaded ones, and the simulation distance (SD), as on the F3 debug screen
- **Position Decimal Places**
- **Rotation Decimal Places**
- **Rotation Only With Farming Tool**
- **Show Biome**
- **Show Chunk Position**
- **Show Direction**
- **Show Light**
- **Show Position**
- **Show Rotation**
- **Show True Yaw**: when your yaw has wound past ±180°, also show the raw value the game stores

</details>

<details>
<summary>Network HUD</summary>

- **Color Values**
- **Ping Intervals Tracked**
- **Show Ping**
- **Show TPS**
- **TPS Decimal Places**
- **TPS Intervals Tracked**: how many of the server's game time reports (sent about once a second) the TPS is averaged over
- **Update Ping Tick Interval**

</details>

<details>
<summary>Performance HUD</summary>

- **Show CPU Usage**
- **Show FPS**
- **Show GPU Frame Time**
- **Show GPU Usage**
- **Show RAM Usage**

</details>

<details>
<summary>Date/Time HUD</summary>

- **Show Date**
- **Show Time**
- **Show Timezone**
- **Twelve Hour Format**

</details>

<details>
<summary>Motion HUD</summary>

- **Decimal Places**
- **Show Axes**
- **Show Blocks Per Tick**
- **Show Horizontal Speed**

</details>

<details>
<summary>Entity HUD</summary>

- **Show Ambient**: bats
- **Show Creatures**: animals and other friendly mobs, such as cows, sheep, wolves and the wandering trader
- **Show Monsters**: hostile mobs, such as zombies, creepers and the Ender Dragon
- **Show Others**: everything that is not one of the other groups, such as players, villagers, iron golems, dropped items, arrows, experience orbs, boats and minecarts
- **Show Water Creatures**: squid, dolphins, fish and axolotls

</details>

<details>
<summary>Projectile HUD</summary>

- **Show Arrows**
- **Show Eggs**
- **Show Ender Pearls**
- **Show Slot Counts**
- **Show Snowballs**
- **Show Wind Charges**

</details>

<details>
<summary>Food HUD</summary>

- **Show Slot Counts**

</details>

<details>
<summary>Reach HUD</summary>

- **Decimal Places**
- **Show Coordinates**
- **Show Name**
- **Update On Attack Click**: refresh only when attack changes from released to pressed

</details>

<details>
<summary>Toggle Sprint HUD</summary>

- **Show Internal Values**: also show the game's toggle setting and the key's state for sprint and sneak, for debugging

</details>

<details>
<summary>Armor Info HUD</summary>

- **Durability Decimal Places**
- **Durability Format**: switch between displaying the durability as a percentage, fraction or number (fraction without the denominator), or not at all
- **Show Armor**
- **Show Durability Bar**
- **Show Item Names**
- **Show Main Hand**
- **Show Off Hand**

</details>

<details>
<summary>Keystrokes HUD</summary>

- **Clicks Per Second Format**: which clicks per second to show under the keys: none, left click, right click or both
- **Key Backdrop Opacity**
- **Show Mouse Buttons**
- **Show Space**
- **Show WASD**

</details>

<details>
<summary>Item Log HUD</summary>

- **Fade Seconds**: how long a row stays after the last time its item changed
- **Max Entries**: the most rows shown at once, where the oldest change makes room for a new one. Fewer are shown when its stack has too little room
- **Scale Percent**: scales the whole list, icons and text

</details>

<details>
<summary>Enchant Info HUD</summary>

- **Compact Mode**: on by default, the item's enchantments share one line with their levels (`Sharpness III, Unbreaking III`) and the missing enchantments share another (`Missing: Fire Aspect, Looting, Mending`) without maximum levels. A line wraps before it would reach another HUD element in the same band of the screen, or the element's Max Width override when that is narrower. A missing list of more than six lines ends with a count, such as "+24 more". Off, each enchantment and each missing choice gets its own line, with the maximum level after any enchantment below it
- **Show Enchantments**
- **Show Item Name**
- **Show Max Levels**
- **Show Missing Enchantments**
- **Show Missing Header**: shows "Missing:" before the missing enchantments

</details>

<details>
<summary>Enchant Info</summary>

- **Blacklisted Enchantment IDs**: enchantments that are never listed as missing or by `/getenchants`, by default the curses and the enchantments that are usually annoying or inferior to others
- **Highlight Max Level Enchants**: makes enchantments at their maximum level bold in item tooltips

</details>

<details>
<summary>Status Effect HUD</summary>

- **Hide Vanilla Status Effects**: hides the game's own status effect icons while this HUD is on, which is the default. Turning off Show Vanilla Status Effects in [HudRendererLib's config editor](https://github.com/brainage04/HudRendererLib#config) hides them everywhere
- **Show Durations**
- **Show Icons**

</details>

<details>
<summary>Waypoints</summary>

- **Always Show Names**: shows every waypoint's name, otherwise beyond 16 blocks only the waypoint you look at shows its name and the others show their distance
- **Label Scale Percent**
- **Show Beams**
- **Show In World**
- **Show Labels**
- **Show Markers**
- **Show World Center**: the built-in waypoint at 0, 63, 0 in every dimension, listed first on the Manage Waypoints screen where it can be hidden or shown but not edited or deleted
- **World Center Color**

</details>

<details>
<summary>Quality of Life</summary>

- **Fullbright**: brightens or darkens all light levels, with 0 meaning off

</details>

Dragging and nudging elements in the element editor is explained in [HudRendererLib's README](https://github.com/brainage04/HudRendererLib#commandskeybinds). The editor's Help button lists the controls.

The default layout fits a GUI of 427x240 units or more, which every 16:9 window has at every GUI scale. In a narrower window, such as 640x480, elements can overlap, so move them in the element editor or turn some off.

The Armor Info HUD sits on the right of the hotbar until you move it. The lists at the bottom right go above it where they would meet.

The Reach and Fishing HUDs start one Screen Margin below the crosshair, and their Y Coordinate moves them from there. While you aim at a mob with a weapon that has a cooldown, they start below the attack indicator.

A small GUI has no room for every element. On the left, the Network HUD is left out first, then the Performance HUD. On the right it is the Item Log HUD, then the Entity, Motion and Food HUDs.

Elements move to the nearest free place when the game's status effects, boss bars or scoreboard come too close, which [HudRendererLib's config editor](https://github.com/brainage04/HudRendererLib#config) can turn off.

## Credits

The ping measurement is based on [Better Ping Display](https://github.com/vladmarica/better-ping-display-fabric) by vladmarica (MIT license).

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Development](docs/DEVELOPMENT.md) - client GameTests and what the recordings show
- [Icon](docs/icon/README.md) - artwork source and credits
