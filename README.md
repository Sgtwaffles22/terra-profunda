<p align="center">
  <img src="docs/logo.png" alt="The Long Descent logo" width="280">
</p>

# The Long Descent

**A deeper Minecraft adventure.** Explore a world that extends more than 2,000 blocks beneath the surface, from luminous caverns and underground settlements to the lava seas of the Nether. Build railways and lifts, discover new resources and take on the dangers of the depths.

**Minecraft Java 1.21.1 · NeoForge 21.1.269 · Java 21**

[Download the latest release](https://github.com/Sgtwaffles22/the-long-descent/releases/latest) · [Full documentation](GUIDE.md) · [Report an issue](https://github.com/Sgtwaffles22/the-long-descent/issues)

## Features

- **Deep world generation:** layered cave biomes, unique ores and a basalt reef beneath the lava sea.
- **Hadal Depths and Large Oceans:** dramatic continental shelves, submerged mountain ranges, trenches, islands and seabed structures.
- **Choose your Nether:** descend into an integrated Nether or keep the separate vanilla dimension in the ocean presets.
- **Optional expansion modules:** underground societies, creatures and bosses, exploration rewards, industrial machines, lifts and railway systems.
- **Mod compatibility:** optional Create integration and configurable bridges for modded Nether biomes, structures, mobs, features and ores.
- **Performance options:** vertical rendering and deep-ocean optimizations help manage unusually tall worlds.

## World types

Choose your world type when creating a new world. The build ceiling remains Y 319.

| World type | Dedicated server `level-type` | Nether begins | World floor |
|---|---|---:|---:|
| The Long Descent | `descent:long_descent` | −1000 | −2000 |
| Beyond Bedrock | `descent:beyond` | −1000 | −2032 |
| Hadal Depths – Integrated Nether | `descent:hadal` | −1777 | −2032 |
| Hadal Depths – Vanilla Nether | `descent:hadal_vanilla` | Separate dimension | −2032 |
| Large Oceans – Integrated Nether | `descent:large_oceans` | −1777 | −2032 |
| Large Oceans – Vanilla Nether | `descent:large_oceans_vanilla` | Separate dimension | −2032 |

Hadal Depths keeps regular Minecraft coastlines; Large Oceans expands seas and adds scattered islands. The integrated Nether unlocks portal travel as players reach its depth threshold. The vanilla Nether presets retain normal Overworld rules and a separate Nether.

## Choose your installation

1. Install [NeoForge](https://neoforged.net/) for Minecraft **1.21.1** and use Java 21. The tested NeoForge build is **21.1.269**.
2. Download the core JAR from the [latest release](https://github.com/Sgtwaffles22/the-long-descent/releases/latest), or extract the complete ZIP for the core and all four companions.
3. Put the JARs you want in the instance's `mods` directory. Use matching versions and the same companion selection on clients and server.
4. In **Create New World → World → World Type**, choose a Descent preset. From 3.3.1, select **Hadal Depths**, choose the **Large Oceans** and **Integrated Nether** checkboxes, then select **Done**. For a dedicated server, set `level-type` in `server.properties` before first generation.

The core works on its own. It adds terrain, caves, ores, reef, portal rules and performance settings without custom mobs, equipment, machines or a guidebook. **Create is optional.**

| Companion | What it adds |
|---|---|
| [Industry](GUIDE.md#railways) | Lifts, tunnel borers, railways, cargo, machines and optional Create drives |
| [Inhabitants](GUIDE.md#underground-settlements) | Settlements, residents, markets, trade, contracts and town development |
| [Creatures](GUIDE.md#creatures-and-boss-challenges) | Cave wildlife, monsters, champions, bosses and trophies |
| [Exploration](GUIDE.md#miners-field-guide) | Field Guide, journal, shard effects, equipment, vaults and Hearts |

![Railway and lift models](docs/railway.png)

## Upgrading an existing world

**Back up your world, mods and configuration before updating.** Upgrade the core and installed companions together. Removing a companion can permanently remove its saved blocks, items or entities. Existing worlds retain their original generator; changing the server's level type does not convert a save. Newly generated chunks may meet older terrain abruptly.

For a 2.3.4 save, follow the [migration instructions](GUIDE.md#upgrading-from-234). For terrain-only play, start a fresh world rather than removing content from an existing one.

## Documentation

| Topic | Guide |
|---|---|
| World generation and deep oceans | [Hadal Depths](GUIDE.md#hadal-depths) · [Beyond Bedrock](GUIDE.md#beyond-bedrock) |
| Gameplay and exploration | [Field Guide](GUIDE.md#miners-field-guide) · [Equipment](GUIDE.md#expedition-equipment) · [Boss challenges](GUIDE.md#creatures-and-boss-challenges) |
| Industry and settlements | [Railways](GUIDE.md#railways) · [Lifts](GUIDE.md#riding-the-lift) · [Settlements](GUIDE.md#underground-settlements) |
| Configuration and compatibility | [Performance](GUIDE.md#client-and-server-performance) · [Nether mechanics](GUIDE.md#nether-mechanics) · [Ore compatibility](GUIDE.md#ore-compatibility) |
| Development | [Build and test](GUIDE.md#build-and-test) |

Tall chunks can increase memory use and generation time. Start with a shorter render distance and increase it gradually. Full modpack play, GPU performance and live multiplayer require separate in-game testing.

## Support

Found a bug? [Open an issue](https://github.com/Sgtwaffles22/the-long-descent/issues) with your Minecraft, NeoForge and mod versions, selected world type, installed companions, steps to reproduce and relevant log output.
