![Terra Profunda](docs/banner.png)

# Terra Profunda

**From the highest peaks to the darkest depths.**

**Version 4.0.1 · Minecraft Java 1.21.1 · NeoForge 21.1.269 · Java 21**

[Download 4.0.1](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.0.1/terra-profunda-1.21.1-4.0.1.jar) · [Clean source ZIP](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.0.1/terra-profunda-4.0.1-source.zip) · [Release notes](https://github.com/Sgtwaffles22/terra-profunda/releases/tag/v4.0.1) · [Report an issue](https://github.com/Sgtwaffles22/terra-profunda/issues)

Descend from the Overworld through nine cave biomes, underground rivers and huge ocean trenches to the Abyss at Y −2032. Terra Profunda focuses on world generation and exploration, with configurable geology, deep oceans and the option to place the Nether beneath the Overworld.

## Integrated Nether visibility · 4.0.1

At 12 chunks with the default vertical range, dry caverns in the integrated Nether start fading at 32 blocks and reach black at 128. Shorter view limits still bring the fade in before the terrain ends. Mines above the Nether keep their existing visibility. This change works in existing worlds.

## Features

- **Deep underground worlds:** expansive caverns, distinct cave biomes, faults, underground water and optional surface cracks and sinkholes.
- **Hadal oceans:** configurable ocean sizes, continental shelves and deep trenches.
- **Integrated Nether:** choose a Nether beneath the caves or keep the separate vanilla Nether dimension.
- **Ore generation:** vanilla minerals throughout the deep cave region, with optional compatible ores from other mods.
- **Rendering:** optional Distant Horizons and Sodium support for exploring unusually tall worlds.

## Upgrading to 4.0.1

Formerly **The Long Descent**. Older releases, filenames and in-game labels may still use that name. Version 4.0.0 keeps the `descent` mod ID, world presets, biome IDs, commands and configuration files from 3.9.5. Existing 3.9 worlds can continue without regenerating terrain. Replace the old terrain JAR on both the server and the client. Keep only one copy.

**If you use Create: Abandoned Mines**, install [1.4.0-beta.3 (prerelease)](https://github.com/Sgtwaffles22/create-abandoned-mines/releases/tag/v1.4.0-beta.3) alongside Terra Profunda 4.0.1 on the server and every client. Beta.2.1 only supports terrain through 4.0.0. Terra Profunda also works on its own.

## Separate mine generation · 3.9.5

[Abandoned Mines](https://github.com/Sgtwaffles22/create-abandoned-mines) owns Pine Hollow, Copper Crown, The Drowned Works, their lifts and railways, and the `/descent locate mine` command. The terrain core no longer runs the legacy rail clearance check or exposes the old `Links.Transport` API. Add-ons that used that API need an update.

Vanilla mineshafts, ore distribution and natural cave shafts are unchanged. Keep Abandoned Mines installed on the server and clients for worlds that use its blocks or entities.

## Underground visibility with Distant Horizons · 3.9.4

Looking up in a dark cavern could reveal blue patches from the last surface view. The client now keeps the black distance fade in enclosed, dry caves and the integrated Nether. It skips Distant Horizons 3.5.0 terrain, fog and surface blending there. Surface rendering returns automatically when you leave the cave.

This change works in existing chunks. It leaves render distances, DH settings, cached terrain, local lighting and world generation unchanged.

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

**Dive fade** and **Deep calls** can be switched off independently under **Mods → Terra Profunda → Config**. Use Minecraft’s Ambient/Environment volume to adjust the call.

## Start a world

1. Install one matching mod version on both the client and server. Distant Horizons, Sodium and Create are optional.
2. Select **Create New World → World → World Type → Hadal Depths**. The Default world type keeps Minecraft’s standard height.
3. Leave **Large Oceans** off for the usual continent layout, or enable it for wider seas. Choose **Integrated Nether** independently. **Advanced** includes settings for trench depth, cave biomes and surface openings.

Back up existing worlds before updating. Terrain changes only affect new chunks and can leave seams at older borders. Remove the obsolete standalone `descent_horizons` companion. Keep Distant Horizons itself if you use it.

## Documentation

- [World settings, installation and building from source](GUIDE.md)
- [Performance and compatibility tests](PERFORMANCE.md)
- [Stable 3.8.2 equipment guide](https://github.com/Sgtwaffles22/terra-profunda/blob/v3.8.2/EQUIPMENT.md)
- [Release history and downloads](https://github.com/Sgtwaffles22/terra-profunda/releases)
