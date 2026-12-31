# Terra Profunda · 4.1.12

Version 3.9.3 was originally published as The Long Descent. Its JAR filenames and in-game menu labels retain that name.

## Checks for 4.1.12

Run the standalone gap and recovery checks with Java 21. TravelTest checks the 75 ms spike threshold, consecutive 50 ms misses, the 1.5 second hold after a spike, reset and clock rollover.

EdgeProbe checks 8,192 tile decisions against a brute-force test of both circles. Its spawn replay starts with the 81 level-10 tiles in the five-minute 4.1.11 sample. Of those, 64 intersect the guarded area. They cover all 205,861 positions in the requested circle. This test models eligibility. Actual requests depend on the DH quadtree and player movement.

VerticalMergeProbe compares packed results for 2,048 additional columns with repeated sizes, changed interior boundaries, ties, material changes and varying light. SizeOrder stores up to 64 layouts per worker, each limited to 512 entries. A cache miss uses the same quicksort as 4.1.11.

```sh
java -cp build/terra-profunda-1.21.1-4.1.12.jar tests/GapTest.java
java -cp build/terra-profunda-1.21.1-4.1.12.jar tests/IdlePreviewTest.java
java -cp build/terra-profunda-1.21.1-4.1.12.jar tests/RecoveryTest.java
java -cp build/terra-profunda-1.21.1-4.1.12.jar tests/TravelTest.java
```

Run `EdgeProbe` on the same classpath as `OrderProbe` to check the seven delayed tile positions from the 256-chunk test, including timer rollover and camera movement. In a disposable extended Overworld with DH loaded, call `testfield.RegionCheck.run(level)` on the server thread to verify that live edits stay visible and wrappers remain isolated between workers and replacement chunks.

Compile and run `VerticalMergeProbe` and `OrderProbe` with the 4.1.12 JAR, the DH 3.5.0 JAR and the NeoForge client libraries on the classpath. The vertical probe compares full packed outputs to DH, tests slices with nonzero offsets, changes model decisions and measures separate no-repeat and high-repeat workloads. The order probe checks camera bias, negative positions, duplicate positions, alternating expansion turns and complete queue drain.

For an integrated check, invoke `visual.ColumnCheck.run(clientLevel)` from an isolated Hadal client on its render thread. The check exercises the installed mixins across above-water and submerged camera states. Invoke `testmod.SectionReadCheck.run(serverLevel)` on an isolated NeoForge server. It compares 28,672 reads against the live section across seven palette widths.

`RecoveryTest` checks 100 returns to native capacity, repeated pressure and timer rollover. `IdlePreviewTest` checks the shorter startup retry with each queue independently occupied. `OrderProbe` checks 80 single admissions and compares 2,000 mixed queues against the 4.1.7 selection loop, including ties and duplicate positions. ColumnCheck compares mesh filter decisions with native lookups and exercises rule replacement and palette collisions. Its timing covers the lookup loop alone.

For a gameplay comparison use the same seed and fresh saves with identical settings. Measure the first five minutes above water without moving. Record the near gap count, outermost coverage, server ticks, and DH render loader time separately. Existing cache tiles and a pause affect these numbers.

## Checks for 4.1.6

Use a separate new Large Oceans world for each seed, including 8327111898828278124, 0, −415, 416 and −918273645. Run `testmod.WaterlineTest.check(level)` to compare 2,560 columns on each seed against individual native height calls. The current shelf fixture requires both smoothing flags. For a save upgrade, generate a world in 4.1.5, place a block, stop the server, replace the JAR and load the same world. Verify that the block remains and the saved source keeps `smooth_shelves` without enabling `blended_terrain`. The support fixture also covers a detached wall with 9,800 solid contacts in its neighbor and broken hanging flows of both fluids.

Run the idle retry and flight recovery checks with Java 21.

```sh
java -cp build/terra-profunda-1.21.1-4.1.6.jar tests/IdlePreviewTest.java
java -cp build/terra-profunda-1.21.1-4.1.6.jar tests/TravelTest.java
```

## Checks introduced in 4.1.5

Use a fresh Large Oceans world for each seed. Run `ShelfRegression.check(level)` on the server thread to compare the raw and adjusted floor at 48,841 lattice positions, revisit them after cache collisions, and verify 15,210 border interpolations. The test checks the shallow shore, basin and trench samples for exact equality. Run `testmod.SupportRegression.run(level)` to check a detached cross-border wall and a fluid column over a foreign water block.

Compile `tests/ShelfTest.java` alongside `src/main/java/descent/Shelf.java` and run `descent.ShelfTest` for synthetic peaks and slopes. The travel test below also verifies pause and recovery after a jump across the view distance.

## Checks for 4.1.4

Run `tests/FrozenIslandTest.java` as a server fixture on a fresh Large Oceans world using the seed listed in the test. The test checks the original 690 land columns before and after decoration, including 58 with a planned floor at or above Y 0. It also checks the positions and types of 4,682 packed and blue ice blocks around the site. It needs the Minecraft and NeoForge server classes and runs outside the mod JAR.

