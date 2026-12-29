# The Long Descent 3.8.2

> **Version-specific guide:** This document describes the public 3.8.2 release. The 3.9.0 development series removes custom shard ores, armour, weapons, tools and equipment caches. See the [current project overview](README.md) before upgrading.

Local unified build for Minecraft Java 1.21.1, NeoForge 21.1.269 and Java 21.

## Weapons and tools in 3.8.2

The main JAR updates 19 existing items. Weapons and tools you already own pick up the new look when you start the game. You can keep your world, gear, enchantments and recipes.

| Set | What to look for |
|---|---|
| Verdite | Copper collars, green inlays and riveted steel heads |
| Rimeguard | Pale cutting edges, swept guards and blue crystal points |
| Abyssal | Dark plate, gold fittings and violet cores |

Each family has a sword, pickaxe, axe, shovel and hoe. Try digging with the shovel, then mining with the pickaxe to compare the lifting stroke with the shorter rebound. The first and third person poses follow your active hand. Swing timing varies visually across the three sets. Damage, reach, mining speed and durability are unchanged.

* **Rift Pike** extends at the collar during a thrust and slides back on recovery.
* **Seam Hammer** draws back before a heavy strike. The seams brighten as the head comes down, even on a swing that misses.
* **Belay Reel** turns a raised crank as the cord pays out. Sneaking slows the reel and pulls the rope taut.
* **Depth Gauge** raises a brass dial for inspection. The needle sweeps during the cooldown. Read the on-screen message for the actual distance.

Bind **Toggle equipment motion** under Controls → Key Binds to switch to still textures and standard hand movements. This also stops the moving parts. No separate animation library is needed.

Open **showroom.html** beside the **previews** folder. Select **Compare** or press C, then drag the divider to compare 3.8.1 and 3.8.2. The file **equipment.html** contains the rotatable models and material calculator.

## Armour and caches in 3.8.1

The new models apply to equipped gear, inventory items and caches already in your world. The four cache types have different silhouettes, animated fittings and the same interaction area as before. Right-click one in **Survival with an empty main hand** to collect the gear and its pattern. The cache breaks open immediately. Creative mode can destroy the cache without dropping the contents.

| Find | How to recognise the cache |
|---|---|
| Belay Reel | Copper winding drum, straps and a green latch |
| Rift Pike | Reinforced silver ends and a crystal spear along the lid |
| Ghostglass Visor | Stepped optical housing with a teal eye and four corner lights |
| Seam Hammer | Gold bands, furnace vents and a raised hammer |

Verdite has a lamp brim, copper harness, belt pouches and twin power cells. Rimeguard has swept crests, overlapping shoulder plates and a cooled spine. Abyssal has a forked crown, ribbed gold armour and a violet backplate. The Ghostglass Visor has a moving lens and a recessed shutter.

## Equipment introduced in 3.8.0

The main mod now includes **32 equipment pieces** in addition to terrain, rendering options and Distant Horizons support. The original seven shard ores supply all three equipment families. No extra equipment JAR, animation library or resource pack is required.

* **Verdite, Rimeguard and Abyssal** each have a helmet, chestplate, leggings, boots, sword, pickaxe, axe, shovel and hoe. Use Iron, Diamond and Netherite bases respectively.
* **Belay Reel, Rift Pike, Ghostglass Visor and Seam Hammer** come from caches with reusable designs. Copy a design before consuming it to restore an item. The **Depth Gauge** is craftable before your first descent.
* Press **G** with four matching armour pieces or the visor equipped. Lamplight is manual. Heat Shield and Echo Guard trigger automatically. Key Binds also offers **Toggle equipment motion**, initially unbound.
* All equipment has custom inventory artwork, animated highlights and three-dimensional held models. Wearable pieces add articulated fittings. You can turn off the extra gear motion without changing gameplay.
* The ten supporting items include Inlay and Echo Patterns, two plates, the Abyssal Core, a lens and four recovery patterns. There are 40 smithing paths, ten crafting recipes and four cache loot tables.

Read [Equipment guide](EQUIPMENT.md) for exact costs, controls, depths and limits. The local release includes **equipment.html**, an offline 3D preview and material calculator. See the build section to regenerate it from source.

