![The Long Descent — from crystal caverns to the molten depths](docs/banner.png)

# The Long Descent

**A deeper Minecraft adventure.** Explore a world that extends more than 2,000 blocks beneath the surface, from luminous caverns and underground settlements to the lava seas of the Nether. Build railways and lifts, discover new resources and take on the dangers of the depths.

**Minecraft Java 1.21.1 · NeoForge 21.1.269 · Java 21**

[Download the latest release](https://github.com/Sgtwaffles22/the-long-descent/releases/latest) · [Full documentation](GUIDE.md) · [Report an issue](https://github.com/Sgtwaffles22/the-long-descent/issues)

## Features

- **Deep world generation:** layered cave biomes, unique ores and a basalt reef beneath the lava sea.
- **Hadal Depths and Large Oceans:** continental shelves, volcanic islands, flooded caves, stone arches, bubble vents and deep trenches.
- **Choose your Nether:** descend into an integrated Nether or keep the separate vanilla dimension in the ocean presets.
- **Optional expansion modules:** underground societies, creatures and bosses, exploration rewards, industrial machines, lifts and railway systems.
- **Mod compatibility:** optional Create integration and configurable bridges for modded Nether biomes, structures, mobs, features and ores.
- **Geology and terrain previews** — Choose a preset, tune 20 terrain controls and compare seed maps and cross-sections before creating the world.

## 3.6.1 · Terrain rendering

Minecraft and your installed renderers now handle the entire in-world view. The core no longer changes Distant Horizons settings, draws an ocean backdrop, or overrides Nether visuals. Existing worlds keep their generation rules. See [ocean and distant terrain](GUIDE.md#ocean-and-distant-terrain) for upgrade details.

Start a new **Hadal Depths** world and open **Advanced Terrain Settings → Terrain presets and seed preview** for mountain ranges, river sinks, geological faults, reservoirs, volcanic islands and connected lava basins. Earlier saves keep their terrain rules. See the [terrain controls](GUIDE.md#terrain-presets-and-seed-preview).

## World types

Choose your world type when creating a new world. The table lists the server presets behind each selection. The build ceiling remains Y 319.

| World type | Dedicated server `level-type` | Nether begins | World floor |
|---|---|---:|---:|
| The Long Descent | `descent:long_descent` | −1000 | −2000 |
| Hadal Depths – Integrated Nether | `descent:hadal` | −1777 | −2032 |
| Hadal Depths – Vanilla Nether | `descent:hadal_vanilla` | Separate dimension | −2032 |
| Large Oceans – Integrated Nether | `descent:large_oceans` | −1777 | −2032 |
| Large Oceans – Vanilla Nether | `descent:large_oceans_vanilla` | Separate dimension | −2032 |

Under **Hadal Depths**, open [Advanced Terrain Settings](GUIDE.md#advanced-terrain-settings) to choose Normal, Large or Massive oceans and customize the caves, rivers, volcanic islands and Nether thickness for a new world. The table shows the defaults. The integrated Nether unlocks portal travel as players reach its depth threshold. The vanilla Nether presets retain normal Overworld rules and a separate Nether.

## Choose your installation

1. Install [NeoForge](https://neoforged.net/) for Minecraft **1.21.1** and use Java 21. The tested NeoForge build is **21.1.269**.
2. Download the core JAR from the [latest release](https://github.com/Sgtwaffles22/the-long-descent/releases/latest), or extract the complete ZIP for the core and all four companions.
3. Put the JARs you want in the instance's `mods` directory. Use matching versions and the same companion selection on clients and server.
4. In **Create New World → World → World Type**, choose a Descent preset. Select **Hadal Depths (Deep Oceans)** to configure **Large Oceans** and **Integrated Nether**, or **The Long Descent (Classic)** for the original generator. Select **Done**. For a dedicated server, set `level-type` in `server.properties` before first generation.

The core works on its own. It adds terrain, caves, ores, reef, portal rules and server optimizations without custom mobs, equipment, machines or a guidebook. **Create is optional.**

| Companion | What it adds |
|---|---|
| [Industry](GUIDE.md#railways) | Lifts, tunnel borers, railways, cargo, machines and optional Create drives |
| [Inhabitants](GUIDE.md#underground-settlements) | Settlements, residents, markets, trade, contracts and town development |
| [Creatures](GUIDE.md#creatures-and-boss-challenges) | Cave wildlife, monsters, champions, bosses and trophies |
| [Exploration](GUIDE.md#miners-field-guide) | Field Guide, journal, shard effects, equipment, vaults and Hearts |

## Upgrading an existing world

**Back up your world, mods and configuration before updating.** Upgrade the core and installed companions together. Removing a companion can permanently remove its saved blocks, items or entities. Existing worlds retain their original generator; changing the server's level type does not convert a save. Newly generated chunks may meet older terrain abruptly.

For a 2.3.4 save, follow the [migration instructions](GUIDE.md#upgrading-from-234). For terrain-only play, start a fresh world rather than removing content from an existing one.

## Documentation

| Topic | Guide |
|---|---|
| World generation and deep oceans | [Hadal Depths](GUIDE.md#hadal-depths) |
| Gameplay and exploration | [Field Guide](GUIDE.md#miners-field-guide) · [Equipment](GUIDE.md#expedition-equipment) · [Boss challenges](GUIDE.md#creatures-and-boss-challenges) |
| Industry and settlements | [Railways](GUIDE.md#railways) · [Lifts](GUIDE.md#riding-the-lift) · [Settlements](GUIDE.md#underground-settlements) |
| Configuration and compatibility | [Performance](GUIDE.md#client-and-server-performance) · [Nether mechanics](GUIDE.md#nether-mechanics) · [Ore compatibility](GUIDE.md#ore-compatibility) |
| Development | [Build and test](GUIDE.md#build-and-test) |

Tall chunks can increase memory use and generation time. Start with a shorter render distance and increase it gradually. Full modpack play, GPU performance and live multiplayer require separate in-game testing.

## Support

Found a bug? [Open an issue](https://github.com/Sgtwaffles22/the-long-descent/issues) with your Minecraft, NeoForge and mod versions, selected world type, installed companions, steps to reproduce and relevant log output.