## Checks for 4.1.3

Run the travel and coverage test with Java 21 and the built JAR.

```sh
java -cp build/terra-profunda-1.21.1-4.1.6.jar tests/TravelTest.java
```

In a disposable NeoForge world with DH 3.5.0, call `testfield.HeightTest.run(overworld)` from a server-started test fixture. It compares all six heightmaps against Minecraft on a 1,664-block water column and eleven variants. It also checks that an empty chunk falls back to normal processing.

For save comparisons, serialize the same chunk after warmup. Check every block and biome after decoding, including sparse palettes. Record the time to save all dimensions separately. When investigating older saves, compare the terrain before decoration and inspect changed coordinates in finished chunks. A whole-chunk checksum includes trees and other surface features.

## Checks for 4.1.2

Run the preview test from the project directory with Java 21 and the fastutil JAR from the Minecraft libraries. It compares the retained height ranks against a full sorted history across 32 tiles with both sort orders.

```sh
java -cp "build/terra-profunda-1.21.1-4.1.6.jar:$FASTUTIL" tests/PreviewNeighborsTest.java
```

For an in-game comparison, use the same seed and preset with a fresh DH cache for each version. Check every height at the four detail levels. Measure preview time separately from full chunk generation. During a second pass, explore new terrain, then quit and let all dimensions finish saving. Compare saved blocks and biomes after loading. Use extra cases with gaps in the block palette and edits made after taking a save snapshot.

## Terrain checks for 4.1.1

Compare new Hadal worlds using the same seed. Test houses on a steady slope and beside a sharp drop. Check the center, roads and attached houses after a terminal house is omitted. An ocean ruin should still reject a cliff edge. Compare river and Nether falls after carving, looking for a continuous stream from a solid roof to a pool. Check a world created with 4.1.0 by comparing the block contents of a previously unexplored region against the same coordinates generated by the old JAR.

For timings use the same seed, mods, preset and processor count in each run. Exclude warmup. Measure full Minecraft chunks, DH surface tiles and DH detailed chunks separately. A preview tile contains 4,096 columns at its sampling resolution. It does not represent a fixed number of full chunks.

## Cave fog checks

In an enclosed dry cave, use a 12-chunk render distance and default vertical range. Travel into the integrated Nether and back up. The terrain fade should move from 114.4–176 blocks to 32–128 and back, passing through roughly 73–152 at 32 blocks above the boundary. Verify that the background stays black underground with and without Distant Horizons.

Look upward in an enclosed dry cave with DH rendering enabled, vanilla fog disabled in DH and the double-pass fade selected. Compare a nearby light with a second light beyond the visible range. The first should stay visible and the second should fade to black. Check again inside the integrated Nether, then return to daylight and verify the distant view comes back without changing DH settings.

## Seabed structure checks

In new Hadal Depths chunks, check the three sand layers and solid rock beneath shipwrecks and ocean monuments, including the three-block border around each monument. Verify that the wreck chests, monument gold and water above the roof remain intact.

## Frozen ocean checks

Ice can interrupt an individual tint layer. When the water resumes, lower layers can draw again. Only uninterrupted water allows the renderer to skip deep sections. The scan still stops at the configured depth.

A separate headless replay of 289 frozen and cold ocean chunks at the default 96-block depth covered 73,984 columns. In 3.9.1, the renderer skipped 7,592 backdrop faces under ice and 68,328 tint faces. The counts fell to zero in 3.9.2. Both builds marked the same 189 chunks as uninterrupted water. This checks generated geometry without a GPU. The private replay data is excluded from the packages.

## Integrated Nether light checks

The headless renderer test exercises Minecraft’s sky and block brightness lookups at Y −1776, −1777, −1784, −1776 and −1777. It compares all 256 combinations per position with the Overworld light curve. Terrain 3.9.0 differed in 765 of 1,280 comparisons. Terrain 3.9.1 matched in all 1,280, both alone and with the Sodium 0.8.15 fixture, Create 6.0.10 and the separate Mines 1.3.1-local.391 mod. The checks also cover the fog flag, the separate Nether’s ambient value and the underwater lightmap filter. They run without a GPU.

## 3.9.0 sand and water depth

The ocean tests generated full NeoForge chunks with normal and large oceans. At Y −1728 the two trenches contained 507 columns with three sand blocks over solid rock and five magma vents. The large-ocean basin at Y −1028 had another 256 three-layer sand columns. The water heightmaps matched the designed seafloor. The two border checks examined 993 solid blocks across steep trench walls. The samples cover one test seed.

The preview and server chunk paths share the same sand placement code.

## Alpha.13 dive checks

The client looks at one loaded column per active deep dive tick. A section whose palette contains only water-bearing blocks can be skipped. Fog and lightmap hooks use the resulting strength without scanning blocks per pixel. This effect adds no chunk tickets, terrain generation or network traffic.