**Existing worlds.** Make a backup before upgrading. Crafting works with existing materials. Cache blocks are only generated on suitable dry ledges in unexplored chunks of a supported deep Overworld with structures enabled. The mod leaves saved chunks alone. Echo Patterns need an Opal Prism at Y −2002 or lower in a deep Overworld. Mining rates, biome rules and view distance defaults have not been changed for this release. Keep both multiplayer sides on the same version, and avoid reopening a save containing new items or blocks with an older JAR.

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

**New chunks**, including unexplored areas of existing descent worlds, gain a shared Overworld ore pool and underground water checks. Existing chunks retain their blocks. Traveling back to a previously generated crossing will still show the old channel.

Underground rivers, lakes and aquifers need a continuous foundation from the waterline through seven blocks under the bed. The generator checks each bank against the original rock, including across chunk edges. A river ends at an unsupported section and can resume beyond it. Both branches share a bed where they meet. The suspended spillway has been removed. Waterfalls need a solid ceiling.

### Cave ore guide

All nine cave biomes can generate coal, copper, iron, lapis lazuli, redstone, gold, emeralds and diamonds. Veins can cross biome borders. Common minerals have larger deposits. Emeralds and diamonds stay rare. A small area may contain only a few of these minerals.

The original shard ores keep their depth tiers. Nether quartz, Nether gold and ancient debris stay in the Nether. The cave pass uses a separate seed stream so it does not reroll underground structures or existing deposits.

The ore abundance slider also scales these veins. The modded ores option controls compatible imports such as Create zinc. The existing `config/long-descent-ores.json` file governs automatic discovery, exclusions, attempts, vein sizes and explicit rules. With a separate Nether, automatic Overworld imports now reach the lower caves as well.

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

Open **Mods → The Long Descent → Config → Distant Horizons**. Apply changes with **Done** on both screens. The following generation controls are temporary in local Long Descent worlds running DH 3.5.0. They leave the distance in DH's own configuration unchanged.

* **CPU** selects 4 workers at 75%, 5 at 85% (default), 6 at 90% or 6 at 100%. On smaller systems the worker count is capped according to available processors. Choose **DH default** to release thread, detail and directional priority controls.
* **Adaptive work** lowers the duty cycle to 35% during low FPS, fast travel or slow server ticks. Recovery needs 80 unstressed client ticks. DH’s own server health and travel protections remain available.
* **Detail radius** starts at 25% of render distance for the second pass of DH’s two-pass plan. At 256 chunks, the initial surface covers 256 chunks and the detailed pass reaches 64. Drag fully left to select **Surface only**. Trees and structures in newly generated distant views can be missing until you travel there. A smaller existing DH cap takes precedence.
* **View overrides** controls graphics and culling separately. It starts off. Existing DH caches are reused.

While moving, the local queue favors terrain up to three chunks ahead without changing the request coordinates. Workers reuse exact terrain heights in a bounded, shared cache scoped to the level, generation state, sampling range and density mode. DH temporary terrain skips deep work. Playable chunks retain full geology, water, features and structures.

## Changes in 3.7.2

In The Long Descent Overworlds, Distant Horizons 3.5.0 scans down to and including Y 0. Its own rough water, ice and shoreline rules apply. The previous 16-block water shortcut and custom ocean height estimate are gone. A shallow floor can appear in the distance. Below Y 0, terrain appears when Minecraft loads it nearby.

The limit applies to DH level-of-detail sampling, including block and biome reads, heightmaps, rough height searches and light collection. Minecraft can still generate full chunks during DH's detailed pass. Real terrain, world height and the separate local sky mask are unchanged. Other dimensions and ordinary Minecraft presets use DH's normal behavior.

Older DH cache entries are clipped for display. Missing detail from an older build returns as DH refreshes the area. Test in unexplored terrain or a fresh world to see the new behavior immediately.

## Changes in 3.7.1

