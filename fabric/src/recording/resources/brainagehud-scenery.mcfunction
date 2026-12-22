gamerule advance_time false
gamerule advance_weather false
gamerule spawn_mobs false
weather clear
time set noon

# The walk: plains, desert, snow, then a hut with a torch
fillbiome 12 -64 -24 23 -48 24 minecraft:desert
fillbiome 24 -64 -24 43 -48 24 minecraft:snowy_plains
fill 12 -61 -24 23 -61 24 minecraft:sand
place feature minecraft:spruce 28 -60 -7
place feature minecraft:spruce 30 -60 8
fill 24 -60 -24 43 -60 24 minecraft:snow keep
setblock 17 -60 -3 minecraft:cactus
setblock 20 -60 5 minecraft:cactus
setblock 14 -60 4 minecraft:dead_bush
setblock 21 -60 -5 minecraft:dead_bush
place feature minecraft:oak 11 -60 -21
place feature minecraft:oak 7 -60 14
fill 33 -61 -3 41 -57 3 minecraft:spruce_planks hollow
fill 33 -60 0 33 -59 0 minecraft:air
setblock 40 -58 0 minecraft:wall_torch[facing=west]

# The pond beside the spawn eggs, and a fence that keeps the animals out of the camera
fill 4 -62 50 8 -61 54 minecraft:water
fill -8 -60 49 12 -60 49 minecraft:oak_fence[east=true,west=true]
place feature minecraft:oak 13 -60 102
place feature minecraft:oak -12 -60 106

# A deep lake and a puddle of the same size
fill -8 -63 115 13 -61 134 minecraft:water
fill 24 -61 115 45 -61 134 minecraft:water
place feature minecraft:oak 18 -60 137

# The cave in its hill
fill -62 -60 34 -32 -59 70 minecraft:moss_block
fill -60 -58 36 -34 -57 68 minecraft:moss_block
fill -58 -56 38 -36 -55 66 minecraft:moss_block
fill -56 -54 40 -38 -52 64 minecraft:moss_block
place feature minecraft:oak -47 -51 48
place feature minecraft:oak -43 -51 59
fill -54 -61 42 -40 -54 62 minecraft:stone
fill -51 -60 45 -44 -56 56 minecraft:air
fill -49 -60 57 -47 -57 59 minecraft:air
setblock -52 -59 50 minecraft:coal_ore
setblock -52 -58 50 minecraft:coal_ore
setblock -52 -58 51 minecraft:coal_ore
setblock -45 -58 57 minecraft:iron_ore
setblock -45 -59 57 minecraft:iron_ore
setblock -50 -57 57 minecraft:diamond_ore
setblock -43 -59 52 minecraft:gold_ore
fill -45 -60 53 -44 -60 56 minecraft:gravel
setblock -51 -60 56 minecraft:cobblestone