The isolated runtime tests ran both with the terrain core alone and with Descent Mines 1.1.1 loaded separately alongside a Sodium 0.8.15 renderer fixture. The test constructs a 1,673-block water column at negative X and exercises a river biome, kelp, an ice cap, a missing chunk and 36 breaks across nine heights. The headless renderer calls the transformed pixel hook for all 256 combinations of block and sky light. Block light levels 12–15 keep their original colour.

The client checks cover sunlight attenuation, vision aid strength, short fog distances, settings migration, first and repeat call timing, re-entry and reset. Minecraft’s sound event parser resolves the subtitle and its JOrbis decoder reads the entire 9.6-second stereo clip. These checks use synthetic water columns and CPU rendering fixtures. Perceived brightness, volume and shader compatibility still need in-game evaluation.

## Alpha.11 startup checks

The old regeneration radius controlled refinements of existing data. DH 3.5.0 could still generate detailed terrain on the first request for a four-chunk-wide tile. A temporary plan override routes these requests through DH’s own rough generator during startup. DH reevaluates its retrieval queue when the plan changes, so pressure and pause events must never toggle the plan.

* In the 12/256 fixture, the wider band contains 15,800 positions and the near subset contains 3,384. Each chunk center with non-air terrain or water counts once, including a loaded cache entry. The estimator leaves the inner 14 chunks out. It measures potential coverage and does not guarantee every tile has been drawn.
* The client checks use DH’s config listeners to verify one switch into preview mode and one return to two-pass generation. They exercise the detail ramp, pressure, external ownership, explicit plans, multiplayer, pauses, cache reuse, movement, smaller radii and a cold-cache timeout at 9,600 active ticks.
* A test using DH’s own generator requested four nested footprints at data detail levels 0–3. The generator returned 16,384 non-air columns across 1,024 unique positions. Level 0 used rough features (step 6) and levels 1–3 used surface data (step 5). At completion, DH can still mark the whole tile empty even though the columns have been populated. The tracker inspects the populated columns directly and ignores air. The test also checked that level 0 became eligible for detailed generation again after the plan switched back.
* The retrieval worker and world generator both prioritize wider sections. Tests cover one to 100 admissions per batch, duplicate positions, negative coordinates, worker selection, idle permits, overload protection and a complete drain. The ordinary Minecraft preset keeps the native retrieval gate.
* The ocean regression checks cover 121 rough samples and 439 detailed columns across the two former island sites. The normal world and Large Oceans checks use temporary worlds with Create and Lithium. The release comparison checks the packaged terrain code and resources against alpha.10.

For a live comparison, create a fresh world with the same seed and presets. Stay still above water near spawn, keep Minecraft at 12 and DH at 256, and compare coverage beyond 12 and 32 chunks at five minutes after joining. Count each location once. Include the finest rough previews as well as coarse ones. Check again after detail resumes. Measuring the in-game speedup requires a live client run.

## Alpha.10 verification (historical)

Alpha.10 restored its DH startup queue, progress tracker and refresh scheduling from alpha.8. The release checks compare compiled classes against that version and the retained ocean and structure code against alpha.9. The alpha.9 scheduling changes described below are historical.

* The reported trench patch covered 112 columns over a 15 × 18 area. With the old width check removed, all 270 columns in the test rectangle follow the planned slope from Y −1696 to −1233. All 169 columns around the first site still reach the flat floor at Y −1028. Both tests verify open water, air above it and continuous support at the expected depth in the carver and completed chunk stages.
* Distant Horizons 3.5.0 passed 121 rough water samples and 439 detailed column comparisons across both sites. The encoded preview must agree with the scratch chunk. A real ore block may replace solid deepslate during playable generation because the distant generator skips underground ore placement. Both floors must be solid at the same height.
* Two cliffside ruin fixtures left 120 natural seabed columns. Standard and Large Oceans tests cover submerged wrecks, warm and cold ruins, monuments and ocean portals. A larger island and 199 ice caps survived the controls. Separate basin and trench tests compared 737,280 water cells with DH.
* The startup tests exercise request order, queue draining, adaptive limits and the return to normal behaviour in an ordinary world. They do not measure how long a live client will take to fill the horizon. For a comparable run, use the same seed and world options, stay unpaused near spawn and compare distinct cached positions beyond the normal 12 chunks before travelling.

## Alpha.9 checks and measurement limits

* In 21 paired batches in one JVM, the median cost of encoding a deep chunk fell from 1.153 to 0.972 ms, about 16%. The new encoder won 14 batches. This measures palette encoding only. It excludes disk writes and does not predict frame rate or total save time. The checks include 136 palette cases and a block and biome round trip covering 147 sections per chunk in two deep chunks.
* In a single-worker comparison with Create 6.0.10, the same 124,443 ore positions matched across 48 chunks in alpha.8 and alpha.9, including 20,738 zinc blocks. Generation order can affect concurrent placement in both versions.
* At a normal view distance of 12 chunks, the startup check includes 216 positions in the next two rows. Reaching 85% coverage there and meeting the wider coverage goal allows an early transition. A timeout still applies. Tests cover queue fairness, pending requests, pressure limits, resets and fallback. Live startup time and distant chunks per second still need a matched in-game comparison.
* In a four-chunk island regression, all 169 columns in the test square held water down to the basin floor at Y −1028. Detailed previews agreed. A shallow regression retained the buried aquifer and filled the water above the bed. The basin and trench fixtures verify level floors at Y −1028 and −1728.
* Standard and Large Oceans tests check supported structures and reject cliff sites. The flooded chamber fixtures cover a sealed slope and an intact 21-block water column under a flat basin. The above-ground placement draft is excluded from the test and release builds.