Version 3.7.1 removed the custom mountain, valley, fissure and land volcano generator. The optional openings in 3.7.9 follow existing underground faults. Distant Horizons keeps its original land estimates. Deep oceans still include sloping shelves, trenches, underwater vents and seabed structures. Open ocean water can now be detected above a shallow sand shelf at Y 56, which prevents it forming tall underwater pillars.

Underground biomes, caves, fault systems, resources and the optional integrated Nether remain. Existing worlds accept legacy surface settings and ignore them. Newly generated chunks use the new generator. Borders with previously generated terrain can have seams. A new world is best for comparing the changes.

## Installation

With Minecraft and any server closed, replace the previous mod file with **the-long-descent-1.21.1-3.8.2.jar**. Keep one copy on each side. The same mod ID, `descent`, is used. Remove the obsolete standalone `descent_horizons` companion if present. Keep Distant Horizons and Sodium installed separately for their features. The earlier separate gameplay companions are outside this build. The equipment is built in.

## In game

Open **Mods → The Long Descent → Config**. The new client settings live in `config/long-descent-unified-client.toml`. Older client configuration files remain untouched.

* **Vertical distance** starts at **Renderer default**. Minecraft, Sodium and DH keep control of distance. For a local view limit, select 1–32 sections of 16 blocks each, capped by horizontal distance.
* **Full depth** requires Sodium 0.8.15. Set the vertical range above zero, then move **Extra shaft depth** fully right. Keep **Adaptive** for simplified distant surfaces or choose **Full detail** for higher memory and rendering cost. Select **Done** on both screens. Return the first slider to zero to disable both controls.
* **Ocean visibility** fades from 48 to 96 blocks by default to obscure sky beneath deep water.
* **Distant Horizons 3.5.0** gets surface processing automatically in supported terrain. Optional ocean culling starts off for new configurations. Existing preferences are preserved. Real chunks retain the floor, structures and caves. View overrides start off. Existing DH data can take time to refresh.

Existing chunks keep their saved blocks. For a terrain comparison, use a fresh world with the same seed, preset and advanced settings. Allow terrain to finish loading, then compare nearby blocks with the distant view.

## Building and verifying

Use Python 3, a JDK with Java 21 support and the libraries directory of a Linux NeoForge 21.1.269 server installation. Set DESCENT_CLIENT to the mapped 1.21.1 client JAR and DESCENT_DH to the Distant Horizons 3.5.0 NeoForge JAR. Also set NEOFORGE_CLIENT to the matching NeoForge 21.1.269 client patch JAR or pass --patched-client. The script tries to find it relative to the mapped client. These libraries are build inputs and are not bundled. Set LIBS to the absolute server libraries path and SODIUM to the optional Sodium 0.8.15 JAR.

```bash
python3 build.py "$LIBS" --check
BIOME_SEED=42 python3 build.py "$LIBS" --reuse --test gear
BIOME_SEED=42 python3 build.py "$LIBS" --reuse --test gearseparate
BIOME_SEED=42 python3 build.py "$LIBS" --reuse --test gearoff
BIOME_SEED=42 OPENING_COUNT=24 python3 build.py "$LIBS" --reuse --test openings
BIOME_SEED=42 OPENING_COUNT=12 OPENING_VARIANT=off python3 build.py "$LIBS" --reuse --test openings
python3 build.py "$LIBS" --reuse --test runtime --sodium-renderer "$SODIUM"
for test in classic faults separate wide hadal biomes ores oreseparate
do
    python3 build.py "$LIBS" --reuse --test "$test" || exit 1
done
```

Use the mod JAR in build. Optional --mod accepts an additional test mod such as Create. The --dh-probe flag builds a test-only auxiliary JAR for disposable dedicated servers. Never install that probe in a player instance. Renderer tests run headlessly and do not benchmark live client FPS or graphics drivers.

The optional `--test outposts` check uses `BIOME_SEED` and `OUTPOST_SITES`. Supply a file of previously observed Hadal outpost centre X and Z block coordinates, separated by one space per line, for the given seed. Put suspected floating sites first. The check verifies surviving buildings after decoration and needs at least one suitable site. Local test coordinates and the world seed are excluded from the archive.

