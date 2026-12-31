![Terra Profunda](docs/banner.png)

# Terra Profunda

**From the highest peaks to the darkest depths.**

**Final release 4.1.12 · Minecraft Java 1.21.1 · NeoForge 21.1.269 · Java 21**

[Download 4.1.12](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.1.12/terra-profunda-1.21.1-4.1.12.jar) · [Clean source ZIP](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.1.12/terra-profunda-4.1.12-source.zip) · [Release notes](https://github.com/Sgtwaffles22/terra-profunda/releases/tag/v4.1.12) · [Report an issue](https://github.com/Sgtwaffles22/terra-profunda/issues)

Descend from the Overworld through nine cave biomes, underground rivers and huge ocean trenches to the Abyss at Y −2032. Terra Profunda focuses on world generation and exploration, with configurable geology, deep oceans and the option to place the Nether beneath the Overworld.

## Distant terrain in 4.1.12

In singleplayer with managed generation and at least 128 chunks of DH distance, Terra Profunda defers large surface tiles that fall completely outside both the camera and zoom target circles. It keeps a two-chunk margin, including every partially visible tile. DH can reconsider deferred tiles on the next retrieval pass. The 4.1.11 request order and delayed edge recovery stay in effect.

Adaptive generation now responds when a server tick reaches 75 ms or two consecutive ticks take at least 50 ms each. It briefly limits DH worker runtime to 25% or less and restores it gradually. Worker count and target distance stay the same.

The renderer can reuse the sorting order for identical vertical layouts. Colors, lighting and materials still come from the current column. Diving continues to restore full underwater detail.

## Distant terrain in 4.1.11

After startup, if you stay still and a distant surface tile remains missing for 15 seconds, Terra Profunda can use an existing spare preview slot to request it. This applies to 64-by-64-chunk tiles that overlap the outer quarter of the view at a DH radius of at least 128 chunks. DH still decides which requests it will accept. Moving to another chunk or changing the radius resets the timer.

In singleplayer, adaptive throttling eases detailed generation for two seconds after three consecutive server ticks of at least 35 ms. The normal budget returns gradually as the server recovers. Repeated reads of the same loaded chunk on a DH generation worker can reuse a read-only wrapper. The request rotation, render distance, underwater detail and saved settings carry over from 4.1.10.

## Distant terrain in 4.1.10

The singleplayer scheduler returns to the 4.1.7 rotation once the camera settles and initial coverage reaches halfway. Two turns favor nearby gaps, one favors expansion and one follows DH’s usual order. A failed or refused request leaves its slot available.

The scheduler now ranks each candidate once for the first eight choices. Redraws fully inside the Minecraft view and its two-chunk margin skip the coverage scan. The 250 ms retry applies only during startup with idle queues. Spare previews during a nearby update backlog use the 500 ms cooldown.

The rendering improvements from 4.1.8 remain active. Diving still restores full underwater detail. Your DH distance, scan limits, existing terrain and caches carry over.

## Distant terrain recovery in 4.1.9

When Distant Horizons reports that its queues have room again, it can use all available slots immediately. Terra Profunda keeps the cooldown between spare previews during a backlog. DH still decides how many requests it can accept, and movement and server load still restrict new work.

The middle distance keeps its own turn while it fills. Once all positions in that band have coverage, the turn helps close nearby gaps. At 95% nearby coverage it helps extend the horizon. Camera targets outside the tracked chunk use the original ordering.

The 4.1.8 rendering optimizations, full detail when diving, scan limits and distance settings are unchanged. Existing worlds and DH caches carry over.

## Distant terrain in 4.1.8

When you stand still in singleplayer, Distant Horizons gives the middle distance its own turn alongside nearby gaps, outward expansion and ordinary requests. Once the initial preview has spread, a spare slot can cover a surface tile up to 64 chunks wide. With the worker queues clear, the idle preview can retry after 250 ms. Rejected requests leave the slot available.

After a slowdown, the first three batches can admit up to 8, 16 and 32 requests before normal scheduling resumes. Travelling or a one-second quiet interval ends this gradual recovery. DH keeps its own limits throughout.

During mesh construction, repeated blocks can reuse three filter lookups within that mesh. The renderer still evaluates depth, lighting and visibility for each segment. Diving retains full underwater detail. Existing 4.1.7 worlds, DH caches, scan limits and distance settings carry over.

## Rendering and performance in 4.1.7

DH 3.5.0 render workers now calculate each vertical segment's height once per size sort. They preserve DH's sort order, including ties. In deep oceans and caves, a worker can reuse the result for a repeated column only when the packed render data, target size and model decisions still match. Diving still restores the full underwater view. No scan limit, distance or terrain setting changes.

In singleplayer with a managed generation budget, the queue gives nearby gaps and wider surface tiles separate turns after the first burst. At the old coverage threshold, the preview pass can continue until the near band reaches 95%, eight seconds pass without progress, or 30 extra seconds elapse. Travel and server pressure still limit work. Deep section tick reads use the current palette after block edits and palette changes.

Existing 4.1.6 worlds and DH caches can be used directly. Create: Abandoned Mines and Create: Bellwake stay separate.

## Terrain and performance in 4.1.6

Use **Create New World** with Hadal Depths or Large Oceans to try the new terrain. Re-Create may carry forward old generator settings. Saved worlds without `blended_terrain` keep their earlier island limits, shelf profile, cave material transitions and bank rules. The support checks only run during generation. They do not repair existing chunks.

- The ocean survey follows diagonal land connections and checks the entire rim. It can now flood isolated caps up to 2,048 columns in ocean biomes with at least 48 blocks of planned water depth. It still protects tall land and mainland connections.
- Wider shelf samples reduce abrupt steps and broad underwater peaks. The shallow shore, flat deep floor and trench depths stay fixed at their sample points.
- Mixed cave edges use more neutral rock at junctions. A wider, irregular belt of volcanic rock leads into the integrated Nether. Rivers need thicker banks and new lava pools check surrounding rock.
- Larger detached formations across chunk edges and broken hanging water or lava flows receive additional support checks. The search stays inside the generated neighbor ring and preserves uncertain connections.
- In singleplayer, adaptive DH generation limits new requests while flying quickly and responds to integrated server ticks of 100 ms or more. After a large jump the detail ramp can finish sooner once the player settles and pressure clears. A stalled preview can retry after 250 ms when stationary and the monitored queues are empty. The mod keeps DH's scan limits and configured distance.
- Reusable work buffers reduce allocation during cave support checks and detailed DH generation. Island surveys share a native interpolation cell across neighboring columns. Recent generators reuse exact height results without mixing worlds.

## Ocean slopes and travel in 4.1.5

On fresh Hadal Depths and Large Oceans worlds, the generator samples the slope up to eight blocks in each direction. It softens abrupt steps and limits isolated peaks while keeping shallow shoreline samples, flat deep floors and trenches intact. Structures and detailed DH previews use the same floor calculation. Existing worlds without `smooth_shelves` keep their previous slope calculation. Use **Create New World** to try the new profile.

- The support check follows solid connections across chunk edges. A detached wall can no longer count its own mass through a neighboring spur. A loose fluid column must have a supported base or a valid hanging flow. Cleanup applies during generation to blocks tracked by Terra Profunda.
- Island surveys reuse sea-level heights across generation workers. Deep cave generation reuses its biome palette buffer. Ocean generation reuses the 16 sea-level biome samples within a chunk.
- With adaptive generation enabled in singleplayer, a horizontal jump at least as far as the vanilla view distance gives nearby chunks priority. For the first 40 active ticks Terra Profunda requests a 20% DH worker duty cycle and limits new admissions when work is pending. The detailed pass ramps back up over the next 120 ticks. Pausing freezes recovery. The render distance, scan limits and saved DH settings stay unchanged.

## Frozen ocean islands in 4.1.4

Small patches of grass and trees could survive between icebergs on deep shelves. The generator now checks the whole island and its surrounding water across chunk boundaries. It preserves ice, larger islands and land connected to the coast, including diagonal connections. Distant Horizons uses the same island check.

This change applies when chunks generate. Existing chunks and cached previews stay in place. To compare a previously visited site, create a fresh world with the same seed and preset.

## Performance and stability in 4.1.3

You can keep playing a 4.1.2 world. This update preserves the saved terrain settings, DH distance and native scan range.

- When local throttling is on, six ticks of fast travel reduce DH worker time. A jump of at least 16 blocks gives nearby chunks six seconds to catch up at 20 ticks per second. Pausing freezes recovery. DH still controls its worker queue.
- Missing tiles just beyond normal view get priority in the direction you face. Alternating slots still serve nearby gaps. Repeated uploads skip areas already counted toward startup coverage.
- DH checks uniform water and air sections once when rebuilding temporary heightmaps. It keeps the seabed, ice, submerged structures and mixed sections. The lighting pass skips paths that cannot light the retained chunk.
- Rock that connects straight across a neighboring chunk can pass the support test early. Uncertain cases still use the normal search.
- Deep chunk saves reuse Minecraft's encoding of repeated block states for one write. Each section gets its own data. Wide palettes, disk writes, unloading and shutdown keep their existing handling.

## Performance and stability in 4.1.2

This update uses the same world settings as 4.1.1. Continue an existing world to use the performance changes. Newly generated waterfalls and lava falls check that their landing pool still has a solid bed after carving. The mod leaves saved chunks alone.

- Distant Horizons 3.5.0 uses a smaller scratch list for underwater height smoothing in Terra Profunda worlds. The scan range, distance, water depth and the choice of height stay with DH.
- Cave generation skips unnecessary temperature checks and reuses neighboring temperature samples. Structure and island checks can share the exact same native waterline measurement.
- The support check avoids queuing large rock faces when it already knows the result. It keeps the same limits on neighbor searches and never writes into a neighboring chunk.
- The chunk serializer compacts unused entries in small block palettes. It copies the section data while locked and leaves wide palettes to the installed serializer. Minecraft still controls saving and shutdown.

## Terrain refinements in 4.1.1

Use **Create New World** with Hadal Depths or Large Oceans and either Nether option. The new presets save `terrain_polish` alongside `refined_terrain`. Older saves and worlds recreated from older settings keep their original generation rules, including in newly explored chunks.

- Village checks distinguish a gradual hillside from a cliff. The ground samples can span up to twelve blocks, with at most six blocks between adjacent samples and eight from the center. An unsafe end house can be skipped along with small attached markers inside its footprint. The generator rejects the start when it cannot safely separate a building from the road network.
- Building checks reuse measured heights within each start. Other surface structures retain the eight-block limit. Underwater structures keep their existing checks.
- Natural stone blends across cave biome boundaries. The transition into the integrated Nether follows patches of rock at varying heights.
- After carving and checking for detached terrain, the generator checks its waterfall and lava shafts again. It clears broken streams if their roof, flow or landing pool has been interrupted.
- Terrain interpolation reuses adjacent samples. Ocean surveys and Distant Horizons previews reuse ocean biome lookups. The mod keeps DH's scan limits and configured render distance.

## Terrain refinements in 4.1.0

Use Create New World and select Hadal Depths or Large Oceans. Both Nether options support the new layout. Existing saves and worlds recreated with their older settings keep the previous generator. The saved biome source uses `refined_terrain` to keep generation consistent across chunk boundaries.

- Vaults vary in orientation and height. Tunnel widths change along their length, and some vaults have curved stone ribs or pillars.
- Plain rock softens the edges of the nine cave biomes. Near the integrated Nether, basalt and blackstone give way to the local Nether rock.
- Rivers widen at junctions and cut into supported clay, tuff and gravel beds. Underground lakes have uneven shorelines. Waterfalls need both an anchored roof and a supported pool.
- Deep water can cover slightly larger isolated islets. Deep ocean plains and the deeper trench bottoms remain level.
- Surface buildings check ground height across their footprint and one block beyond it. A sampled difference greater than eight blocks rejects the site. A village can omit an unsafe end building while keeping its center, roads and other buildings. Terrain-following roads and small decorations are exempt. Underwater structures keep their own foundation checks.

In dry enclosed caves, fog gradually changes over the last 64 blocks above the integrated Nether. The client applies this visual change to existing Hadal worlds too. At a 12-chunk view distance with the default vertical range, the fade moves from 114–176 blocks to 32–128 blocks. The separate Nether dimension keeps its usual fog.

## Features

- **Deep underground worlds:** expansive caverns, distinct cave biomes, faults, underground water and optional surface cracks and sinkholes.
- **Hadal oceans:** configurable ocean sizes, continental shelves and deep trenches.
- **Integrated Nether:** choose a Nether beneath the caves or keep the separate vanilla Nether dimension.
- **Ore generation:** vanilla minerals throughout the deep cave region, with optional compatible ores from other mods.
- **Rendering:** optional Distant Horizons and Sodium support for exploring unusually tall worlds.

## Upgrading to 4.1.12

Formerly **The Long Descent**. Older releases, filenames and in-game labels may still use that name. Version 4.0.0 keeps the `descent` mod ID, world presets, biome IDs, commands and configuration files from 3.9.5. Existing 3.9 worlds can continue without regenerating terrain. Replace the old terrain JAR on both the server and the client. Keep only one copy.

**If you use Create: Abandoned Mines**, keep it as a separate JAR on both the server and every client. Create: Abandoned Mines 1.4.0-beta.10 accepts Terra Profunda 4.1.12. Terra Profunda also works on its own.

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