## Alpha.8 underground visibility and ore checks

The headless camera checks cover an enclosed cave with its roof 260 blocks overhead and a 192-block render distance. The fade ends at 176 blocks. Light from the sky, open columns and fluid views bypass the new fade. The renderer test applies the Minecraft fog mixin, verifies that it resets and checks the Overworld brightness calculation. Sodium distance and full-depth shaft checks run in the same fixture. A headless test cannot confirm the final pixels with a particular GPU or shader pack.

The ore tests sample 1,024 bands against the distributions of the registered Minecraft features. Create 6.0.10 zinc averaged 7.599 accepted centers per 128 blocks, compared with 7.582 expected. These are placement attempts per horizontal chunk, before testing the host rock and air exposure. The separate and integrated Nether tests also count actual ore blocks in generated caves across all nine biomes.

## Alpha.8 terrain checks

The ocean checks used a standard Hadal world on seed 0 and sampled 65,536 positions including negative coordinates. The same positions with ocean depth disabled must all defer to the vanilla seabed. The probe excludes structures by bounding box and checks a 16 × 16 area straddling four chunks at each level. It compares the playable floor and all water positions with both DH scratch chunks and encoded columns.

| Test | Result |
|---|---|
| Basin | 256 flat columns at Y −1028 and 279,040 water positions |
| Trench | 256 flat columns at Y −1728 and 458,240 water positions |
| Large Oceans | Preserved an island at Y 75 and confirmed water below 199 ice caps in one chunk |
| Flooded passage | Solid roof under the level bed at X 1152, Z −1458 |

The Large Oceans test exposed a pillar under interleaved ice and water at X −6656, Z 0. The new fill limit follows the lowest ice in that column, leaving the cap intact. A local test of old saves also confirmed that removed custom blocks can turn into air. Use a fresh world as described in the [installation notes](README.md).

## Alpha.8 scheduling and coverage

A small preview can start even when nearby chunk updates fill DH’s request queue. This exception is limited to a local deep Overworld during startup, once per 500 ms, with an idle generator and room in the downstream queues. It stays off under pressure or extreme backlog. Both the retrieval order and worker selection alternate early preview opportunities with ordinary work. The forward preference is bounded to six chunks. Missing meshes can take two priority turns before regular work gets a turn. A covered tile may wait up to half a second plus a tree tick for updates to settle.

With the mod managing the two-pass plan, the initial detailed radius is capped at 16 chunks. For a 256-chunk view and 25% detail it expands in steps of eight to 64. A warm cache can restore full detail after 600 active client ticks when coverage reaches 85%. The cap expires after 4,800 active ticks even on a cold or incomplete cache. Balanced adaptive mode keeps the worker count fixed, can rise from 85% to 90% after 60 stable stationary ticks and reduces runtime to 35% under pressure. Recovery is gradual. DH’s own server protection remains in charge of running jobs.

### Checks on the packaged code

| Headless test | Observed result |
|---|---|
| Simulated nearby queue saturation | One surface preview while idle, zero under pressure or overload, all three eligible requests after recovery |
| Repeated updates during startup | Five redraws fell to three for a covered tile. An incomplete tile kept all five |
| Native DH picker | Early surface work and ordinary work both dispatched. Split requests completed |
| Previously empty terrain replay | All 16 regenerated chunks contained terrain |
| Deep ocean preview above water | 256 of 256 columns simplified, 1,400 spans reduced to 768. Diving restored native detail |
| Cached ocean tile | Estimated coverage increased while the completed job count stayed at zero |

These are controlled tests with Minecraft 1.21.1, NeoForge 21.1.269 and DH 3.5.0. They do not establish a live speedup. The optional Statistics overlay aggregates completed source jobs over ten one-second buckets. Jobs vary in size and can overlap. With a 12-chunk Minecraft distance, the start ring samples chunk centers at square radii 15 through 32 around the entry point. A populated column list can include air. The percentage is a data estimate, independent of whether a mesh has reached the screen.

For an in-game comparison, use new worlds with the same seed and settings, remain still and unpaused above water, and record time to the first visible terrain beyond 12 chunks and coverage after four minutes. Check for gaps while moving afterward. Leave the existing cache in place.

## What changed in alpha.7

Distant Horizons 3.5.0 includes sections waiting for a parent mesh in its render backlog. When that count reaches the threshold, the tree can stop requesting missing terrain even if the render executor still has room. Nearby chunk lighting and repeated redraws also compete for CPU time.