The `ores` and `oreseparate` tests check integrated and separate Nether worlds. Add `--mod /path/to/create.jar` to verify zinc alongside vanilla and native deposits. Use `--previous-caves` to simulate a world saved before 3.7.6. This removes the new field only in the disposable server's copy. The tests examine biome coverage, rock, exposed minerals, open shafts, water support, side gaps and waterfall anchors. They accept an optional `BIOME_SEED`.


The `openings` probe uses an isolated GameTest world. Supply `OPENING_VARIANT=wide` or `OPENING_VARIANT=separate` to test the other presets. The `off` variant removes the new field from a copy of the preset inside the test directory to reproduce an older save. Use `OPENING_ORDER=reverse` for the reverse order test. To exercise the birch trunk fixture, use `BIOME_SEED=93781 OPENING_VARIANT=wide OPENING_ORDER=wooded`. The optional `OPENING_MAPS=1` flag includes post-generation measurements in the test log. Each row-major 48×48 map stores three signed big-endian shorts per position, giving the original rim height, the first collision or liquid below it and the final world surface. Zero triples indicate uncut positions. Only the test harness records these data.

### Reproducing the equipment checks

The source archive includes all shipped resources. Building the mod alone does not require an image editor, Python packages or a separate animation library. To edit the art or recipes, install Pillow in your Python environment, work in a clean copy and run the generators from its root. They overwrite the corresponding resources under `src/main/resources`.

```bash
python3 tools/gear.py
python3 tools/forge_art.py
python3 tools/worn.py
python3 build.py "$LIBS" --check
python3 tests/gear_assets.py
python3 tools/field_guide.py
```

Open `build/equipment.html` locally. The guide uses the generated game meshes, pixel art and recipes. The optional browser test in `tests/guide.js` checks material totals, item selection, recovery patterns and the motion control on this page.

The short `gear`, `gearseparate` and `gearoff` runs cover integrated Nether, separate Nether and disabled structures respectively. Set CREATE to your local Create JAR for the machine protection test. The two longer surveys generate 100 possible locations per cache type in each mode. Run them one at a time with adequate disk space.

```bash
BIOME_SEED=42 python3 build.py "$LIBS" --reuse --test gear --mod "$CREATE"
python3 tests/cache_series.py caches "$LIBS" --java "$JAVA_GAME"
python3 tests/cache_series.py cachesseparate "$LIBS" --java "$JAVA_GAME"
```

For client captures, set JAVA_GAME to the Java 21 executable and MINECRAFT_INSTALL to the Linux installation containing libraries, assets and the Minecraft 1.21.1 and NeoForge 21.1.269 version profiles. This optional test needs a virtual KWin session, D-Bus, Xwayland and software OpenGL. The launcher uses a temporary profile. Append one `--mod` argument per optional mod to check compatibility.

```bash
python3 tests/visual/run.py "$MINECRAFT_INSTALL" --java "$JAVA_GAME"
```

The optional `--timing-probe` build flag produces a separate development fixture for disposable Hadal Depths servers on seed 42. It measures 100 idle ticks and requests 36 full chunks. Use `-Ddescent.timing.snapshot=true` when launching the test server to save its state and biome sample. Run `python3 tests/timing/compare.py first-directory second-directory` to compare two samples by name. Keep all test JARs out of normal installations.


### Model checks and comparison gallery

The build's `--check` suite runs `MotionProbe` on all 19 held models in both hands. It checks the side edges of a 1440 × 920 view, the near plane, motion stages and mirrored arm poses. The suite also includes `ArmourProbe`. It checks the baked parts of all 13 wearable models through 25 poses, including the visor scan and spent shield. Run `python3 tests/gear_assets.py` on the compiled mod to check the moving dial, reel, pike joint and hammer textures along with cache shapes, UVs, overlapping faces and attachment to the floor.

To regenerate the optional gallery, run `python3 tools/showroom.py`. Place the current screenshots under `build/previews/` and matching captures of the earlier version under `build/previews/previous/`. The local bundle comes with both sets. To capture matching angles from an older JAR, use a separate test directory, point the harness at that release and keep the same version of `Preview.java`. The included `tests/gallery.js` exercises the gallery controls in an open browser page.
