![Terra Profunda, formerly The Long Descent](docs/banner.png)

# Terra Profunda

**From the highest peaks to the darkest depths.**

Formerly **The Long Descent**. Older releases, filenames, artwork and in-game labels may still use that name. The existing mod ID `descent` is unchanged.

**Minecraft Java 1.21.1 · NeoForge 21.1.269 · Java 21**

[Releases](https://github.com/Sgtwaffles22/terra-profunda/releases) · [Clean source ZIP](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v3.9.3/the-long-descent-3.9.3-source.zip) · [Report an issue](https://github.com/Sgtwaffles22/terra-profunda/issues)

Descend from the Overworld through nine cave biomes, underground rivers and huge ocean trenches to the Abyss at Y −2032. Terra Profunda focuses on world generation and exploration, with configurable geology, deep oceans and the option to place the Nether beneath the Overworld.

## Features

- **Deep underground worlds:** expansive caverns, distinct cave biomes, faults, underground water and optional surface cracks and sinkholes.
- **Hadal oceans:** configurable ocean sizes, continental shelves and deep trenches.
- **Integrated Nether:** choose a Nether beneath the caves or keep the separate vanilla Nether dimension.
- **Ore generation:** vanilla minerals throughout the deep cave region, with optional compatible ores from other mods.
- **Rendering:** optional Distant Horizons and Sodium support for exploring unusually tall worlds.

## Sandy foundations · 3.9.3

[Download 3.9.3 (original release)](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v3.9.3/the-long-descent-1.21.1-3.9.3.jar) · [Release notes](https://github.com/Sgtwaffles22/terra-profunda/releases/tag/v3.9.3)

New shipwrecks and ocean monuments in Hadal Depths now sit on three layers of sand over solid rock. The sand continues across the border around each monument. Underwater ruins and ocean ruined portals use the same foundation, with their own structure blocks placed afterward.

Placement heights, ocean depths, beached wrecks and trial chambers are unchanged. Previously generated chunks keep their original blocks. To compare a particular site, create a fresh world with the same seed and ocean settings.

## Frozen ocean visibility · 3.9.2

In 3.9.1, looking down from a boat or flying over a frozen ocean could reveal bright streaks in the water. The renderer skipped the entire column beneath each iceberg. It now draws the deep ocean backdrop and tint wherever open water resumes below the ice. Actual openings, solid floors and the ice itself stay visible.

This applies to existing chunks without changing terrain or requiring a cache reset. To test, look down at an angle beside an iceberg in a deep ocean. Move past it in a boat, then dive to check that the underwater view returns.

## Integrated Nether lighting · 3.9.1

The integrated Nether keeps the Overworld’s light response when you cross its upper boundary. Dark corners stay dark, local lights still illuminate blocks and the Nether fog still appears. The separate Nether dimension keeps its own lighting. This client fix applies in existing chunks without regenerating terrain or clearing caches.

## Sandy ocean floors · 3.9.0

New Hadal Depths ocean floors have **three blocks of sand over solid rock**. The sand replaces the upper rock layers, so water depth stays the same. Vents, underwater openings and structures keep their own materials. Explore new chunks to see the change. Existing chunks keep their previous ocean floor.

**World compatibility.** Worlds on the 3.9 terrain series keep their settings. The 3.9 series removed the custom ores, equipment and caches from 3.8.2. Saving an older world can permanently remove those blocks and items.

## Deep ocean dives

In a Hadal Depths ocean, the first 24 blocks of water stay clear. At 224 blocks down, unlit water is nearly black. Light sources still work, and Night Vision or Conduit Power reduces the added darkness. Stay at least 160 blocks down for 12–30 seconds to hear a distant groan. The call is ambient and supports subtitles.

**Dive fade** and **Deep calls** can be switched off independently under **Mods → The Long Descent → Config**. Use Minecraft’s Ambient/Environment volume to adjust the call.

**Abandoned Mines is optional.** Version 1.3.4 supports terrain 3.9.3. If you use Mines, keep the companion separate and use matching versions on the server and each client.

## Start a world

1. Install one matching mod version on both the client and server. Distant Horizons, Sodium and Create are optional.
2. Select **Create New World → World → World Type → Hadal Depths**. The Default world type keeps Minecraft’s standard height.
3. Leave **Large Oceans** off for the usual continent layout, or enable it for wider seas. Choose **Integrated Nether** independently. **Advanced** includes settings for trench depth, cave biomes and surface openings.

Back up existing worlds before updating. Terrain changes only affect new chunks and can leave seams at older borders. Remove the obsolete standalone Long Descent Horizons companion. Keep Distant Horizons itself if you use it.

## Documentation

- [World settings, installation and building from source](GUIDE.md)
- [Performance and compatibility tests](PERFORMANCE.md)
- [Stable 3.8.2 equipment guide](https://github.com/Sgtwaffles22/terra-profunda/blob/v3.8.2/EQUIPMENT.md)
- [Release history and downloads](https://github.com/Sgtwaffles22/terra-profunda/releases)