The new scheduling rule applies to local deep Overworlds. It only intervenes when waiting sections tip the render count over the threshold. It checks the actual render, file and propagation queues, requires an idle generation executor and keeps the native provider checks. It allows at most two outstanding requests in this mode and starts a limited pass at most once per 500 ms. Normal scheduling has no additional cap. Neither the configured radius nor the vertical scan range is reduced.

A headless DH tree test used 500 waiting sections and ten synthetic positions. The provider rejected one position. While busy, the deep tree sent two requests, retained eight and respected a provider pause. When the backlog cleared, all nine allowed positions had been sent. The default Overworld sent zero while busy and nine after recovery. Checks also covered a running queue worker, full queues, outstanding requests, a clock rollover and DH retries.

### Component measurements

| Operation | Reference | Alpha.7 |
|---|---:|---:|
| Redraw requests from 189 notices, light load | 63 in alpha.6 | 18 |
| Redraw requests from 189 notices, busy | 46 in alpha.6 | 18 |
| Lighting one chunk with eight neighbours | 194.1 ms native DH | 89.6 ms |
| Simplifying 8,192 tall columns | 423.2 ms in alpha.6 | 396.2 ms |

The redraw test changed nine positions every 50 ms for a second, with a tree tick every 25 ms. All nine received their final edits. Each tile waits for 125 ms of quiet time or 250 ms when busy. The next tree tick after 500 ms releases a continuous stream of edits. A pending native retry can cover an edit that arrived before it.

The lighting figures are medians of ten paired runs with alternating order in an isolated deep world. DH copies neighbouring chunks during a nearby block light update. Each face step costs at least one light level. Propagation in a temporary copy stops when even an unobstructed path would run out of light before reaching the center. Every center light value matched. The final combined build also passed a separate comparison with 117,331 lit positions in the center chunk.

The vertical figures are medians of seven batches of synthetic columns. Strict ascending order needs no sort. Strict descending order needs one reversal. Mixed order or ties fall back to the original DH sort. All 20,480 test columns matched DH’s packed output exactly.

These measurements cover individual operations. Actual distant chunks per second and FPS still need a live game comparison. A busy server, pending near chunks or slow storage can still delay distant generation. No test resets the player’s cache.

### Compatibility checks

The alpha.7 regression suite used Minecraft 1.21.1, NeoForge 21.1.269, DH 3.5.0, Create 6.0.10 and Lithium 0.15.4 in isolated worlds. All 16 incomplete test chunks produced nonempty previews. Both detailed shoreline samples matched the original water in all 4,096 positions each. Rough previews differed at 57 and 10 of 1,024 positions respectively. The trench and dive checks below returned the same results as alpha.6. A separate headless Sodium test passed with DH absent.

## Ocean rendering in alpha.6 and alpha.7

The client applies the Y 0 limit to the render input of individual ocean columns in Hadal worlds. A mesh uses one camera state across the section and its neighbouring edges. Once uploaded, a section that includes eligible water is rebuilt by DH if the current view needs the other mode. The original column list, palette and stored generation steps remain available. There is no change to the generation queue, the full-height scan or the DH database.

In a disposable Hadal world on seed 0, the test used a 16 × 16 trench sample at chunk (−204, 432). All 256 columns qualified. The test used Minecraft 1.21.1, NeoForge 21.1.269, Distant Horizons 3.5.0, Create 6.0.10 and Lithium 0.15.4.

| Render input for the same trench | Full view | Above-water limit |
|---|---:|---:|
| Packed vertical spans | 1,401 | 768 |
| Columns with terrain | 256 | 256 |

That is a **45.2% reduction in input spans** in this fixture. Savings vary with depth and the complexity of the stored seabed. Rough tiles that already contain little underwater detail may see no benefit. This measures the amount of data going into mesh conversion. It provides no FPS or world generation speed measurement.

The headless test used DH’s real data transformer with test colours, block models and textured LODs disabled. Each water column retained its surface and covered an opaque Y 0 floor. After a dive all render and void data matched DH’s native output. A second check compared 458,239 playable water positions and 256 beds against the unmodified ocean. These checks do not exercise an actual GPU upload, shader pack or the time it takes for a visible tile to refresh.

Additional checks cover missing and incomplete columns, dry land, rivers, lakes, shallow banks, lava, air gaps, incorrect water height, disconnected spans, split water at the cutoff, a dive during a mesh build, resurfacing, the independent checkbox and loading older config files. The earlier 16-chunk missing-terrain case, a mixed Large Oceans shoreline and a headless Sodium runtime without DH were also checked.

## Earlier alpha.5 measurements

### Distant Horizons 3.5.0

This build targets repeated work when the player holds still, especially when nearby chunks keep changing. It keeps DH’s native height scans, render distance, quality settings, thread pool size, generation limits and server health protections. No database or saved world conversion is needed.

### What the checks measured

