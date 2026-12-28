# Shardbound (Fabric, Minecraft 1.21.11)

An original single-player shard-power mod.

**Status: not yet compiled or tested.**

## Build
- On your computer: install JDK 21 and Gradle 9.2.0, then run `gradle build` in this folder.
- Or on GitHub: put these files (including `.github`) in a repository, open Actions, and download `shardbound-jar`.

The mod is `build/libs/shardbound-1.0.0.jar`. Put it and Fabric API in your own `.minecraft/mods` folder, with Fabric Loader installed.

## Play
You get one random shard when you first enter a world. Keep it in your inventory for the passive; right-click it for the ability.

| Shard | Passive | Ability (cooldown) |
|---|---|---|
| Cinder | Fire Resistance | Flare: damage and ignite nearby creatures (45s) |
| Riptide | Water Breathing | Surge: heal and push creatures away (45s) |
| Zephyr | Speed | Leap: dash forward (15s) |
| Bastion | Haste | Bulwark: Resistance and Absorption (60s) |
| Hollow | Night Vision | Eclipse: blind and slow nearby creatures (60s) |

Energy runs 0 to 5 and starts at 5. Dying costs 1. Every 10 hostile mob kills give 1 back, or an Energy Cell if you are full.
Each hostile kill also has a 2% chance to give you a random shard.
At 0 your shards stop working until you regain energy. Shards drop on death, so go back and collect them.
Don't use shard items in crafting, or you will lose them.

## Commands
- `/shard energy`
- `/shard withdraw` turns 1 energy into a Cell
- `/shard give <your name> <cinder|riptide|zephyr|bastion|hollow|cell>` (needs cheats enabled)
