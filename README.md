# The Long Descent

A NeoForge mod for **Minecraft Java 1.21.1**. Your first trip to the Nether starts with a pickaxe. Descend past the old bedrock layer, collect shards that help you survive deeper caves, and reach the Nether at **Y −1000**. The bottom of the world is **Y −2000**.

[Download the alpha](https://github.com/Sgtwaffles22/the-long-descent/releases/tag/v0.4.0) · [Get NeoForge](https://neoforged.net/) · [Report an issue](https://github.com/Sgtwaffles22/the-long-descent/issues)

## Start a world

1. Install NeoForge for Minecraft **1.21.1**. The tested build is **21.1.269** with Java 21.
2. Put `the-long-descent-1.21.1-0.4.0.jar` in the instance's `mods` directory. Use the same mod on the server and all clients. Create is optional.
3. Choose **Create New World → World → World Type → The Long Descent**. On a dedicated server, set `level-type=descent:long_descent` in `server.properties` before generating a fresh world.
4. Bring an iron pickaxe or better. Mine the glowing deposits, then hold use to consume a shard. Stock up on Rime before leaving the ice.

The preset keeps the normal build ceiling of Y 319. Existing saves retain their original generator. Keep a backup and keep the mod installed for any world using this preset. Tall chunks can increase memory use and generation time. Start with a short render distance and increase it gradually.

**Upgrading from earlier versions** — Stop the game or server, back up your world, and replace the old JAR on the server and all clients. In a Long Descent world, travel horizontally into unexplored chunks to find the new biomes. Previously generated chunks keep their terrain at every depth.

## Field guide

| Depth | Custom biome | Ore and shard effect | Custom biome spawns |
|---|---|---|---|
| −65 to −319 | Moss Hollows | Verdite · Night Vision, 120 s | Spider, zombie, bogged |
| −320 to −639 | Opal Galleries | Violet Opal · Haste II, 75 s | Cave spider, skeleton, enderman |
| −640 to −999 | Rime Vaults | Rime · Fire Resistance, 90 s | Skeleton, silverfish, enderman |
| −1000 to −1319 | Crimson Rift | Bloodstone · Strength, 45 s | Piglin, hoglin, zombified piglin |
| −1320 to −1659 | Soul Catacombs | Ghostglass · Resistance, 45 s | Wither skeleton, skeleton, ghast |
| −1660 to −2000 | Cinder Sea | Sunheart · Regeneration II, 12 s | Magma cube, blaze, wither skeleton |

The table lists intended layer boundaries and spawn pools. Minecraft blends biome edges by a few blocks and applies each creature's spawn conditions. Naturally spawning monsters gain health as depth increases. One in eight rolls a larger, faster named variant. The creatures use vanilla models. Look near Y −1110 for nether-brick outposts with blaze spawners and nether wart. Ancient debris appears near the bottom, and deep cavities fill with lava below Y −1951.

## Exploring the underground Nether

Just past Y −1000, a thin strip of Crimson Rift separates the upper caves from the mix of Nether biomes. **Nether Wastes**, **Crimson Forest**, **Warped Forest**, **Soul Sand Valley**, and **Basalt Deltas** can appear in any of the three Nether layers. The world seed determines how the regions fit together both vertically and horizontally. In the base mix, each region has a 3 in 8 chance of using the layer's custom biome and a 1 in 8 chance of using each vanilla biome.

Look for huge fungi on crimson and warped nylium, soul fire in the valleys, and columns of basalt in the deltas. The vanilla biomes use Minecraft's own biome IDs and spawn lists. With cheats enabled, try `/locate biome minecraft:warped_forest` while underground. Your depth still determines which shard ore you find and how tough the monsters are.

## Nether Fortresses and Bastion Remnants

Minecraft's **Nether Fortresses** can start in all eight base Nether biomes. **Bastion Remnants** can start in all except Basalt Deltas. With **Generate Structures** enabled, Minecraft uses its normal Nether complex spacing and weighted selection. Each site has a seed-dependent starting height between Y −1180 and −1820. Rooms and bridges extend above and below the start. The smaller outposts near Y −1110 remain.

Fortress bridges, blaze spawners, bastion layouts, and treasure use Minecraft's existing generators and loot tables. Underground piglins, piglin brutes and hoglins stay alive in their original forms. They can zombify above the Nether boundary.

With cheats enabled or permission level 2, these commands give X, Y and Z for a piece of the nearest structure.

```mcfunction
/descent locate fortress
/descent locate bastion
```

The coordinates mark the approximate center of the starting piece. Approach carefully, since the indicated block can be solid or above a drop. The normal `/locate structure minecraft:fortress` and `/locate structure minecraft:bastion_remnant` searches also work for horizontal coordinates.

## Unlock the portals

* Build and light an obsidian frame as usual. Travel stays locked for each player until their feet reach block Y −1000 or deeper in this Overworld. Spectators do not qualify. Creative mode and command teleports count.
* Reaching that depth awards **We Need to Go Deeper**, the Nether advancement root, and **The Long Descent**. Each player earns access separately.
* Enter unmounted. A portal above the threshold leads down. A portal below it leads up. Both exits stay in the same dimension at matching horizontal coordinates, without 8:1 scaling.
* The game checks the column at the lower left of the portal for an existing lit frame on the opposite side, preferring the highest match. Otherwise it looks for clear space for a new frame and platform. If no exit fits, move your frame or build a matching one manually. Avoid frames spanning Y −1000.

### Scope of the alpha

All underground Nether biomes use the mod’s cave terrain and share Overworld rules for beds, water, lava speeds, and respawn anchors. The original Nether dimension stays registered for compatibility. The mod reroutes vanilla obsidian portals in this preset. Other mods' teleporters, commands and dimension checks may still reference the separate Nether. A mod that replaces the world preset or rewrites portal handling may conflict.

## Modded Nether biomes

Install a Nether biome mod and its dependencies on the server and clients. Open a Long Descent world and look for **Long Descent Nether biome pool** in the server log. For example, Biomes O' Plenty 21.1.0.14 supplies Crystalline Chasm, Erupting Inferno, Undergrowth, Visceral Heap and Withered Abyss. With cheats enabled, try `/locate biome biomesoplenty:crystalline_chasm` underground.

At world startup the server checks the Nether generator's possible biomes and the tags `minecraft:is_nether`, `c:is_nether`, `c:is_nether_forest`, `forge:is_nether`, `neoforge:is_nether` and `descent:nether_biomes`. Modpack authors can add IDs to `data/descent/tags/worldgen/biome/nether_biomes.json` in a data pack. The loader sorts and deduplicates IDs, leaving the `minecraft` and `descent` namespaces to the base generator.

By default, **25% of regions** roll for a modded biome, with equal chances for all eligible entries. The other regions keep the original mix. If no imported biome qualifies at a depth, all regions there keep the original mix. The percentage describes the chance per region. Local coverage varies with the seed.

### Changing the mix

After opening a Long Descent world once, edit `config/long-descent-biomes.json` on the server or in the single-player instance. Restart the server or reopen the world after changes. Minecraft builds its feature and structure lists at startup, so `/reload` alone won't update the pool. Explore new chunks to see the changes.

This example excludes Visceral Heap, gives Undergrowth double weight within the first Nether layer, and adds a hypothetical untagged biome by ID.

```json
{
  "autoDiscover": true,
  "regionPercent": 25,
  "exclude": ["biomesoplenty:visceral_heap"],
  "extra": [
    {
      "biome": "biomesoplenty:undergrowth",
      "minY": -1319,
      "maxY": -1000,
      "weight": 2,
      "floor": "minecraft:grass_block"
    },
    { "biome": "example:ash_fields" }
  ]
}
```

* Set `autoDiscover` to false for explicit entries only. Set `regionPercent` from 0 to 100. Zero disables imports. The last explicit entry for an ID replaces its automatic settings. Exclusions always win.
* Only `biome` is required. Defaults are Y −2000 through −1000, weight 1 and a netherrack floor. Weights range from 1 to 1000. Minecraft samples biomes in four-block cells and blends the edges. A thin buffer near Y −1000 keeps imported biomes below the portal threshold.
* Use a solid, opaque floor block without gravity, fluid or a block entity. Missing IDs, invalid ranges, unsupported floors and conflicting feature orders are logged and skipped. Back up the world before changing the list of installed mods.

Imported biomes keep their registered IDs, spawn lists, effects and compatible features. The Long Descent supplies the cave shape and floor. A mod's separate Nether surface rules, features tied to fixed heights or checks for the Nether dimension may behave differently or be absent. Use `floor` to supply a block required by local plants, or `exclude` to skip an incompatible biome. The loader leaves each biome's structure tags intact.

## Ore compatibility

The server reads `config/long-descent-ores.json` when loading tags and on `/reload`. Changes affect newly generated chunks. Automatic detection collects other mods' blocks in `c:ores`, `c:ores/*`, `forge:ores`, and `forge:ores/*`. The log entry **Long Descent ore pools** lists the resolved blocks.

* Standard ores roll between Y −999 and −65. The netherrack host tag or a block path starting with `nether_` or `netherrack_` selects the Y −1994 to −1000 pool.
* Each populated pool shares 24 attempts per chunk by default. Each attempt picks a block and tries a random walk of up to five placements in suitable rock. The mod leaves the original mod's ore generation in place.
* The shared tags do not encode a mod's intended rarity, biome restrictions, or progression. Use exclusions and explicit rules to keep a modpack balanced. Air, fluid-bearing default states, falling blocks and block entities are skipped.
* Create 6.0.10 supplies both zinc ore variants through the shared tags. No extra configuration is needed.

For example, the following configuration excludes regular zinc and moves deepslate zinc into the Opal Galleries. Replace the explicit block ID to add an untagged ore from another mod. An explicit rule removes that ID from automatic selection. Exclusions take precedence.

```json
{
  "autoDiscover": true,
  "attemptsPerChunk": 24,
  "veinSize": 5,
  "exclude": ["create:zinc_ore"],
  "extra": [
    {
      "block": "create:deepslate_zinc_ore",
      "minY": -639,
      "maxY": -320,
      "attempts": 8,
      "size": 5
    }
  ]
}
```

Use inclusive heights from −1994 to −65. Attempts range from 0 to 256 and size from 1 to 32. Set `autoDiscover` to false for explicit entries only. The initial configuration has empty `exclude` and `extra` lists.

## Build and test

Use a JDK with Java 21 support, Python 3.10+, and the [NeoForge 21.1.269 installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.269/neoforge-21.1.269-installer.jar). Install server files into a clean directory to provide the mapped libraries. The build compiles against those local files. Only the mod's classes and resources go into the output JAR.

```sh
java -jar neoforge-21.1.269-installer.jar --installServer build/deps
python3 build.py build/deps/libraries
```

The JAR is under `build/`. Run the optional integration tests on Linux with Java 21. Use `--java /absolute/path/to/java` to select a runtime.

```sh
python3 build.py build/deps/libraries --test
python3 build.py build/deps/libraries --test --test-biomes
python3 build.py build/deps/libraries --test --create /path/to/create.jar --mod /path/to/BiomesOPlenty.jar --mod /path/to/TerraBlender.jar --mod /path/to/GlitchCore.jar
```

The test launcher creates a temporary GameTest world. It checks biome and monster pools, monster health scaling, bedrock, ore placement and drops, individual advancement gating, and portal destinations in both directions. The biome test checks all three Nether layers across two seeds, then inspects generated chunks for all eight biome IDs, the upper boundary, ground materials, and both kinds of huge fungus. The optional `--test-biomes` fixture checks discovery, exclusions, manual depth and floor settings, missing IDs and conflicting feature order. The Biomes O' Plenty test checks its five registered Nether biomes and looks for modded blocks underground. The structure test samples 25 potential sites, checks all generated bounds, tests both locator commands, and inspects generated spawner and loot data. It checks for zinc when Create is present. See `build/probe.log` for results. The test launcher and probe mod are excluded from the release JAR. Client visuals and live multiplayer behavior still need in-game playtesting.