| Isolated operation | Alpha.4 or native DH | Alpha.5 |
|---|---:|---:|
| Worker CPU time for one delayed update | 240.43 ms | 0.97 ms |
| Elapsed time before dispatch | 251.06 ms | 251.65 ms |
| Queue passes during that wait | 5,120,295 | 50 |
| Render notices for 100 updates of one section in one batch | 900 | 9 |
| Median time to simplify 8,192 tall synthetic columns with the active mixin | 644 ms | 584 ms |

The queue comparison used one update on each build. DH still waits 250 ms before dispatch. The worker now sleeps briefly while it waits, checks for incoming work under the notification lock and wakes on enqueue. Tests checked a second update, new work arriving during the wait and shutdown. This affects DH’s own dispatch worker on every world using the supported DH version.

The vertical comparison used five timed batches per JVM. The active mixin reduced median time by about 9%. A separate comparison of 16,384 columns checked every packed output value against DH. The optimization keeps DH’s merge rules and skips repeated checks of previously rejected vertical segments. It applies to columns with at least 16 entries, including gaps, wherever DH uses that algorithm.

These are component tests. They do not estimate FPS or guarantee a particular rate of new tiles on screen. A live session is needed to confirm that the horizon continues to expand after nearby chunks settle.

### Tile refresh and missing coverage

In a local deep Overworld, DH can send up to nine render notifications for one change. A short queue groups duplicate positions, including neighbouring tiles, and releases them to DH after 125 ms. When redraws back up, it stages fewer at once. The next tree tick after 500 ms hands off the rest even if new changes keep arriving. This can delay redraws of existing tiles. The queue holds up to 4,096 distinct positions per tree. Overflow follows DH’s usual path. The mod does not discard game updates, change terrain records or mark absent data complete.

DH’s own list of missing tiles is sorted by distance to each tile’s closest edge around the camera target. This brings nearby diagonal gaps forward. DH’s original order breaks ties. The checks covered concurrent producers, overflow, later changes at the same coordinates, all eight neighbours and 3,750 request positions. A headless DH tree test confirmed 900 notifications became nine in a local deep world and remained 900 in the default Overworld.

### Shoreline regression

The detailed preview missed water because vanilla cave and canyon carving can open ground into the sea after surface construction. DH’s temporary surface pipeline skips that stage. On mixed water and land chunks in a Hadal preset, the preview now runs the relevant seeded vanilla carvers before the existing ocean pass. It reads donor biomes from the sampler without generating neighbouring playable chunks. The fast preview checks density at aligned samples near sea level and limits each correction to two blocks.

| Shoreline check | Detailed water differences out of 4,096 | Rough differences out of 1,024 |
|---|---:|---:|
| Reported Large Oceans shore, alpha.4 | 147 | 97 |
| Same shore, alpha.5 | 0 | 57 |
| Another Large Oceans seed, alpha.5 | 0 | 13 |
| Standard Hadal coast, alpha.5 | 0 | 10 |

All 3,426 source water positions on the reported shore survived encoding. Rough tiles interpolate between samples and omit cave carving. Their edges may shift when detailed terrain arrives. A separate trench check covered 256 beds and 458,239 water positions. Blocks, biomes and lighting matched native conversion. The previously unsupported passage, underwater chamber, arch and vent checks also passed.

### Matched generation check

| Paired runs on the same Large Oceans seed | Alpha.4 | Alpha.5 | Change |
|---|---:|---:|---:|
| Estimated surface columns per second | 34,876 | 34,078 | -2.3% |
| Detailed chunks per second through lighting and conversion | 28.14 | 27.19 | -3.4% |

Each fresh localhost server used five visible processors and a 4 GiB heap. Two alpha.4 control runs preceded two alpha.5 runs using DH’s per-worker density cache. Two intermediate runs without the cache averaged 32,638 rough columns per second. Their terrain checksums matched the final alpha.5 runs. Each run timed 786,432 rough columns at four levels of detail and 240 detailed chunks after warmup. Rates divide total work by total elapsed time for each build. All 122,880 detailed columns per build contained terrain. This samples generation capacity with no client attached. It excludes live render work and competition between nearby updates and new requests. The shoreline checks add work near sea level. The sample is small. The new checks trade some raw preview throughput for shoreline accuracy.

### Compatibility and repeatability

The checks used Java 21, Minecraft 1.21.1, NeoForge 21.1.269, Distant Horizons 3.5.0, Create 6.0.10 and Lithium 0.15.4. The native minimum stayed at Y −2032 in deep worlds and Y −64 in the default Overworld. All 16 chunks in the previous unfinished-chunk case produced terrain. Headless Sodium 0.8.15 tests and Hadal and Large Oceans generation without DH passed. The DH hooks require version 3.5.0.

## Earlier alpha.4 measurements

Distant Horizons produced **26.92 detailed chunks per second** on alpha.4 and **24.50** on alpha.3. The combined change was **+9.8%**. Each row shows one fresh disposable world, in test order.

| Build | Generation through lighting (ms) | DH conversion (ms) | Detailed chunks/s |
|---|---:|---:|---:|
| alpha.3 | 9,528 | 317 | 24.38 |
| alpha.4 | 8,428 | 348 | 27.35 |
| alpha.4 | 8,734 | 324 | 26.50 |
| alpha.3 | 9,418 | 324 | 24.63 |

