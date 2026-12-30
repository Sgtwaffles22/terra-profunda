# Terra Profunda · 4.0.1

*From the highest peaks to the darkest depths.*

Terra Profunda is the new name for The Long Descent. Version 4.0.0 keeps the `descent` mod ID, world presets, biome IDs, commands and configuration files from 3.9.5. Existing 3.9 worlds can continue without regenerating terrain. Replace the old terrain JAR on both the server and the client. Keep only one copy.

**If you use Create: Abandoned Mines**, install [1.4.0-beta.3 (prerelease)](https://github.com/Sgtwaffles22/create-abandoned-mines/releases/tag/v1.4.0-beta.3) alongside Terra Profunda 4.0.1 on the server and every client. Beta.2.1 only supports terrain through 4.0.0. Terra Profunda also works on its own.

Terrain release for Minecraft Java 1.21.1, NeoForge 21.1.269 and Java 21.

## Separate mine generation · 3.9.5

[Abandoned Mines](https://github.com/Sgtwaffles22/create-abandoned-mines) owns Pine Hollow, Copper Crown, The Drowned Works, their lifts and railways, and the `/descent locate mine` command. The terrain core no longer runs the legacy rail clearance check or exposes the old `Links.Transport` API. Add-ons that used that API need an update.

Vanilla mineshafts, ore distribution and natural cave shafts are unchanged. Keep Abandoned Mines installed on the server and clients for worlds that use its blocks or entities.

## Underground visibility with Distant Horizons · 3.9.4

Looking up in a dark cavern could reveal blue patches from the last surface view. The client now keeps the black distance fade in enclosed, dry caves and the integrated Nether. It skips Distant Horizons 3.5.0 terrain, fog and surface blending there. Surface rendering returns automatically when you leave the cave.

This change works in existing chunks. It leaves render distances, DH settings, cached terrain, local lighting and world generation unchanged.

## Sandy foundations · 3.9.3

Version 3.9.3 was originally published as The Long Descent. Its JAR filenames and in-game menu labels retain that name.

New shipwrecks and ocean monuments in Hadal Depths now sit on three layers of sand over solid rock. The sand continues across the border around each monument. Underwater ruins and ocean ruined portals use the same foundation, with their own structure blocks placed afterward.

Placement heights, ocean depths, beached wrecks and trial chambers are unchanged. Previously generated chunks keep their original blocks. To compare a particular site, create a fresh world with the same seed and ocean settings.

## Frozen ocean visibility · 3.9.2

In 3.9.1, looking down from a boat or flying over a frozen ocean could reveal bright streaks in the water. The renderer skipped the entire column beneath each iceberg. It now draws the deep ocean backdrop and tint wherever open water resumes below the ice. Actual openings, solid floors and the ice itself stay visible.

This applies to existing chunks without changing terrain or requiring a cache reset. To test, look down at an angle beside an iceberg in a deep ocean. Move past it in a boat, then dive to check that the underwater view returns.

## Integrated Nether lighting · 3.9.1

The integrated Nether keeps the Overworld’s light response when you cross its upper boundary. Dark corners stay dark, local lights still illuminate blocks and the Nether fog still appears. The separate Nether dimension keeps its own lighting. This client fix applies in existing chunks without regenerating terrain or clearing caches.

## Deep ocean dives

**Start a fresh world or use a backup copy.** The 3.9 series removes the custom ores, equipment and caches from 3.8.2. Saving an older world can permanently remove those blocks and items.

Open **Mods → Terra Profunda → Config**. Both new controls start on. Select **Done** to save them independently.

* **Dive fade** leaves the top 24 blocks of ocean unchanged. As you descend, the water darkens in two stages. At 224 blocks below the surface, unlit water is almost black and distant terrain fades out by 18 blocks. Nearby light sources still illuminate their surroundings. Night Vision and Conduit Power reduce the added darkness by 75%.
* **Deep calls** adds a distant, low groan after you spend 12–30 seconds at least 160 blocks below sea level. Later calls start 110–230 seconds apart. Pitch varies slightly and the call grows louder in deeper water. The sound uses **Ambient/Environment** volume and supports Minecraft subtitles. It signals no actual mob or attack.

To try both, dive in an open stretch of a Hadal Depths ocean. With sea level at Y 63, the fade starts at Y 39, calls become possible at Y −97, and darkness reaches its maximum at Y −161. Swim back up to reverse the fade. You can test in existing chunks.

The client checks the ocean biome near sea level and a path of water up from the camera. Kelp and a surface ice cap are fine. A solid roof, ship deck or air gap above the camera can interrupt the effect. Rivers and ordinary flooded caves stay quiet. The overhead ocean backdrop still uses the existing visibility and tint sliders. The update leaves terrain, mine placement, DH scan limits and view distance alone.

## Alpha.11 previews first

In a local Terra Profunda world, the managed CPU profiles let Distant Horizons 3.5.0 start with **Surface Only** when your saved plan is **Surface Then Chunks**. Wide previews get three priority turns for each ordinary turn. Minecraft continues to load the playable area normally. You may see fewer trees and buildings on the horizon until the detailed pass catches up.

At a Minecraft distance of 12 chunks and a DH distance of 256, the detailed pass waits for at least 85% coverage across rings 15–64 and 70% across rings 15–32. The near check helps prevent a strip of missing terrain next to the player. Cached and freshly generated terrain both count. A long move during startup recenters the check without restarting the timer. After eight minutes of unpaused client ticks, detail can resume even if holes remain.

With 25% detail, DH’s regeneration radius then grows from 16 to 64 chunks over 30 seconds of active ticks. The full DH render distance stays at 256 throughout. The mod leaves smaller caps, externally owned settings, explicit surface-only mode and DH’s native scan limits in place. Select **DH default** under CPU to opt out. There is no need to change settings or clear a cache.

Use **Mods → Terra Profunda → Config → Distant Horizons → Statistics** to follow near and wider coverage. The radius and percentages above are startup targets. DH continues filling more distant terrain in the background. See the [test notes](PERFORMANCE.md) for details.

## Alpha.10 island detection

Use **Create New World → Hadal Depths** with the same seed, **Large Oceans** and the same depth and Nether settings to compare the reported sites. Only newly generated terrain gets the fix. Existing chunks and cached previews can still show the earlier terrain.

* The generator checks an entire low island, including diagonal connections across chunk boundaries. An isolated patch can be flooded if it covers at most 160 columns, its top stays at or below Y 69 and the projected floor under the patch and surrounding ocean is at least 254 blocks below the waterline. Alpha.9 missed long, narrow patches because of a separate 16-block width limit. That limit is gone.
* The regular and detailed DH previews use the same island decision as playable chunks. The cleared area follows the planned seabed, including sloping trench walls. Shallow coasts, taller islands, icebergs and larger land masses retain their protections.
* Alpha.10 restored alpha.8’s queue order. Alpha.11 supersedes that startup behaviour. It keeps the configured radius, native scan limits and the above-water ocean optimization. See [performance checks](PERFORMANCE.md) for the test scope.
* Alpha.9’s underwater checks still apply to warm and cold ruins, submerged shipwrecks, monuments and ocean ruined portals. The floor under each site and its buffer must support the building. A detached ruin on a ledge can be skipped independently of the main building. Wrecks on beaches and land buildings keep their existing placement.
* The shelf water fix, chunk section packing and ore count optimizations from alpha.9 remain active.

## Terrain-only alpha.8

**Start a fresh world.** Keep older worlds on their previous version or test with a separate copy. In a disposable world saved by alpha.7, a Verdite ore block, Opal Prism and loot cache became air on loading in alpha.8. A stored Verdite sword disappeared. The same chest retained its gold ingot and the vanilla diamond ore remained. There is no automatic item conversion. Saving the world can make these losses permanent.

This build registers no custom blocks, items or creative tabs. The seven shard ores, shards, equipment, tools, weapons, special caches, recipes and related visuals have been removed. Newly generated crystal tips use vanilla pearlescent froglights. All nine cave biomes, terrain presets, underground structures, integrated Nether option and rendering controls remain. Vanilla ores and optional imports from other mods such as Create zinc continue to generate. Removing the old vein attempts can change the locations of deposits and outposts in new chunks.

## Black fade in caves

Enclosed, dry caves in Terra Profunda worlds fade to black before the edge of the loaded view. At 12 chunks with default vertical settings the fade starts about 114 blocks away and reaches black at 176. In the integrated Nether the fade starts at 32 blocks and reaches black at 128 under those settings. At shorter view limits it starts one quarter of the way to the capped fog distance. Lava, water, blindness, darkness and the standalone Nether keep their own visibility rules. The background turns black too, so distant sky and surface previews stay hidden when a cave ceiling falls outside the view. This works with or without DH and leaves the normal distance controls alone.

The check uses the loaded camera column and skylight. Above Y −64 it also checks for at least eight blocks of cover and four consecutive rock layers to avoid darkening the view under trees and ordinary buildings. Direct skylight, open shafts, submersion and powder snow bypass this effect. Looking down with the optional full-depth shaft mode still extends visibility.

## Repeating ore distribution

At 100% ore abundance, the generator repeats Minecraft's Y −64 through 63 underground ore distribution every 128 blocks below Y −64. The first repeat spans Y −192 through −65. Each band gets its own rolls, with the normal vein shapes, rock requirements and air exposure rules. There is no extra fault bonus. Partial bands end at the lower boundary of the cave region. The number of visible veins depends on how much suitable rock the caves leave behind.

All nine cave biomes can contain coal, iron, copper, gold, redstone, lapis, diamonds and emeralds. The repeated distribution includes emerald attempts throughout the caves and omits special surface bonuses such as extra gold in badlands. The integrated Nether uses its own gold, quartz and ancient debris placements with the basalt delta variants. A separate Nether keeps its native generator.

With modded ores enabled, supported imports such as Create zinc use their registered counts, height distributions and vein rules. Automatic imports require ore tags and compatible placement rules. Unknown position filters are skipped. The settings in `config/long-descent-ores.json` still control exclusions and manual entries. Tag-only imports share a fallback attempt budget per 128 blocks. Explicit entries keep their configured attempt counts and bounds.

## Flat ocean floors

In 3.9.0 a supported Hadal seabed has sand at floor level and the next two blocks below it. The fourth block remains rock. The generator leaves vent blocks and flooded openings intact. Both real terrain and Distant Horizons scratch chunks use this rule. The vanilla seabed setting keeps Minecraft’s terrain. Only newly generated chunks change. Cached distant views can take time to refresh.

Use **Create New World → Hadal Depths** to get the new ocean profile. It works with either Nether option and each ocean size. The regular shoreline and shallow shelf lead to a smooth drop. The deep basin and the deeper trench have level beds. These are default heights with 256 integrated Nether layers.

| Depth option | Basin | Trench |
|---|---:|---:|
| Vanilla seabed | Minecraft terrain | Minecraft terrain |
| Deep | Y −343 | Y −576 |
| Hadal | Y −1028 | Y −1728 |

Raising the integrated Nether raises the Hadal floors as well. The **Trenches** setting changes the width of trench belts. Zero disables them. The shelf setting still controls the distance to the deep drop. Saved worlds without the new ocean flag keep their original height profile, including when Re-Create carries over the generator.

Ocean ridges, raised volcanoes and isolated underwater arches are gone from the new profile. Hot spots sit flush with the seabed. Chambers and passages stay beneath a rock roof. The generator checks for small islands near the coast and fills the sea below iceberg caps. Natural land, icebergs, ocean monuments, ruins, shipwrecks and vegetation can still break the surface of the floor. DH uses the same height function for detailed ocean previews.

## Earlier distant terrain in alpha.8 (historical)

In a local Terra Profunda world with Distant Horizons 3.5.0, small surface previews get an early turn alongside nearby requests. The queue gives a modest preference to terrain ahead of the camera and along your travel direction. Incomplete tiles can redraw sooner, while repeated updates to a covered tile are grouped together.

At a 256-chunk view distance and 25% detail, the second pass starts at 16 chunks and grows to 64 as the initial horizon fills. The surface pass keeps the full 256-chunk target throughout. A smaller cap or **Surface only** still takes precedence. With Adaptive work enabled, Balanced can use up to 90% worker time while stationary and eases back after a slowdown. Your saved DH settings stay intact.

For live feedback, open **Mods → Terra Profunda → Config → Distant Horizons → Statistics** and press **Done** on both screens. The overlay shows recent completed DH jobs per second, estimated coverage around your starting position and a recent queue status. Jobs can cover different areas. Cached terrain counts toward coverage only. See [test results and measurement limits](PERFORMANCE.md).

The above-water ocean optimization and native DH scan limits are unchanged. DH can reuse its existing cache.

## Distant terrain in alpha.7

This build gives Distant Horizons 3.5.0 more chances to fill missing terrain while nearby sections are being redrawn. In a local deep Overworld, if waiting sections are holding up the queue and generation is idle, DH can try up to two eligible requests every half second. Its normal scheduling resumes as soon as the backlog clears. DH still decides which terrain it can generate, and its server health protection still applies.

Repeated changes to the same tile share one redraw request. A busy tile can take up to half a second plus the next tree tick to reach DH’s renderer. Nearby lighting skips work that cannot reach the chunk DH saves. When vertical spans already arrive in order, the renderer can avoid a full sort.

There are no new settings to apply. Your configured render distance, DH’s full height scans and the ocean checkbox carry over. See [performance checks and limits](PERFORMANCE.md) for the measured differences.

## Distant oceans since alpha.6

**Mods → Terra Profunda → Config → Distant Horizons → Hide distant ocean detail below Y 0** is on by default. The checkbox works independently of View overrides and the CPU setting. Turn it off for the original view. Press Done on both screens to save.

When the camera is above the sea in a Hadal world, DH can replace the bottom of a deep ocean preview with a dark, opaque floor at Y 0. The water surface stays at its original height. The view only changes where continuous ocean water reaches below zero and a solid backing material is available. Land, rivers, lakes, shallow banks, exposed structures and ambiguous columns keep their original detail.

Diving or moving below sea level requests full detail for affected tiles. Their previous buffers remain visible until DH rebuilds them, so the transition can take a moment. After surfacing, the limit waits 40 dry client ticks to avoid repeated updates while swimming. The older Ocean culling setting can still skip the entire distant view in some situations if you explicitly enable it along with View overrides.

The limit is applied when DH 3.5.0 builds render geometry. It does not change playable blocks, underwater features, scan bounds, world generation, saved data or other renderers. You can use an existing world and DH cache. See [ocean checks](PERFORMANCE.md).

## Keeping the horizon filled in alpha.5

On Distant Horizons 3.5.0, the worker that checks nearby chunk changes can sleep during DH’s existing 250 ms wait. It wakes when new work arrives. For tall columns, DH skips repeat checks of vertical segments it already rejected. It keeps its own rules for merging blocks and its full vertical scan.

In a local Terra Profunda Overworld, repeated notices for the same render tile and its neighbours are combined for 125 ms. Under load, redraws can wait up to half a second for handoff on the next tree tick. Every changed tile can be queued again after handoff. Missing tiles near the camera are ranked by their closest edge, including diagonal gaps. DH still chooses which tiles need generation and controls how many tasks it accepts.

Detailed Hadal ocean previews now account for vanilla caves and canyons opening into the sea. The fast preview checks the terrain density near sea level and can adjust an estimated height by up to two blocks. Some distant water edges can still move as more detail arrives.

Those changes required no cache reset. Existing previews may take time to refresh. Your render distance, vertical quality, CPU profile and world settings stay as configured. Alpha.5 added no depth cutoff. For test results and limits see [Performance](PERFORMANCE.md).

## Detailed terrain and ocean passages in alpha.4

Distant Horizons can reuse an exact climate sample during one temporary chunk’s surface pass. Minecraft still chooses the biome for every lookup. The surface rules skip the empty sections below the lowest occupied section of that temporary chunk. DH still scans its native height range, including terrain below Y 0. Its render distance and worker settings stay as configured.

Legacy worlds retain flooded passages and chambers, stone arches, basalt vents, magma and bubbles. New passages connect their walls to the seabed lining and can bridge up to four air blocks under the floor. Existing blocks, ores and fluids stop the downward extension. The regular support checks still run. Coastlines and the depth settings remain unchanged.

Only newly generated playable chunks receive the supports. Existing chunks keep their old terrain. You may see an older preview until DH updates that area. The rough, distant view still estimates the surface. See [the test results](PERFORMANCE.md) for measured speed and limitations.

## Distant Horizons and oceans in alpha.3

Large Oceans supplies the same coastline settings to DH’s fast surface estimator that Minecraft uses for the world. DH still tests the estimate and can fall back to its full calculation. Its rough previews can differ by a few blocks along shorelines. Detailed previews use Minecraft terrain.

DH can reuse a water block for a temporary 16 × 16 × 16 section after verifying every block is still source water. Any gap, feature, flowing water or other block keeps the section on the ordinary path. DH still processes heights, lighting and biome changes throughout the water. Overlapping generation requests can also reuse cave biome samples. The mod leaves the real seabed, world generation options and DH radius unchanged.

The automated checks cover underwater features, dry gaps, solid floors and the transition between distant water and nearby blocks. These run on disposable test worlds. There is no background survey of your saves.

## Distant Horizons scan range since alpha.2

Distant Horizons now chooses its own vertical scan range. An empty, unfinished chunk can return to DH for generation. The previous Y 0 cutoff could make that chunk look finished and leave a rectangular gap. Heightmaps, block and biome scans, lighting, rough height searches and storage all use the native range. Temporary terrain previews also allow water, density and biome samples below zero.

Your render distance, CPU profile, detail radius and playable world stay as configured. Deeper scans can take more time and memory. This build preserves the DH cache. Tiles previously saved as air may remain blank until DH replaces their data. To check a particular gap, fly close enough for Minecraft to load the terrain, let the chunks finish loading, then return to the same viewpoint.

## Performance preview

This alpha targets the cost of exploring new chunks. It reuses cave noise along a column, reduces temporary memory for terrain support checks and avoids duplicate Distant Horizons height and ocean samples. It also groups lookups when drawing deep shafts.

Read the [benchmark and compatibility notes](PERFORMANCE.md) for the measurements and known limits.

## Creating a world

Select **World Type → Hadal Depths** for deep oceans and underground terrain. Leave **Large Oceans** off for Minecraft's normal continent layout. The Large and Massive options intentionally alter coastlines. Choose **Advanced → Depth** to use the vanilla seabed, deep oceans or full Hadal trenches. Choose **Integrated Nether** independently. Minecraft's **Default** preset keeps the standard world height.

## Surface openings in 3.7.9

In a fresh **Hadal Depths** world, choose **Advanced → Openings**. The **Occasional** default gives some underground faults a narrow surface crack or, less often, a wider sinkhole. Use **Rare** or **Frequent** to change how many sites the generator considers. **Off** keeps the deep faults below the surface. Setting **Faults** to zero on the Geology page disables both the faults and the openings. The general terrain presets replace the entire draft, so choose a preset before adjusting Openings.

The setting is saved with the world. Existing worlds without it load with openings off, including in new chunks. Re-Create can copy the old setting. Use **Create New World** to start with the new defaults. This feature leaves Minecraft's Default world type and the classic presets alone. Both Nether modes and the larger ocean layouts are supported.

**Watch the edge.** A visible crack can drop more than 1,800 blocks. Scout from the side or use Spectator mode. With seed `42`, normal continents, Integrated Nether and the default Hadal settings, look for a crack around X −420, Z −492 and a sinkhole around X −420, Z −148. The extra surface pass runs on actual chunks. Temporary Distant Horizons previews can show continuous ground until you approach.

### Where a fault can open

* A seeded selection chooses at most one site per eight-by-eight chunk region. Raising the frequency adds candidates while preserving the lower setting's candidates. The actual number depends on terrain, water, nearby features and structure clearance.
* The opening follows the existing fault. It crosses the upper cap only as far as Y −76. The generator requires a two-by-two air path another twelve blocks into the existing cave. It skips blocked sites. A safe landing is never assumed.
* Candidate centres must be at least 192 horizontal blocks from both the world origin and the current world spawn. The preflight checks the complete excavation and a two-block surface margin. It rejects low or wet ground, rivers, oceans, beaches, swamps, steep rims and nearby structure pieces. Underground fluids and other obstructions can limit individual columns. The bank can shorten around a tree that has already grown. A detached tip is discarded.
* The cut uses protochunks in the normal feature area. It never loads a remote chunk or edits a completed chunk. Vanilla geode placement keeps the two-by-two passage clear. Third-party features, later fluid motion, vegetation, falling blocks or player edits may still alter a finished site.
* The 3.7.9 changes included the earlier performance and support checks.

## Changes in 3.7.8

This build includes the server changes from 3.7.7. It also checks support in newly generated chunks before ordinary biome decoration. No existing chunks are scanned or repaired. Use one version at a time.

The terrain generator records its own solid blocks, fluids and decorations in a temporary mask. It follows face connections through vertical runs and across section boundaries. Grounded arches and formations attached to a roof can stay. Loose plants and fluid columns need a base. Falling streams can also hang from an anchored ceiling. Removed submerged fragments are replaced with water where they rise above the planned seabed.

At a chunk edge the check reads only the surrounding generation area. It leaves uncertain connections alone if a neighbor is missing, a formation extends beyond that area or a search exceeds 8,192 visited positions. It never edits neighboring chunks. Work done later by vanilla and third-party features is outside this check. Normal protochunk writes release ownership. Mods that bypass the normal write path and replace the same block directly in section storage may be indistinguishable.

The temporary masks are discarded before normal decoration and are never written to saves. Partly generated chunks reloaded from disk may therefore skip the check. Distant Horizons preview chunks skip this work. Terrain generation can take longer than 3.7.7 while checking new areas. Run the perf probe to test detached groups, a cross-border connection, overhangs, waterfalls, decorations, foreign block edits and isolated blocks in generated terrain.

## Changes in 3.7.7

The server can save up to four visible dirty chunks per regular maintenance pass, down from twenty. During sustained heavy editing the queue can take longer to drain. Unload, explicit save and shutdown paths retain their normal behavior.

A compact block palette with every entry in use can be copied directly into a save snapshot. Other sections use the installed encoder. Random ticks read the current block palette. Spawning skips the fuzzy biome calculation only when all eight possible cells agree. Tick selection, spawn rules, distance settings, terrain presets and stored world formats stay unchanged.

Cave generation shares up to 512 border columns per biome source, reuses temporary noise samplers and skips tunnel samples that cannot change a density. The active light writer remembers up to 32 recent layer lookups between invalidations. Read-only light snapshots remain separate.

For troubleshooting, the JVM option `-Ddescent.serverFastPaths=false` disables the new save, tick, spawn, light, density cache and noise shortcut paths. The `perf` GameTest records a terrain checksum, verifies palette snapshots and tick and biome lookups, round-trips two chunks and times serialization. Use identical BIOME_SEED and mod lists for comparisons. Run only in a disposable test server.

## Changes in 3.7.6

**New worlds** use Minecraft's seeded cavern and winding tunnel noise below the surface, blended with the existing cave generator. Deep cracks, fault zones and connecting shafts remain. Patches of deepslate break up the old bands of biome material, with exposed rock between decorated floors. The world stores this layout as `natural_caves`. Existing saves retain their cave shapes and wall palette.

**New chunks**, including unexplored areas of existing descent worlds, gain a shared Overworld ore pool and underground water checks. Traveling back to a previously generated crossing will still show the old channel.

Underground rivers, lakes and aquifers need a continuous foundation from the waterline through seven blocks under the bed. The generator checks each bank against the original rock, including across chunk edges. A river ends at an unsupported section and can resume beyond it. Both branches share a bed where they meet. The suspended spillway has been removed. Waterfalls need a solid ceiling.

### Earlier cave ore guide

All nine cave biomes can generate coal, copper, iron, lapis lazuli, redstone, gold, emeralds and diamonds. Veins can cross biome borders. Common minerals have larger deposits. Emeralds and diamonds stay rare. A small area may contain only a few of these minerals.

Nether quartz, Nether gold and ancient debris stay in the Nether. The cave pass uses a separate seed stream.

See [Repeating ore distribution](#repeating-ore-distribution) for the current rates and mod support.

## Changes in 3.7.5

Custom blaze outposts now search for a natural shelf within their chunk. All 196 floor columns need three layers of stable solid ground. Short nether brick footings can fill up to three blocks of uneven ground. The generator checks the roof, a two-block-wide doorway and nearby structures before writing anything. It skips unsuitable sites, including open caverns and lava, so outposts are rarer. Turning off Generate Structures also disables these outposts.

The fix applies to new chunks in integrated Nether worlds, including existing saves. It does not remove buildings from saved chunks. Vanilla fortresses and bastions still generate independently.

## Changes in 3.7.4

Create a **new Hadal Depths world** to use these changes. Keep **Large Oceans** off to compare land and coastline biomes with Minecraft's Default world on the same seed. The surface still uses the Overworld climate sampler. Exact ties can resolve to either of Minecraft's equally suitable biomes. The deep ocean option still changes the seafloor.

* All nine built-in Overworld cave biomes can appear throughout the cave region. A smooth temperature field reserves temperate transitions between hot and freezing biomes. Floors use Minecraft's block-level biome blending. Ore tiers and geological features keep their own depth rules.
* New worlds still read cave weights, exclusions, floors and the region percentage. They ignore the old cave minimum and maximum biome heights. The **Modded caves** control governs imported cave biomes. Older worlds retain the depth ranges and Nether imports they used previously.
* **Integrated Nether** uses Minecraft's seeded Nether density and climate at the same horizontal coordinates. The terrain fits the selected layer with a transition into the caves, a lava sea at Y −1952 and the existing bottom reef. The five Nether biomes are Nether Wastes, Soul Sand Valley, Crimson Forest, Warped Forest and Basalt Deltas. The standalone dimension remains available by turning off **Integrated Nether**.
* The suspended channel at Y −1920 and the extra solid fill under fortress bridges are gone. Hot reservoirs need a rock foundation. A lavafall requires an anchored ceiling.
* Existing saves keep their original generator, including in unexplored chunks, to avoid layout seams. The update does not rewrite saved terrain or reset DH data.

## Changes in 3.7.3

Open **Mods → Terra Profunda → Config → Distant Horizons**. Apply changes with **Done** on both screens. The following generation controls are temporary in local Terra Profunda worlds running DH 3.5.0. They leave the distance in DH's own configuration unchanged.

* **CPU** selects 4 workers at 75%, 5 at 85% (default), 6 at 90% or 6 at 100%. On smaller systems the worker count is capped according to available processors. Choose **DH default** to release thread, detail and directional priority controls.
* **Adaptive work** lowers the duty cycle to 35% during low FPS, fast travel or slow server ticks. Recovery needs 80 unstressed client ticks. DH’s own server health and travel protections remain available.
* **Detail radius** starts at 25% of render distance for the second pass of DH’s two-pass plan. At 256 chunks, surface previews target 256 chunks and the detailed pass can reach 64 after startup. Drag fully left to select **Surface only**. Trees and structures in newly generated distant views can be missing until you travel there. A smaller existing DH cap takes precedence.
* **View overrides** controls graphics and culling separately. It starts off. Existing DH caches are reused.

Workers reuse exact terrain heights in a bounded, shared cache scoped to the level, generation state, sampling range and density mode. Temporary previews can skip features that only affect playable chunks. Playable chunks retain full geology, water, features and structures.

## Changes in 3.7.1

Version 3.7.1 removed the custom mountain, valley, fissure and land volcano generator. The optional openings in 3.7.9 follow existing underground faults. Distant Horizons keeps its original land estimates. Deep oceans still include sloping shelves, trenches, underwater vents and seabed structures. Open ocean water can now be detected above a shallow sand shelf at Y 56, which prevents it forming tall underwater pillars.

Underground biomes, caves, fault systems, resources and the optional integrated Nether remain. Existing worlds accept legacy surface settings and ignore them. Newly generated chunks use the new generator. Borders with previously generated terrain can have seams. A new world is best for comparing the changes.

## Installation

With Minecraft and any server closed, replace the previous mod file with **terra-profunda-1.21.1-4.0.1.jar**. Keep one copy on each side. The same mod ID, `descent`, is used. Remove the obsolete standalone `descent_horizons` companion if present. Keep Distant Horizons and Sodium installed separately for their features. Earlier 3.9 terrain and settings carry over to 4.0.1. For startup benchmarks, use a fresh world to avoid warm cache effects.

## In game

Open **Mods → Terra Profunda → Config**. The client settings live in `config/long-descent-unified-client.toml`. Older client configuration files remain untouched.

* **Vertical distance** starts at **Renderer default**. Minecraft, Sodium and DH keep control of distance. For a local view limit, select 1–32 sections of 16 blocks each, capped by horizontal distance.
* **Full depth** requires Sodium 0.8.15. Set the vertical range above zero, then move **Extra shaft depth** fully right. Keep **Adaptive** for simplified distant surfaces or choose **Full detail** for higher memory and rendering cost. Select **Done** on both screens. Return the first slider to zero to disable both controls.
* **Ocean visibility** controls the view from above the surface. **Dive fade** and **Deep calls** control the underwater effects separately.
* **Distant Horizons 3.5.0** controls its vertical scan bounds. Optional ocean culling starts off for new configurations. Existing preferences are preserved. Real chunks retain the floor, structures and caves. View overrides start off. Existing DH data can take time to refresh.

For a terrain comparison, use a fresh world with the same seed, preset and advanced settings. Allow terrain to finish loading, then compare nearby blocks with the distant view.

## Building from source

Use Python 3 and a JDK that supports `javac --release 21`. Set `LIBS` to the libraries directory of a NeoForge 21.1.269 server installation. Set `DESCENT_CLIENT` to the mapped Minecraft 1.21.1 client JAR, `NEOFORGE_CLIENT` to the matching NeoForge client patch JAR and `DESCENT_DH` to the Distant Horizons 3.5.0 NeoForge JAR. These local libraries supply the compile classpath and stay outside the mod.

From the project root, run

```bash
python3 build.py "$LIBS" --client "$DESCENT_CLIENT" --patched-client "$NEOFORGE_CLIENT" --dh "$DESCENT_DH"
```

The build writes `build/terra-profunda-1.21.1-4.0.1.jar`. You can also export the three JAR variables and run `python3 build.py "$LIBS"`. Distant Horizons remains optional for players.