Both builds used the same Large Oceans seed and grid. Each run warmed up with 32 chunks and timed three batches of 80 chunks in groups of 16. All 61,440 timed columns per run contained terrain. Rates include lighting and conversion. The combined rate divides 480 by total measured seconds for each build. The test excludes startup, rough surface estimation, cache writes, network transfer and display. It measures generation capacity in this fixture. In-game results depend on other mods, cache coverage, worker settings and server load.

Each local server used Java 21 with five visible processors, a 4 GiB heap, Minecraft 1.21.1, NeoForge 21.1.269, DH 3.5.0, Create 6.0.10 and Lithium 0.15.4. The tests used separate working directories and left the player's settings alone.

### Changes in alpha.4

* During a temporary DH surface pass, the mod reuses the climate inputs for repeated requests at the same coordinates with the same sampler. It still executes Minecraft’s biome selection on each call. Coordinates outside the small cache go to the original sampler. The cache ends with the surface pass.
* The surface material loop checks for empty bottom sections in temporary chunks. It keeps every occupied section and the one-block lookahead. DH still controls how far it scans. This optimization does not change the world height or limit the blocks passed to DH.
* The detailed preview runs the same ocean feature placement as playable chunks. Shallow columns skip deep features and only valid vent candidates need the volcanic noise calculation.
* New underwater passages can connect their outer walls to the seabed lining. The floor can extend through up to four air blocks toward existing rock. The usual support check still runs. Existing terrain and cached previews remain as saved.

### Verification for alpha.4

The marine test reproduced a detached floor on standard Hadal seed 0 at X 1024, Y −452, Z −1606. The cleanup pass had removed the five-block floor and left a dry pocket at the opening. With the fix, water continues through the mouth to the new supported floor. The original smooth basalt below it survives. The test checks playable blocks, temporary chunks and DH’s encoded data there and at another passage, a flooded chamber, an arch, a magma vent and bubbles.

| Water and support check | alpha.3 | alpha.4 |
|---|---:|---:|
| Basin water mismatches | 1,996 | 0 |
| Air blocks among the first five layers below the basin floor | 11 | 0 |
| Trench vent blocks shown as water | 9 | 0 |

Across four samples on a second seed, the shelf, slope, basin and trench each had 256 wet columns. The detailed previews agreed with the playable water throughout those columns, including 774,686 water positions. All 4,096 detailed shoreline samples matched. The rough view differed at 10 of 1,024 positions. The rough estimate can shift as detail arrives. These checks cover selected sites and do not guarantee every ocean on every seed.

The separate trench fixture compared 256 floors and 458,239 water positions. Native conversion and optimized conversion agreed on blocks, biomes and light. The regular Overworld and Hadal tests retained minimum heights of −64 and −2032. All 16 chunks in the unfinished-chunk reproduction contained terrain. Both Hadal and Large Oceans also passed the terrain and structure tests without DH.

Across two comparisons during development, 271 of 272 chunks had identical serialized block, biome, height and light digests every time. One boundary chunk varied. Both versions of that chunk occurred with the new surface optimizations enabled and disabled. All output variants had a match in the control runs. The test does not establish the cause of the variation or guarantee identical output across all runs.

## Earlier alpha.3 results

On the Large Oceans test world, DH generated **36,191 rough surface columns per second** with alpha.3 compared with **18,470** with alpha.2, a gain of **95.9%**. Detailed terrain including conversion rose from **22.63 to 23.65 chunks per second** (+4.5%). These are combined rates across two runs per build. Actual exploration speed depends on player movement, server load, the cache and other mods. The tests did not measure client FPS.

| Run | Rough columns/s | Detailed chunks/s | Detailed generation ms | Conversion ms |
|---|---:|---:|---:|---:|
| alpha.2 first | 18,488 | 22.42 | 9,904 | 800 |
| alpha.2 repeat | 18,451 | 22.84 | 9,744 | 762 |
| alpha.3 first | 35,507 | 23.73 | 9,729 | 384 |
| alpha.3 repeat | 36,901 | 23.56 | 9,788 | 397 |

Each run used a fresh world, the same seed and request grid, Java 21 with five visible processors and a 4 GiB heap, NeoForge 21.1.269, DH 3.5.0, Create 6.0.10 and Lithium 0.15.4. The second pair ran in reverse order. After warmup, each run timed 786,432 rough surface samples across four detail levels and 240 detailed chunks including lighting and conversion. The benchmark measures generation directly, excluding client display, network transfer and database writes. The sample grid includes overlapping requests.

All 61,440 detailed columns per run contained terrain. The span counts and aggregate height and light checksums matched between builds. All 12 rough height checksums repeated in alpha.3. Two of the 12 differed between alpha.2 runs at the coarsest detail level. The two versions also produced different rough estimates. DH accepted the fast density estimate with alpha.3 after the mod applied the selected ocean settings to the candidate. Alpha.2 used the slower fallback on this seed. DH still checks candidates and can reject them in other worlds.

### Alpha.3 ocean checks

The terrain tests checked 512 columns from the predicted seabed to sea level, including six solid layers at each floor. Neither test trench contained a dry gap. A raised arch was connected to its foundation and the bubble vent had a continuous path to magma. Shipwrecks, ocean ruins, monuments and buried trial chambers passed their placement checks.

The full-depth DH trench test compared all 256 beds to Minecraft, checked 458,239 water positions and found 110 uniform sections eligible for reuse. DH produced identical block, biome and lighting spans with and without lookup reuse. Separate tests rejected mixed sections containing a single air, stone, kelp or lava block. DH keeps its native range, including Y −2032 on Hadal worlds and Y −64 in the standard Overworld. The original incomplete-chunk reproduction returned to DH for generation and all 16 chunks contained terrain.

The shoreline test selects an unloaded coast using Minecraft's biome and height calculations. It generates a DH preview first, then loads the matching Minecraft chunks. It compares the presence of water at Y 62 on the same coordinates. The rough preview samples every second block along both axes.

| Coast on seed 0 | Matching detailed positions | Matching rough positions |
|---|---:|---:|
| Hadal Depths | 4,096 / 4,096 | 1,013 / 1,024 |
| Large Oceans | 4,096 / 4,096 | 970 / 1,024 |

A rough shoreline may shift when more detail arrives. The check requires exact agreement for detailed water and allows up to 10% disagreement in the rough sample. These are regression checks on two coasts. They do not guarantee every shoreline will be identical.

## Earlier alpha.1 measurements

The remaining results compare alpha.1 with 3.8.2. They predate the changes in alpha.2 and alpha.3.

The alpha.1 preview reduced work during chunk generation, Distant Horizons sampling and rendering. Those historical comparisons predate the removal of custom blocks and items.

## Generating new terrain

The median time to request 36 full chunks fell by **3.8%**. The median of the three runs' 95th percentile chunk request times fell by **6.6%**. Three runs on one seed give an initial indication of performance. They cannot predict FPS, server tick times or distant terrain throughput in other modpacks.

| Build | Total seconds by run | Median total | 95th percentile request by run |
|---|---|---|---|
| 3.8.2 | 6.999, 6.611, 6.481 | 6.611 s | 354, 290, 294 ms |
| 3.9.0-alpha.1 | 6.092, 6.360, 6.383 | 6.360 s | 268, 288, 275 ms |

Each run used a fresh Hadal Depths world on seed 42 in a separate Java 21 process. The test used Minecraft 1.21.1, NeoForge 21.1.269, Create 6.0.10, Lithium 0.15.4, a 4 GiB heap limit and five processors visible to Java. It requested one warmup chunk at (−128, 128), then timed synchronous full chunk requests at X −55 through −50 and Z −61 through −56. The timer excluded startup and snapshot recording. Distant Horizons was absent from the server benchmark.

## What changed

* Cave placement reuses exact horizontal noise and temperature endpoints for the 16 biome columns in a chunk. Workers keep separate values tied to the seed and coordinates. All 289,520 comparisons with the original formulas matched.
* Terrain support checks reuse the detached ownership mask and track visited blocks in 16 × 16 × 16 sections. A comparison against 3.8.2 matched reads, writes and final states in 166 synthetic cases, including the 8,192-position limit. Median temporary allocation fell from 775,240 to 200,048 bytes in a dense border search and from 578,832 to 406,968 bytes for a tall thin column. Some individual checks, including a tall wall, took longer.
* The Distant Horizons height cache retains exact results on regular grids. On the second pass through a 512 × 512 grid at eight-block spacing, misses fell from 58,903 to zero. Sampling ocean depth across 32 × 32 chunks took 17,161 distinct calculations versus 19,344 in the original traversal. The caches remain bounded. Different paths and changing worlds can still cause misses.
* Adaptive shaft rendering groups the same 324 samples by chunk. Loaded chunk lookups fell from 108 to 36 per aligned tile. A comparison across 257 tiles matched 6,978,192 vertices and colours. A full armour set reads up to four effect timestamps per frame, down from 16.

## Terrain comparisons

With one background worker, both builds matched at every position across the same 36 full chunks, including **21,676,032 block states and 338,688 biome samples**. This pair ran concurrently to compare contents only.

With multiple workers, all biome samples matched. Repeating 3.8.2 against its first run changed 757 to 1,967 blocks. The alpha differed from that first run at 1,970 to 2,594 blocks, mostly around basalt, lava and air. The largest difference was 0.012% of blocks. The tests do not establish the cause of every difference or guarantee identical decoration under concurrent generation.

In a separate 16-chunk comparison at the surface generation stage, both builds produced the same checksums across 9,633,792 blocks and 150,528 biome samples. CRC32C was 2302058582 for registry IDs and 3165793301 for state names. The support, fluid, biome, lighting, spawn and save checks passed.

## Client compatibility

The renderer tests covered 1,200 camera moves and a shaft down to Y −2032 with the Sodium fixture. These results do not measure gameplay FPS.
