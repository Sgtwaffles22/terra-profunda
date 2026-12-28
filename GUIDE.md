# The Long Descent

**Minecraft Java 1.21.1 · NeoForge 21.1.269 · Java 21**

**3.6.0 · The Shifting Earth** adds geological regions, terrain presets and a seed preview to new Hadal worlds. Ocean visibility and optional Distant Horizons settings are client preferences. Minecraft and your installed renderers control view distance.

1. Open **Create New World → World → World Type** and choose **Hadal Depths (Deep Oceans)**.
2. Check **Large Oceans** for wider seas and scattered islands. Leave it unchecked for normal coastlines.
3. Check **Integrated Nether** for a Nether that begins at Y −1777 in the Overworld. Uncheck it for a separate Nether and normal portal travel.
4. Open **Advanced Terrain Settings** for the full set of choices. Select **Done** to return to the dropdown, then **Done** again to apply. Cancel or Escape discards the changes on the current screen. Clicking outside the dropdown discards the entire draft.

The default when first choosing Hadal Depths is regular oceans with the integrated Nether. Open the dropdown again to review your choices. Use the mouse wheel or page buttons to browse a long list. Keyboard users can open it with Enter or Space, move between rows with the arrow keys, jump to the first or last row with Home or End, and use Tab and Space for the checkboxes. The usual alternate list is available by holding Alt while opening the menu.

Choose **The Long Descent (Classic)** for the original generator. Vanilla and other mods’ presets remain separate. If a data pack removes any of the four Hadal presets from the active list, the remaining variants appear individually.

| World type | Dedicated server level type | Nether begins | Bottom |
|---|---|---:|---:|
| The Long Descent | `descent:long_descent` | −1000 | −2000 |
| Hadal Depths – Integrated Nether | `descent:hadal` | −1777 | −2032 |
| Hadal Depths – Vanilla Nether | `descent:hadal_vanilla` | Separate dimension | −2032 |
| Large Oceans – Integrated Nether | `descent:large_oceans` | −1777 | −2032 |
| Large Oceans – Vanilla Nether | `descent:large_oceans_vanilla` | Separate dimension | −2032 |

## Advanced Terrain Settings

Each new Hadal world stores its own choices. The quick checkboxes and advanced screen share the same draft. **Defaults** restores Normal oceans, Hadal depth, Normal caves at 100%, 256 Nether layers and all five switches on.

| Control | What it changes |
|---|---|
| Oceans | Normal keeps vanilla coastlines. Large spreads continents out. Massive gives broad stretches of open water, so a mainland or suitable spawn may take longer to find. |
| Depth | Vanilla keeps the natural seabed. Deep limits trenches to Y −576. Hadal extends them toward the Nether. Volcanic islands are a separate switch. |
| Caves | Normal, Large and Colossal change the span of cave networks and the height of cathedral chambers. |
| Frequency | Adjust how often rock opens into passages from 50% to 150%, in steps of 5%. This is a density adjustment, not a percentage of air blocks. |
| Underground rivers | Generate winding rivers, lakes and waterfalls at Y −264, −762 and −1304. |
| Volcanic islands | Raise basalt cones and magma craters in open seas. Underwater structures avoid their centers. |
| Integrated Nether | Turn off for the vanilla dimension. The thickness control then becomes inactive. |
| Nether layers | Set the thickness of the underground Nether, including bedrock. The entrance, portal unlock and Nether rules move together. |
| Modded ores and Modded biomes | Toggle the extra ore veins and imported underground biomes added by The Long Descent. Each mod retains its own generation. |

| Nether layers | Entrance Y | Deepest Hadal bed Y |
|---:|---:|---:|
| 256 | −1777 | −1728 |
| 320 | −1713 | −1664 |
| 384 | −1649 | −1600 |
| 448 | −1585 | −1536 |
| 512 | −1521 | −1472 |

With a separate Nether the deepest Hadal floor is Y −1728. All Y coordinates below assume default thickness. To host a custom setup, create the world with these controls and transfer the closed world to a matching server. The server preset IDs above use default settings.

**Underground landmarks.** Look for paired pillars and rock bridges crossing tall chambers, crystal spires and undulating bands of rock. Approaching an integrated Nether, basalt and magma become more common. Lava pours from chamber roofs, and crossing galleries connect the vaults around fortresses and bastions.

### Terrain presets and seed preview

Open **Advanced Terrain Settings → Terrain presets and seed preview**. Choose a preset before fine-tuning individual sliders. Each preset replaces the full terrain draft, including the quick checkboxes. Moving a slider selects Custom. **New seed** rolls a seed for this draft. Choose **Done** on each screen, including the outer world type dropdown, to apply. Cancelling the outer dropdown discards the draft.

| Preset | Starting point |
|---|---|
| Balanced | Default Hadal terrain with the integrated Nether |
| Realistic | Gentler ridges, fewer faults, narrower passages and Deep oceans |
| Extreme | High ridges, rougher rock, larger caves and frequent faults |
| Ocean World | Massive oceans with a shorter shelf and more volcanic islands |
| Hollow Earth | Colossal, closely connected caverns and extensive inland seas |
| Volcanic | More volcanoes and faults, a 512-layer Nether and broad lava basins |
| Custom | Keeps your current values for editing |

Cycle the preview button through **Map**, **Depth** and **Section**. The map is centered at X 0, Z 0. Hover for coordinates. Darker blues indicate deeper water. The section runs west to east along Z 0. It shows rock types, schematic cave openings and river levels, and the integrated Nether in red. The preview samples the world seed and climate in short batches. Elevations and caves are estimates. Structures, decoration and third-party changes can affect the final landscape.

All 20 sliders have a balanced value of 100% and move in 5% steps. They control generation weights and sizes. Existing Minecraft features can still appear at zero.

| Tab | Controls |
|---|---|
| Surface | Mountains, ruggedness and valley depth. Look for long ridges, coastal cliffs and passes. Faults can cut canyons with natural bridges. |
| Oceans | Trench frequency, volcanic island density and shelf width. Explore spreading ridges, plateaus, seamounts, vent fields and connected flooded passages. |
| Caves | Cathedral height, connections between passages and vertical openings. The earlier screen still controls overall size and frequency. |
| Geology | Regional contrast, faults, band folding and ore yield. The ore control adjusts vein attempts made by the core, including imported veins. Near faults there is a local bonus. Other mods retain their independent ore placement. |
| Water | Aquifers, inland seas and river density. Cross-streams join waterways at three elevations. Look for spillways and surface river sinks. |
| Nether | Lava basins, vault volume and volcanic activity. The lava setting changes the extent of open basins and channels. The base lava level stays fixed. Volcanism also affects the Overworld. |
| Performance | Terrain detail. Below 50% the surface skips a fine noise layer. Above 100% it adds a finer one. This choice is saved with the world. |

The seven geological regions are limestone, granite, volcanic, sedimentary, crystalline, fault and abyssal. They shape rock and openings within existing biomes. Imported biomes can keep their own floor materials. Setting rock regions to zero retains the biome palette. Existing biome and structure inclusion rules still apply.

## Hadal Depths

The table above lists the saved presets. The **Large Oceans** checkbox selects one of the two Large Oceans presets. On a dedicated server, set `level-type` in `server.properties` to the matching ID above before first generation. For example, `level-type=descent:large_oceans_vanilla` uses broad seas and a separate Nether.

**Large Oceans** changes the distribution of continents and adds islands using a second, smaller pattern. The land surface and biome map use the same coastline. The choice is saved with the world. Choose it when creating a world. Changing the server level type later does not convert an existing save.

At the default Hadal depth, the first 100 blocks from shore retain their original seabed. The generator samples surrounding land and water on a 32-block grid. It shortens the shelf in medium seas and gives broad oceans a longer transition. A small bay can stay shallow throughout. Islands count as land. Distances are approximate.

| Region | Distance from nearest land | Water depth |
|---|---|---|
| Coast | First 100 blocks | Original Minecraft shoreline |
| Continental shelf | 100–192 blocks | Usually 20–60 blocks |
| Shelf edge | Around 192–320 blocks | Steep faces and ledges descend to about 1,000 blocks |
| Open basin | Beyond about 320 blocks | Usually 800–1,400 blocks, broken up by submerged mountain ranges and ravines |
| Trenches | Along narrow bands beyond 448 blocks | Up to 1,790 blocks, with the floor at Y −1728 |

On seed 0 in **Hadal Depths**, follow X −3072 south from Z 6212 to Z 6528. The seafloor drops from Y 48 to Y −953 along this route. Bring Water Breathing and Night Vision. The deepest trench leaves 48 layers above the integrated Nether, including any caves.

On seed 0 in **Large Oceans**, look for an island at X 3008, Z 2496. For a much deeper dive, follow Z 3968 from X −4096 to X −4032. The seabed drops from a submerged peak at Y −337 to a trench at Y −1728 over just 64 blocks.

**Shipwrecks and ocean ruins** settle onto solid foundations in newly generated Hadal Depths and Large Oceans chunks. Separate buildings in a cluster follow the slope, while overlapping layers of a cold ruin share an elevation. Chests and archaeological blocks remain part of the structures. Beached wrecks keep their original placement.

**Exploring the ocean.** Follow the shelf edge into winding canyons. Sand and clay give way to tuff, deepslate and basalt. Look for submerged stone arches and flooded galleries with openings in the bed. Magma vents pull swimmers down in bubble columns. On seed 0 with the default Hadal settings, look for volcanic rock above the water near X −2776, Z 7353.

**Ocean visibility.** Open **Mods → The Long Descent → Config**. Set **Ocean** from 48 to 160 blocks. The tint starts halfway down and increases in nine steps toward a solid sky blocker. At the default 96 blocks, that means a fade from about Y 14 through Y −34. Set **Darkness** from 25% to 150% to change the strength of the tint. Select **Done** to save both sliders locally. Fog, shaders and your render distance can limit visibility.

The view responds to camera height and angle. Diving restores the underwater view as the tint fades out. The client reuses unchanged water geometry and checks uniform sections as a group. The sky blocker only covers continuous ocean columns. Openings remain visible.

**Seabed placement** uses the same four surrounding height samples as the terrain generator. This keeps new wrecks, ruins and monuments aligned with steep slopes between samples. Adjacent chunks can reuse recent seabed calculations. Previously generated structures stay in place.

**Ocean monuments** stand on a level stone terrace at the seabed. **Trial chambers** are buried below the deepest part of their surroundings, with rock over the rooms. Sites that cannot fit above the Nether boundary are skipped.

**Existing Hadal saves** from 3.5.0 and earlier keep their previous generator in new chunks. The versioned geology field is present only in new 3.6.0 presets. The new terrain features require a new Hadal world. Client visibility settings also work in older Hadal worlds. Already generated structures and terrain stay in place. Expect possible abrupt changes where older chunks meet 3.3.0 terrain. A new world gives continuous coastlines. The two older world types retain their previous oceans.

**Vanilla Nether** keeps the caves, custom ore tiers and reef in the Overworld, with Overworld water and bed rules all the way down. Light an obsidian portal to visit the separate Nether immediately. The core leaves Nether biomes, fortresses, bastions, quartz, ancient debris and Nether-specific mod content to the separate dimension. The Rime Vaults continue into the lower cave layers. The optional Abyss Heart works from Y −1777 down in the Overworld.

**Integrated Nether** occupies the last 256 layers including bedrock. At Y −1776, water and beds still behave as they do in the Overworld. At **Y −1777** each player unlocks portal travel, new water placements evaporate, beds explode and charged respawn anchors work. The portal route stays in the same world. Fortresses and bastions occupy the lower caverns above the lava sea.

| Integrated Hadal layer | Y range |
|---|---|
| Moss Hollows | −65 through −532 |
| Opal Galleries | −533 through −1118 |
| Rime Vaults | −1119 through −1776 |
| Crimson Rift | −1777 through −1835 |
| Soul Catacombs | −1836 through −1897 |
| Cinder Sea and the reef | −1898 through −2032 |

Depth examples in the remaining sections use the original and Beyond Bedrock coordinates. For Hadal Depths and Large Oceans use the table above and the in-game Field Guide if installed. Keep existing integration configuration heights in original coordinates. The core maps those ranges into the new bands. Third-party mods with their own fixed height checks may still need adjustments. Integrations can query `NetherRegion.top(level)` for the local threshold. In Vanilla Nether mode this returns one block below the build floor. For a position check use `NetherRegion.isNether(level, pos)`.

When upgrading a 3.x world, back it up first and replace the core and each installed companion together. Use the same selection of companions on both sides.

[Get NeoForge](https://neoforged.net/) · [Report an issue](https://github.com/Sgtwaffles22/the-long-descent/issues)

## Choose your installation

For a **new terrain-only world**, install just `the-long-descent-1.21.1-3.6.0.jar` and [choose a world type](#start-a-world). The core provides the cave layers, ores, raw shards, reef, integrated Nether, portal rules, vanilla and modded generation bridges, vertical rendering and performance settings. It adds no custom entities, machines, traders, equipment or guidebook.

For a **2.3.4 save**, use [the migration steps](#upgrading-from-234) before opening the world.

Each companion is a separate JAR that requires the matching core. Install the same set on clients and server. Create remains optional.

| Companion | Adds | When combined |
|---|---|---|
| [Industry](#railways) | Lifts, tunnel borers, machinery, rail transport, cargo and Create drives | With Inhabitants, markets gain rail lines, workshops and district building |
| [Inhabitants](#underground-settlements) | Settlements, shelters, residents, surveys, trades and contracts | With Creatures, guards offer defense contracts and raiders attack |
| [Creatures](#creatures-and-boss-challenges) | Wildlife, blooms, monsters, champions, bosses, trophies and spawn eggs | Without towns, sneak while ringing a Resonance Bell at the usual depths to challenge the Iron Sovereign or Iron Colossus |
| [Exploration](#miners-field-guide) | Guidebook, journal, shard effects, gear, vaults and Hearts | The book follows installed companions. Vaults and settlements use ladders when Industry is absent |

The walkthroughs below describe the full set. Without Exploration, machinery recipes substitute diamonds for Deepsteel. Without Creatures, recipes use iron blocks for Machine Plates, netherite scrap for Foreman Seals and Nether Stars for Crowns and Sovereign Cores. Use the in-game recipe list to check the active ingredients.

## Upgrading from 2.3.4

1. Close Minecraft and the server. Back up the entire world, mods and configuration. Test a copy first.
2. Remove the 2.3.4 JAR. Extract all **five** matching JARs from the complete ZIP into `mods`, or download them individually. Keep the same other mods, including Create if previously used. Never load both versions together.
3. Keep the current preset and configuration. The full set uses the original `descent:` registry IDs, including the guide and journal attachments. Check the copy for inventory, trading, machines, lifts and saved progression before continuing with the original.
4. If anything is missing, stop without accepting removal prompts. Restore the untouched backup with [2.3.4](https://github.com/Sgtwaffles22/the-long-descent/releases/tag/v2.3.4) and the original mod set.

Opening an existing world without a companion that provided its content can permanently remove blocks, entities and items. There is no automatic conversion of those objects to vanilla equivalents. Start a fresh world to switch from the old combined mod to terrain alone. Terrain already generated stays in place.

[Railways](#railways) · [Industrial Depths](#industrial-depths--220) · [Lift instructions](#riding-the-lift) · [New biomes](#the-deep-wilderness) · [Boss fights](#creatures-and-boss-challenges) · [Equipment](#expedition-equipment) · [Settings](#client-and-server-performance)

## Railways

![The six railway workers, four enemies, passenger and freight cars, cutter head and sliding-door lifts](docs/railway.png)

### Cut a railway tunnel

1. Open **Miner's Field Guide → Recipes** to find the **Horizontal Tunnel Borer**. Place it at rail height while looking in the direction of travel. The machine stays at the entrance. Cutting starts one block ahead.
2. With **Create**, fit a **Crown Drive** on top, drive it from above with a vertical shaft and supply **Create Train Tracks**. Without Create, use ordinary rails and coal or charcoal. One fuel item powers two slices.
3. Feed tracks and **Shaft Braces** by hand or through the item handler. Each metre costs one brace and one track per lane. An optional **Gearbox Upgrade** halves the interval between cycles down to a six-tick minimum.
4. Right-click with an **empty hand** to open the controls. Select a profile, stand clear, then press **Start**. Use **Stop** before changing sizes. Changes apply to future cuts. **Collect** takes drops that fit in your inventory. A hopper or funnel can drain the 26 output slots.

| Profile | Clear opening inside the lining | Track position |
| --- | --- | --- |
| 7 × 7 | 5 × 5 | Center |
| 9 × 9 | 7 × 7 | Center |
| 11 × 9 | 9 × 7 | Two lanes, two blocks either side of center |

The floor is one block below the machine. The dimensions include walls, floor and ceiling. A lamp goes into the first ceiling panel and every fifth metre after that. Check the clearance of your train before sending it through. For an existing tunnel use the **Track Layer** with the same controls and power. It needs a solid track bed and three clear blocks in each lane. It consumes tracks alone with Create.

Keep the route loaded and stay online in the same dimension. Redstone stops the machine at its next cycle. It checks the slice for occupants, nearby fluids, loose roofs, protected blocks, containers, insufficient supplies and storage. It can cut player-built stone. Survey your route first. Check protection mods on a test world before tunnelling near builds.

### Ride and ship

**Explore new chunks** with structures enabled. Each new settlement has a station north of the market. Take the westbound car to the satellite town. Clear the three-metre collapse on the east line and replace the missing track to reach the abandoned factory. With Create installed there is a parallel Create line with native Train Stations. Assemble and schedule full-size trains with Create's controls.

For a local shuttle, place a **Rail Depot** three blocks above a level rail with two air blocks between them. Face the other depot as you place it. Keep the entire path loaded and within 128 blocks. The mod's passenger and freight motorcars use ordinary rails or straight Create track. Their routing and signals are separate from Create's train graph.

* Use the depot to ride. A **Rail Signal** directly under the track shows nearby traffic. Power it to hold cars. A hold or obstruction lasting over ten seconds ends the trip.
* Face a **Rail Switch** along the incoming line below a junction. Leave it unpowered for straight travel or power it for a right turn. On vanilla rails it also sets the curve. Use Create's own junctions for full-size trains.
* Put a **Warehouse** next to each depot at depot height. Feed up to nine stacks by hand, belt or hopper. Sneak-use the depot to dispatch now. Automatic dispatch checks every 600 game ticks, about 30 seconds. Power the depot to pause automatic departures. Received stock stays put until you add new stock or send it manually.
* Cargo stays at its source until arrival. If the source changes, the route fails or the destination fills, the transfer cancels. Keep extraction off the source during transit.
* Use a **Rail Pass** with station staff for timing and depot coordinates. A nearby conductor can board you, a quartermaster dispatches freight, and a construction worker checks the yard. Sneak with the pass to select the eastbound depot at the market. **Journal → Rail atlas** records completed trips, destination coordinates, the timetable and town projects.

### Industry and rebuilding

The Train Conductor, Station Master, Quartermaster, Construction Worker, Industrial Engineer and Railway Guard have trades and jobs. Watch the collapsed line for Tunnel Crawlers and Rail Stalkers. Scrap Golems and the **Iron Colossus** defend the factory.

Use the **Builder's Yard** in a settlement. Clear a level strip three blocks wide and four high for nine blocks ahead. Each stage requires **16 stone bricks, 4 iron ingots and 6 bread**. The warehouse, crusher and smelter stalls bring new residents. Keep a worker nearby after the first stage. Defeat the factory guardian before rebuilding the east district. Development and bread supplies lower emerald prices at the town yard. Repeated purchases can raise them.

The **Crusher** produces two raw metals or shards per supported ore. The **Industrial Smelter** handles up to four raw iron, copper or gold per cycle. Supply coal, charcoal or a powered Crown Drive. Both accept a Gearbox Upgrade. Look for advancements for laying track, arriving by train, building a project and defeating the Iron Colossus.

### Enclosed lifts

On a Lift Panel choose **3x3** or **5x5** for an enclosed passenger cabin with sliding doors. Center the entrance on one station and clear the entire square extending forward from it on every floor. With a **Freight Platform** directly behind each station, **3x3 Load** and **5x5 Load** move up to nine stacks. With Create installed, power a Lift Winch below the departure station for these bulk loads.

Use redstone dust on the panel to cycle speed and a slimeball to cycle acceleration. Arrivals display the floor name and height. For a dedicated **Call Button**, place it one block behind and one up from the station, facing the shaft, in place of the panel at that stop.

## Miner's Field Guide

On your first login to either Long Descent preset, the server gives you a **Miner's Field Guide**. Returning players receive it on the first login after updating to 2.1.0. Each player gets one automatic copy per save. With a full inventory, free a slot and the book arrives within a second at normal tick speed. Death and reconnects do not grant more copies.

Hold the teal book and right-click in the air. The cover shows your current block Y and world floor. Click a teal chapter title to choose a topic. Use **Topics** or **Home** to jump back, or flip pages with the built-in arrows. The guide covers first supplies, settlement jobs, Survey Charts, lift construction, Create power, Nether hazards, boss challenges and the Abyss Vault. Beyond Bedrock includes the reef and Heart upgrade. The original preset explains its floor instead.

Craft a replacement with **one ordinary book and one torch** anywhere in the crafting grid. You can also find it in the Creative tab or use `/give @s descent:field_guide`. No companion book mod is required. Edit the English text in `assets/descent/lang/en_us.json` and regenerate the animated icon with `python3 tools/guide.py`. The `--test-models` option also checks page links, translations and the 14-line layout with Minecraft's text splitter and estimated English glyph widths.

**Recipes** opens the crafting patterns loaded for this mod. Hover a grid number to see its ingredient. Click teal ingredients for their own recipes. **Journal** records the lowest sampled depth, up to 128 biomes and 64 towns with coordinates, plus work goals and four boss victories. It is personal, persists through death and updates when you reopen the book. Revisit previously explored areas to log them.

## Industrial Depths · 2.2.0

![Machinist, Mining Foreman and the three rotating assemblies](docs/industrial-depths.png)

### Cut a 5 × 5 lift shaft

1. Use the **Ore Scanner** to find the closest tagged ore or Descent deposit. It reads loaded terrain within eight blocks horizontally, ten below and six above. Scans recharge in three seconds. For a one-block pilot hole use the **Drill Rig** with coal or charcoal. One fuel item powers twelve cuts. Take the rig down before installing the larger machine.
2. Place the **Vertical Tunnel Borer** at the center of the proposed shaft. Its first cut is directly below it. With Create installed, put a **Crown Drive** directly on top and feed a spinning vertical shaft into it **from above**. Allow 16 stress units per RPM. At 32 RPM it takes about 15 ticks per layer. Without Create the borer accepts coal or charcoal and cuts two layers per fuel item.
3. Right-click the borer with **Shaft Braces** and **Lift Stations**. For the first two landings, load **20 braces and 6 stations**. Four braces occupy the corners every fourth layer. Three north-facing stations go along the south side at layers 4, 20, 36 and every 16 thereafter. Their car lanes run through the center row.
4. Empty both hands, stand outside the cut and sneak-right-click the borer to start or stop. Right-click without sneaking to take a stack and read the status. A hopper or Create funnel can drain the 27 output slots. Feed supplies from outside the cut. The owner must stay online in that dimension. Keep the machine and the surrounding 7 × 7 area loaded.
5. A redstone signal at the machine stops cutting on its next work cycle. The cutter retracts on stopping. Clear the cause, then restart by hand. For a **Crew** lift, place a panel behind the western station at the first landing and face north. Stop the cutter before entering the shaft.

The machine tests a full layer and reserves space for its drops before excavating. It stops for nearby fluids, a falling roof, a living occupant at the head, missing supplies, full storage, unbreakable blocks, containers and unsupported blocks. It uses a diamond pickaxe for block loot and checks player interaction permission and NeoForge break events. It cannot tell a player-built stone wall from natural stone. Survey first, protect the rim and back up valuable worlds. Liquids and loose blocks can still enter a completed shaft. Claim mods and unusual modded blocks need pack-specific testing.

### Workshops and deliveries

Fresh settlements have a **Foundry Workshop**, two **Roller Belts**, a Machinist and a Mining Foreman. You can build a workshop in an existing town. Use it to claim it. Ownership controls direct interactions and contract setup. Hopper and funnel access remains open, so protect the area on shared servers.

* Supply raw iron, copper or gold plus coal or charcoal. Each fuel item processes eight units. A spinning Crown Drive above the workshop can replace fuel. Take results by hand or extract from its item handler.
* Face the receiving inventory as you place a Roller Belt. Feed it by hand, hopper or funnel. It forwards a stack to the next accepting inventory and keeps any remainder. Feed a Freight Dock to send the goods by lift.
* Use a **Waybill** at the receiving workshop first, then at your workshop in another settlement. Supply eight iron ingots to the sending workshop. It earns one emerald and sends six ingots to the receiver. The other two cover shipping. Keep feeding iron to repeat. One parcel can wait per destination, including when its chunk is unloaded. Use a fresh bill twice on the sending workshop to clear its outgoing route.

Machinery uses scheduled work and does not force-load the receiving town. Empty belts, idle furnaces and stopped drills sleep. A backed-up belt or contract retries at a lower frequency.

## Beyond Bedrock

Beyond Bedrock has been removed from the new-world picker. Existing worlds retain the `descent:beyond` preset for compatibility. The ceiling is still Y 319. There are 147 sections per chunk. Existing worlds keep their original floor, including in new chunks. Avoid switching the dimension type of a saved world. The classic `descent:long_descent` preset remains available for compatibility.

Travel to the vault by following the directions below. Stand on its station at Y −1985 and use the red half with an empty hand to continue down to Y −2022. The pale half returns you to the previous stop. A glass tube surrounds the moving car one block north of the stations. You can also mine through the basalt under the lava sea. There is no bedrock divider at −2000.

Follow glowing **Opal Prisms** into the basalt reef. Mine **Echo Opal Ore** with an iron pickaxe or better. A shard grants Resistance II for 30 seconds. Create can mill one ore into two shards. Craft a **Resonant Heart** with the Heart of the Abyss in the middle and one shard on each of its four sides. It adds 45 seconds of Haste II to the Heart's effects and shortens the shared cooldown to 60 seconds. Both hearts work below the Nether boundary in either preset.

The reef extends to an uneven bedrock floor with a solid bottom at Y −2032. The first air block above bedrock varies by column. Portal unlocks, position-aware Nether checks, the original six depth bands and the vanilla build ceiling stay in place. Imported Nether biomes and creatures can reach the bottom. Modded structures keep their clearance above the lava sea.

If a vault was generated with version 1.5.0, its glass may block the car. Explore new chunks with 1.5.1 or 2.0.0 for the corrected shaft. The mod leaves existing buildings intact.

## The Abyss

Use a **Survey Chart** at Y −1850 or below to mark the nearest Abyss Vault. With commands enabled, use `/descent locate descent:abyss_vault`. Look for the blackstone lobby at the marked location, Y −1936. It can be buried. Approach from above with fire protection. Ride the glass lift shaft down through the lava layer to the chamber at Y −1986.

Read the center seal with an empty hand. Count the strokes on the other three stones and sound them in rising order. A low note resets the sequence. Return to the center when all three notes ring. The vault remembers progress in its blocks and awards **one Heart of the Abyss per vault**. Mining a seal destroys it. The decorative Creative version is inert.

Use the Heart anywhere in the underground Nether for 45 seconds of fire resistance and night vision and 15 seconds of resistance. It recharges in 90 seconds. Explore fresh chunks with structures enabled. Rebuild the art and structure data with `python3 tools/abyss.py`.

## The Living Depths

![Lantern Moth, Shale Grazer and Gloam Stalker rendered from the baked meshes](docs/wildlife.png)

Look for **Lantern Blooms** on mossy forest, mushroom and opal cave floors in newly generated chunks. Use a glowing, mature bloom to gather two edible Lumen Pods. It regrows over two stages. Lantern Moths pollinate it faster. Move a bloom to your base for a garden that does not spawn wildlife.

Shale Grazers nibble ripe blooms when injured. Lure one with a pod, then feed it to heal it and collect amethyst once per minute per grazer. Gloam Stalkers follow the herd and will attack players too. Wild blooms check for nearby players, clear space, local wildlife density and the mob-spawning rule before introducing animals. Stalkers require a grazer nearby and stay out of Peaceful.

Regenerate the models, textures and masks with `python3 tools/wildlife.py`.

## Start a world

1. Install NeoForge for Minecraft **1.21.1**. The tested build is **21.1.269** with Java 21.
2. Put `the-long-descent-1.21.1-3.6.0.jar` in the instance's `mods` directory. Use matching companions on the server and all clients. Create is optional.
3. Select [Hadal Depths](#hadal-depths) and use the two checkboxes to choose ocean size and Nether mode. The earlier world types remain available.
4. Bring an iron pickaxe or better. Mine the glowing deposits. With Exploration installed, hold use to consume a shard. Stock up on Rime before leaving the ice.

The preset keeps the normal build ceiling of Y 319. Existing saves retain their original generator. Keep a backup and keep the mod installed for any world using this preset. Tall chunks can increase memory use and generation time. Start with a short render distance and increase it gradually.

**Upgrading from earlier versions** — Stop the game or server, back up your world, and install the core and all four companions on the server and all clients. In a Long Descent world, travel horizontally into unexplored chunks to find the new biomes and structures. Previously generated chunks keep their terrain at every depth.

**Upgrading from 0.12.0 or earlier** — Back up your save. Using a bed at Y −1000 or deeper now causes an explosion, even in an existing base. If your spawn was set there, [set a new spawn](#nether-mechanics) before exploring.

## Creative inventory

Open **The Long Descent** tab with the Verdite Ore icon. It lists the 15 core items plus the items registered by installed companions. With all four and Create, it contains 96 items including 29 spawn eggs.

## Riding the lift

Craft **two Lift Stations** with the following grid. Use iron ingots (I), copper ingots (C), redstone dust (R) and a piston (P).

```
I C I
R P R
I C I
```

1. Place stations as floor blocks in a single vertical line, at least three blocks apart. Face the shaft each time you place one. The red stripe marks the shaft side.
2. Leave a 1 × 1 air shaft immediately beside that stripe from the lowest station's Y through two blocks above the highest station. Leave two air blocks over each station.
3. Stand on a station. With an empty hand, right-click the **pale half to go up** or the **red half to go down**. The nearest matching station is the next stop.

The animated cabin travels through the shaft at up to 12 blocks per second on a standard station at 20 TPS. The rider display shows the current Y and destination. Sneak to return to the departure landing. Keep the shaft clear and guard the edges. The car only carries mounted riders. **An empty car is not a floor you can stand on.**

![Animated lift models shown in passenger, freight and paired configurations](docs/lifts.png)

### Adding a control panel

Keep your original stations. Stand on a station facing the shaft. The block immediately behind you at floor level can be a **Freight Dock**. Put a **Lift Panel** on top of that block, facing you. The panel should be directly behind your feet, with its display pointing toward the shaft.

```text
Side view                         Shaft
[ Lift Panel ]   [ player ]       [ air ]
[ Freight Dock ] [ Lift Station ] [ air ]
                 [ Lift Winch ]   [ air ]
                 [ rotation ↑ ]   [ air ]
```

Every addition in this diagram is optional. Leave two air blocks above the station. To test the controls in Creative, look for **Lift Station**, **Lift Panel**, **Freight Dock** and, with Create installed, **Lift Winch** in The Long Descent tab.

* **Name a stop** by renaming paper at an anvil and using it on the panel. The paper is reusable. Sneak and use an empty hand on the panel to clear its name. Unnamed stops still show their Y coordinate.
* **Ride** by standing on the station, opening the upper display, picking a floor and selecting Ride. The car can pass intermediate floors. The panel lists all matching station heights. A square marks a dock.
* **Call** an empty car from the nearest other stop with the lower button or a rising redstone signal on the panel. To choose its origin, select that floor in the display and press Call. It waits with open doors for 20 seconds. Board using the station or panel. Calling is optional.
* **Pair** requires a second station immediately to the right at each end as you face the shaft. Face all four the same way and clear a 2 × 1 shaft. The first rider chooses Pair from the left station. The second stands on the right station and right-clicks it with an empty hand within five seconds. The car leaves early when both riders are aboard.

* **Crew** works like Pair with three adjacent stations at each end. Start at the leftmost stop. Each friend boards from their own station. Use dye on the departure panel to tint the car.
* **Fast** sends a single rider directly to the selected floor. A normal station reaches 27 blocks per second at 20 TPS. With Create the maximum is 32 blocks per second at sufficient RPM.
* **Cart** carries one unoccupied minecart. Set the cart on the departure station and clear the destination. Ordinary rails can lie on top of both stations. Select Cart from the panel while standing beside the track.
* **Landing Gates** sit in the shaft one block above station level. Face the shaft to place each one. The gate opens for a passing car and closes after the area clears. Power the departure station to brake a car, then cut the signal to resume. A stall longer than ten seconds aborts the trip.

### Moving cargo

Place a Freight Dock behind each station at floor level. Right-click with a stack to load it or with an empty hand to retrieve it. Choose a destination and press **Load**. A rising redstone pulse on a loaded dock under a panel sends to the nearest other dock on that line. Ties favor the upper stop. A comparator reads 15 when the dock contains items. NeoForge item handlers allow automation with hoppers and Create funnels.

The car carries one stack per trip. During travel the source keeps the stack. On arrival the server checks that it still matches and the entire shipment fits before moving it. If a route is blocked or the receiving inventory fills, the lift leaves the source alone. Pause other automation that changes the source stack while shipping. The lift does not force-load chunks.

### Powering a station with Create

Install a **Lift Winch** directly under the departure station and feed its bottom with a vertical Create shaft. Each winch draws 4 stress units per RPM while spinning. Either rotation direction works. At 20 TPS, 64 RPM allows 10 blocks per second and 128 RPM reaches the 20 blocks per second limit. In paired mode the left station drives the car. To power both directions, install a winch at both ends.

An installed winch needs rotation to dispatch. Losing power applies the brake. Restore rotation within ten seconds to resume. A longer outage cancels the trip and returns riders to their starting landing. Removing the winch before the next departure restores standard operation.

### Crafting the upgrades

| Block | Top row | Middle row | Bottom row |
|---|---|---|---|
| Lift Panel | Iron nugget, copper ingot, iron nugget | Glass, redstone lamp, glass | Redstone dust, stone button, redstone dust |
| Freight Dock | Iron ingot, copper ingot, iron ingot | Hopper, barrel, hopper | Iron ingot, redstone dust, iron ingot |
| Lift Winch (Create) | Iron ingot, cogwheel, iron ingot | Copper ingot, andesite casing, copper ingot | Iron ingot, shaft, iron ingot |

## Expedition equipment

Use an iron ingot on either side of a Violet Opal shard, with Bloodstone above and Rime below, to forge two **Deepsteel Ingots**. Deepsteel repairs all three items in an anvil.

| Equipment | Crafting grid, top to bottom | Effect |
|---|---|---|
| Foreman Pick | Ingot, Foreman Seal, ingot across the top. Center a stick in each remaining row. | Netherite mining tier. Breaking suitable blocks below Y −64 grants five seconds of Haste. |
| Descent Boots | Two ingots over two Ghostglass shards, leaving the middle column empty. | Diamond protection. Subtracts eight blocks from effective fall distance. Long shafts are still dangerous. |
| Cinder Blade | Cinder Crown at the top, Sunheart between ingots, blaze rod at the bottom. | Ignites targets for four seconds. |

## Creatures and boss challenges

Version 1.1.0 gives all four creatures original articulated models, pixel textures and glowing details. Try the four spawn eggs in **The Long Descent** creative tab. Minecraft renders the animations directly, with no extra animation library.

![Preview of the four creature models, rendered from the baked meshes](docs/creatures.png)

* **Frost Weavers** stalk the Frozen Abyss and Rime Vaults on eight jointed legs. Watch for the icy fangs to snap as they lunge. Their bite slows you.
* **Ember Wisps** hover in Magma Fissures and the Cinder Sea. Their fins orbit a flickering core, spread during a charge and tilt as the Wisp darts away.

Craft a **Resonance Bell** with a gold ingot in the top center, Violet Opal, Verdite and Violet Opal shards across the middle and a Rime shard below. Place chiseled deepslate with three clear blocks above. Stand back and use a bell on the block outside Peaceful difficulty. Each successful challenge uses a bell. Leave at least 48 blocks between encounters.

* At Y −640 through −999, the **Lost Foreman** swings an iron pickaxe and carries a swaying lantern. He drops a Foreman Seal.
* At Y −1660 and below, the **Cinder King** raises a heated blade as his chest gem flares. A split cape moves behind him. He drops a Cinder Crown.

When a boss raises his weapon and the anvil sounds, get outside the particle ring. The shockwave lands 20 game ticks later. The Foreman slows nearby players. The King ignites them. Both attack more often below half health.

## Underground settlements

Look for **Miner’s Rest** between Y −132 and −451. Two taiga villagers share a copper-roofed workshop with beds, tools and a supply chest. Deeper down, a **Lost Depot** has broken walls, old rails and abandoned mineshaft loot at Y −565 to −863. Both use registered structure sets, require structure generation and appear in fresh chunks. With command permission, use `/descent locate descent:miners_rest` or `/descent locate descent:lost_depot` for coordinates.

### Underground Civilizations

In 1.3.0 and later, look in fresh chunks with structure generation enabled. The lantern on each street corner bears the town's crest. Four trading pavilions surround a monument. The north side has a rail siding and the south has a lift to a viewing gallery. Create adds a second line of track. Bring your own rolling stock.

![Models of six inhabitants, three hostile factions and the Iron Sovereign](docs/civilizations.png)

| Settlement | Approximate district | Landmark | Command ID |
|---|---|---|---|
| Miner’s Outpost | −100 to −350 | Timber winch | `miners_outpost` |
| Crystal Haven | −350 to −600 | Amethyst spires | `crystal_haven` |
| Ironforge City | −600 to −800 | Smelter chimneys and lower arena | `ironforge_city` |
| Frosthold | −800 to −950 | Ice towers and battlements | `frosthold` |
| Ember Citadel | −1100 to −1500 | Red brick and basalt court | `ember_citadel` |
| Forgotten Capital | −1700 to −1950 | Crumbled copper roofs | `forgotten_capital` |

Use `/descent locate descent:ironforge_city` with command permission. Substitute any ID in the table. The coordinates identify the center monument. Approach a few blocks to one side. Structure set files in `data/descent/worldgen/structure_set` control spacing and separation.

**Trading** — Right-click a resident. Each has four starting offers and two unlocks at 5 and 12 local trust. Each trade earns one trust. Close and reopen the shop to see new offers. The town shares your reputation across professions. Other players have their own scores. Stock is per merchant, saved with the entity and replenished on the next shop visit after 24,000 game ticks.

**Jobs** — Sneak and interact empty-handed for a request, then repeat holding the requested stack. A supply contract pays three emeralds and four trust once per in-game day per profession. Sneaking at the guard starts the defense event immediately.

| Resident | Specialty | Job |
|---|---|---|
| Miner | Lighting, tools, copper and TNT | 8 raw iron |
| Engineer | Lift components and optional Create parts | Spend one Deepsteel Ingot to restore the east workshop for six emeralds and seven trust |
| Blacksmith | Weapons, armor, anvils and Deepsteel | 12 copper ingots. Alternatively, sneak with damaged Deepsteel gear and two emeralds in one stack for a repair |
| Cartographer | Compasses and Survey Charts | 16 paper |
| Settlement Guard | Arrows, shields and rations | Defeat the attackers and stay within 48 blocks of the guard to earn eight trust and two Machine Plates |
| Deep Merchant | Nether materials and rare shards | 4 Rime shards |
| Machinist | Belts, gates, waybills, workshops and pilot rigs | 16 redstone dust |
| Mining Foreman | Braces, stations, scanners, Machine Plates and borers | 16 coal |

Use a **Survey Chart** to make a marked map to the next district by depth. Sneak when using it to choose the preceding district. The map name includes the destination's X, Y and Z. The chart stays in your hand if no location is found.

**Factories** — With Create installed, the four upper districts have a working west mill and a damaged east mill. Feed a Long Descent ore block into the top barrel. A waterwheel drives the shaft and millstone. A funnel and hopper move both shards into the lower barrel. Restoring the second mill replaces its broken shaft and furnace. Without Create or below the Nether boundary, restoration opens a smithing station instead. Resident navigation and targeting slow down when nobody is within 64 blocks.

**Defense and boss** — The Hollowed weaken you, Ironbound Raiders strike with hammers, and the Ashen Legion sets targets alight. Help the guards protect the trading streets. Bring armor to Ironforge City's lower lift stop. The Iron Sovereign sheds three visible plates and its steam attacks accelerate at 180 and 90 health. Move out of the cloud ring before the blast. Use a Sovereign Core, a Machine Plate and a stick on a diagonal to craft a Drill Lance. A core surrounded by seven plates with the top center open makes the Sovereign Plate chestpiece.

## The Deep Wilderness

In fresh chunks, tall chambers and chimneys connect the upper layers. Follow the clay riverbeds near Y −510 for pools and waterfalls. Blackstone basins hold magma near the Nether. Existing saves keep their generated terrain, which can leave seams where new terrain begins.

| Additional biome | Approximate Y range |
|---|---|
| Fungal Depths | −100 to −400 |
| Crystal Caverns | −250 to −600 |
| Subterranean Lakes | −300 to −700 |
| Forgotten Forest | −450 to −800 |
| Frozen Abyss | −600 to −900 |
| Magma Fissures | −800 to −999 |

Edit `config/long-descent-caves.json` with the server stopped. By default 58% of eligible regions draw from the weighted `entries` at that height. Other regions retain the original three cave layers. The six built-in entries illustrate depth and weight settings. Biomes sample four-block cells between −992 and −72. Transitions blend near the edges. Built-in biomes use fixed geology. External entries can set a solid `floor`. Set `autoDiscover` to false or list unwanted IDs in `exclude` to control modded imports from `#c:is_cave`, `#c:is_underground`, `#forge:is_cave` and `#descent:caves`.

The structure and feature settings below also accept cave ranges. Set both minY and maxY, e.g. −940 and −120. Cave-only mod structures with a placement set and compatible cave biomes are eligible automatically. Use `#descent:cave_structures` to opt in structures with a shared biome list. Cave-only mod features and `#descent:cave_features` use the same bounded placement system. Features shared with surface biomes keep native placement. A mod with its own height logic or direct world writes may need an integration.

## Client and server performance

The rendering and server optimizations are part of the core. They work independently of the four companions.

### Ocean and distant terrain

Open **Mods → The Long Descent → Config** or bind **Open Long Descent view settings**. The two ocean sliders control underwater tint and the sky blocker. Select **Distant Horizons** to stage DH preferences. Choose Done on both screens.

3.6.0 removes the custom section window, extended fog and projection distance, lift-specific view changes, full-depth pit meshes and vertical distance sliders. Minecraft, Sodium and DH control visibility. Their normal clipping and fog limits apply even in open shafts. The previous section budget, vertical range, shaft and adaptive depth entries are obsolete. NeoForge may remove them when updating the client configuration. Keep a backup if you plan to downgrade.

The release includes an optional adapter for **Distant Horizons 3.5.0 on NeoForge 1.21.1**. DH remains optional. Other versions may expose different hooks. The adapter uses temporary overrides while a Long Descent Overworld is active. It leaves the renderer distance, simulation distance, chunk tickets and server settings alone.

| Profile | Detailed generation radius | Other preferences |
|---|---:|---|
| Maximum FPS | Surface only | Low horizontal detail, flat colors and no biome blending |
| Balanced | 25% | Current horizontal detail, flat colors and up to 1 step of biome blending |
| Quality | 50% | High horizontal detail and the user’s texture settings |
| Cinematic | 100% | Extreme horizontal detail and the user’s texture settings |

- **Detail radius** applies to DH’s second generation pass in single-player with Surface then chunks. At 256 chunks, 25% requests a 64-chunk detail radius. The horizon stays at 256. A lower existing cap takes priority. Zero requests surface generation alone, so distant trees and structures can be missing until you approach. Disabled generation, chunks-only plans and remote servers keep their own policy.
- **Adaptive work** lowers the DH thread runtime allowance when FPS falls well below the target, local server ticks exceed 43 ms or movement exceeds three blocks per tick. It allows a recovery period before restoring the profile allowance. The target is a hint, not an FPS cap. **Statistics** shows FPS, local tick time, the last render decision and the active generation policy.
- **Cave culling** samples skylight and 50 sight lines in loaded chunks before skipping distant passes. The check is conservative around openings, but small windows can escape sampling. Disable it if distant terrain disappears. **Ocean culling** can skip the distant pass when submerged deeper than the mask setting or looking nearly straight down over deep open water. Spectator mode bypasses these skips.
- **Simplify textures** allows flat colors in the two lighter profiles. The optional rough surface hook estimates ridges, islands and shallow water using shared terrain fields. Deep seabeds are simplified in DH’s rough pass. Full world generation and existing chunks retain their real depth. Rough generation is approximate, particularly near structures and cliff edges.
- **Enable integration** controls the optional client adapter. Leaving the world releases its temporary settings. The regeneration cap and rough-height hooks target the DH 3.5 implementation. If unavailable, DH keeps its native behavior for those features.

### Lighting while traveling

Each chunk has 145 sections in the original preset and 147 in Beyond Bedrock, Hadal Depths and Large Oceans. Even a trip through familiar terrain loads and unloads chunks. When lighting changes, Minecraft normally copies an index of every loaded light section for readers. Version 0.11.0 copies a smaller index of chunk columns and replaces only the columns that changed. Earlier snapshots remain readable. This applies to block light and skylight in the Long Descent Overworld on the client and server. It works independently of the terrain renderer.

A headless test with Create 6.0.10 changed one full column in a 25 × 25 area with 90,625 sections. It timed publication of the block light snapshot after the edits. The test used 40 warm-ups and 160 measurements per setting.

| Per publication | Original | Updated |
|---|---:|---:|
| Average bytes allocated on the publishing thread | 1,573,072 | 13,328 |
| Median time | 0.2064 ms | 0.1072 ms |
| 95th percentile time | 0.3218 ms | 0.1223 ms |

A second comparison while other tests were running produced the same allocation counts. Median times were closer at 0.2208 ms with the original copies and 0.2182 ms with the update. The repeatable improvement was lower allocation.

These measurements cover one operation. Use the same in-game route to check frame times and garbage collection pauses for your pack. The mod leaves other mods' worker counts and view distances unchanged.

### Other optimizations from 0.10.0

* **Client** — The standard terrain renderer can copy up to 147 sections per chunk for mesh rebuilds. The mod reuses unchanged block data across rebuilds. Changes to blocks, palette sizes and packet data invalidate the corresponding copy. In-flight render jobs can finish with their original snapshots. Block entities are read fresh. Renderers that replace this path may bypass the optimization.
* **Server** — After Minecraft's four-entry cache misses, repeated full-chunk requests in the same tick can use the current loaded chunk. A table remembers up to 256 coordinates per level and clears with Minecraft's cache. It retains no chunks or machines. The spawn handler also skips extra biome lookups for mob categories with no imported rules. Simulation distance, machine tick frequency and Create's kinetic calculations stay unchanged.

### Create benchmark for 0.10.0

| Work measured | Off | On |
|---|---:|---:|
| Nine render snapshots | 0.302 ms | 0.031 ms |
| Bytes allocated for those snapshots | 2,782,840 | 9,080 |
| 6,144 block entity reads across 16 chunks | 0.567 ms | 0.476 ms |
| Stress calculations for 24 Create networks | 0.259 ms | 0.215 ms |
| Overworld tick with the machines running | 0.244 ms | 0.260 ms |

Results use the median of three run medians per setting with Minecraft 1.21.1, NeoForge 21.1.269 and Create 6.0.10 on Java 21. The off runs disable both new caches in the same build. Timings are workload-specific. The stress and lookup tests are timed separately from the Overworld tick.

The headless client test ran Minecraft's mapped `RenderChunk` constructor on a 3×3 group of chunks with one block changing between rebuilds. Each run used 40 warm-ups and 160 measurements. Allocation counts are averages per group on the calling thread. These numbers measure CPU snapshot preparation. GPU drawing, shader costs, Flywheel rendering and live FPS were outside the test.

The server test powered 24 lines of 124 shafts each across 16 forced chunks. It verified rotation at 192 positions and checked removal and replacement. It measured 200 Overworld ticks after 100 warm-ups with no connected players. A small difference in this test cannot establish a general TPS improvement on a live server.

A separate dedicated-server check ran 1,000 additional warm-up ticks and 5,000 consecutive Overworld ticks per setting, without extra reads between ticks. With caching off and on respectively, median tick times were 0.146 and 0.144 ms, and 95th percentile times were 0.179 and 0.164 ms. All sampled shafts remained powered. Overall tick times were close across settings.

### Measuring your own world

Set a JVM argument in the launcher or server startup script and restart. For single-player, the game JVM runs both sides.

| JVM argument | Effect |
|---|---|
| `-Ddescent.performanceLog=true` | Log average FPS, mean and worst frame times on the client, and observed tick rate, mean and worst tick time on the server, every ten seconds. Includes counts at or above 50 ms and 100 ms. The first count includes the second. Disabled by default. |
| `-Ddescent.lightSnapshots=false` | Use the original lighting copies for comparison or troubleshooting. |
| `-Ddescent.renderSnapshots=0` | Disable client reuse. The default limit is 4,096 section snapshots. Lower the limit if memory is tight. |
| `-Ddescent.repeatLookups=false` | Disable repeated chunk lookup optimization on the server. |

Look for **Long Descent client** and **Long Descent server** in `logs/latest.log`. Let the world settle, then run the same factory and follow the same route for a minute with one optimization toggled per comparison. Keep the render distance and FPS cap fixed. Menus, pauses and loading screens can affect readings. Logging is local.

## World generation performance

Version 0.19.0 skips the interior of fully open four-block cells and batches runs of identical stone. In a single pair of 96-chunk headless runs, median terrain time went from 5.280 ms in 0.18.0 to 4.079 ms in 0.19.0. Combined terrain and biome time went from 7.359 to 6.643 ms. Both runs produced the same block, biome and ticking-state fingerprint (`307cf74404cc2456`). These local test timings vary with system load and do not measure FPS.

Version 0.9.0 speeds up newly generated chunks. No extra library or companion mod is required. Existing chunks keep their terrain. The generator reuses climate and cave calculations, prepares feature placement settings once per world and writes the initial stone layers in batches. Uniform solid sections can use a single block state.

**Median time per chunk for biome assignment and deep terrain** on one Linux machine with Java 21, NeoForge 21.1.269, a six-processor JVM limit and a 4 GB heap limit.

| Test | 0.8.0 | 0.9.0 | Less time | Output fingerprint |
|---|---:|---:|---:|---|
| The Long Descent only | 14.718 ms | 7.270 ms | 50.6% | `e1462acbf9a9ac7e` |
| With the combined mod pack | 16.157 ms | 7.637 ms | 52.7% | `77630907f9d589ec` |

Each run used seed 0, 32 warm-up chunks and 96 measured chunks. Both versions used the same benchmark code and coordinates. The fingerprint covers every block state and biome in those chunks plus section occupancy and ticking flags. A separate test serialized and reloaded a generated chunk with Minecraft's chunk serializer and checked all 145 sections. In the full integration tests, ore counts matched across builds, while air-block counts varied slightly after decoration. The fingerprints compare the two measured stages only.

The benchmark times Minecraft's biome assignment and The Long Descent's terrain and ore pass. It excludes noise cache setup, vanilla surface terrain, structure generation, decoration, lighting, networking, rendering and disk writes. Results vary by hardware and mod pack. This test does not measure client FPS or overall server tick time.

**Compatibility** — Batch writes apply only to untouched vanilla sections above the bottom lava layer. Sections that already contain blocks, use a custom implementation or need a larger palette use ordinary Minecraft writes. If another mod retains references to empty sections during generation, add `-Ddescent.batchSections=false` to the server JVM arguments, or the game JVM arguments in single-player, and restart. This keeps the climate, cave and feature optimizations. With batching disabled, the standalone benchmark produced the same fingerprint.

To reproduce the timing on Linux after following [Build and test](#build-and-test), run the following command. Use the same `--mod` and `--create` options as the integration tests to measure your own pack.

```bash
python3 build.py build/deps/libraries --benchmark
```

## Nether mechanics

The Long Descent uses the block's position to decide which rules apply. A player standing at Y −999 can trigger an explosion by using a bed one block below. This applies in every biome, including imported ones, in new and existing chunks.

| Action | Y −999 and above | Y −1000 through the world floor |
|---|---|---|
| Use a bed | Normal sleep and spawn rules | Bed explodes. Old bed spawns here are invalid. |
| Use a charged respawn anchor to set spawn | Anchor explodes | Sets spawn. A successful respawn uses one charge. |
| Pour water into open space | Water flows | New water evaporates. Water flowing down from above stops at the boundary. |
| Break or melt regular ice | Can leave water | Leaves no water |
| Place a wet sponge | Stays wet | Dries immediately |
| Let lava spread on a flat floor | Up to 3 blocks, 30 ticks base delay | Up to 7 blocks, 10 ticks base delay |
| Read a clock or ordinary compass | Normal time and spawn direction | Both spin. Lodestone and recovery compasses keep their usual targets. |

To move your spawn underground, leave clear space around a respawn anchor at Y −1000 or deeper, charge it with glowstone, then use it with an empty hand. Alternatively, set a bed spawn at Y −999 or higher. Check the block height before using either.

Create open pipes and hose pulleys use the height of the outlet. NeoForge water placement checks also use the destination. The update leaves stored water in tanks, cauldrons and inventories alone. It does not scan older chunks to remove water or rewrite waterlogged blocks. Fire can burn indefinitely on blocks tagged `#minecraft:infiniburn_nether`.

The camera controls Nether fog and ambient brightness. Climbing back above the boundary restores the normal view. Crimson Rift, Soul Catacombs and Cinder Sea use Minecraft's existing Nether music events alongside their ambient sounds. Minecraft schedules the music, so a change can take time.

## Nether compatibility

Standard Minecraft location predicates see the Nether boundary through the world floor as `minecraft:the_nether`. Blocks above the boundary count as `minecraft:overworld`. This applies to existing chunks, even in imported biomes without Nether tags.

* Advancement conditions, loot tables and data packs using location predicates work automatically. An Overworld-only location condition stops matching underground in this range. Other conditions, including explicit height limits, still apply.
* Crossing the boundary in either direction triggers the corresponding `minecraft:changed_dimension` advancement criteria once per crossing. The check runs per living, non-spectating player on server ticks. Joining underground does not simulate travel.
* Crimson Rift, Soul Catacombs and Cinder Sea join `#minecraft:is_nether` and, through NeoForge, `#c:is_nether`. Biome checks follow Minecraft's irregular biome edges. Imported biomes retain the tags their authors assigned.
* Nether Depths Upgrade 3.3 selects fishing loot at the bobber's position. Repurposed Structures 7.5.22 chooses its structure fire block tag at the feature's origin. Both integrations are optional.

Pack authors can use this condition in a loot table or as a predicate in `data/<namespace>/predicate/in_nether.json`.

```json
{
  "condition": "minecraft:location_check",
  "predicate": { "dimension": "minecraft:the_nether" }
}
```

Java integrations can call `descent.api.NetherRegion.isNether(level, pos)` with a level or world generation region. It also recognizes the original Nether. For server-side checks, `NetherRegion.dimensionAt(serverLevel, blockY)` returns the local gameplay key. Use `NetherRegion.underground(level, pos)` to target just the underground region in a live level. For local rules such as `ultraWarm()`, use `NetherRegion.mechanicsAt(level, pos)`. Use the actual level for build heights, storage, networking, coordinates and teleportation.

**Limits** — The continuous Overworld has one physical dimension ID. Mods reading only `level.dimension()` or the dimension type still see the Overworld and may need their own integration. Commands such as `/execute in minecraft:the_nether` still select the separate Nether. Crossing the boundary does not send a world change packet or NeoForge travel event.

## Field guide

Ores are part of the core. Eating shards for the listed effects requires Exploration.

| Depth | Custom biome | Ore and shard effect | Custom biome spawns |
|---|---|---|---|
| −65 to −319 | Moss Hollows | Verdite · Night Vision, 120 s | Spider, zombie, bogged |
| −320 to −639 | Opal Galleries | Violet Opal · Haste II, 75 s | Cave spider, skeleton, enderman |
| −640 to −999 | Rime Vaults | Rime · Fire Resistance, 90 s | Skeleton, silverfish, enderman |
| −1000 to −1319 | Crimson Rift | Bloodstone · Strength, 45 s | Piglin, hoglin, zombified piglin |
| −1320 to −1659 | Soul Catacombs | Ghostglass · Resistance, 45 s | Wither skeleton, skeleton, ghast |
| −1660 to −2000 | Cinder Sea | Sunheart · Regeneration II, 12 s | Magma cube, blaze, wither skeleton |

The table lists intended layer boundaries and spawn pools. Minecraft blends biome edges by a few blocks and applies each creature's spawn conditions. With Creatures installed, naturally spawning monsters gain health as depth increases. One in eight rolls a larger, faster named variant. Look near Y −1110 for nether-brick outposts with blaze spawners and nether wart. Ancient debris appears near the bottom, and deep cavities fill with lava below Y −1951.

## Exploring the underground Nether

In new chunks, winding vaults open around Y −1178, −1486 and −1836. Watch for crimson tendrils ending in shroomlights, rib cages made from bone blocks in the middle layer and basalt stalactites tipped with magma over the lowest caverns. Lava fills the deep basins from Y −1952 down. The higher edges and ledges stay passable in places.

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

## Modded Nether structures

Install the structure mods and their dependencies on both clients and the server, enable **Generate Structures**, and open a Long Descent world. Search the server log for **Long Descent underground structures** to see the accepted IDs. With cheats enabled, type `/descent locate ` and press Tab for suggestions. These examples require the corresponding mod.

```mcfunction
/descent locate nova_structures:hamlet
/descent locate repurposed_structures:mineshaft_nether
```

The command gives X, Y and Z for the first piece of a nearby structure. Rare structures and mods with custom placement algorithms can fall outside the search.

The loader checks registered structure sets at startup. By default it selects third-party structures whose allowed biomes all belong to the Nether, along with entries marked by a Nether structure tag. A structure needs at least one matching biome in the underground Nether. Structure names alone never qualify it. Pack authors can add IDs to `data/descent/tags/worldgen/structure/nether_structures.json` in a data pack.

The original mod still chooses horizontal placement, weights and layout. The Long Descent looks for a compatible biome at the same horizontal location and fits the complete structure between **Y −1900 and −1050** by default. It opens space around the pieces and adds a shallow shelf under exposed floors. A site can be skipped if the structure does not fit or the generator rejects the location. Structures from separate sets can overlap.

### Configuring structure imports

Edit `config/long-descent-structures.json` after first opening a Long Descent world. Restart the server or reopen the save and explore new chunks. The following example excludes a port, limits a hamlet to the upper Nether and leaves the surrounding rock intact for one type of mineshaft.

```json
{
  "autoDiscover": true,
  "exclude": ["nova_structures:nether_port"],
  "extra": [
    {
      "structure": "nova_structures:hamlet",
      "minY": -1320,
      "maxY": -1050,
      "chancePercent": 60
    },
    {
      "structure": "repurposed_structures:mineshaft_nether",
      "carve": false
    }
  ]
}
```

* Set `autoDiscover` to false for explicit imports only. Each `extra` entry requires a registered structure ID. The last entry for each ID wins. Exclusions remove the import rule and leave the original generator in control. The mod's vanilla fortress and bastion handling is separate.
* `minY` and `maxY` constrain the whole bounding box. Use inclusive values between −1951 and −1001 for the Nether or between −999 and −76 for caves. `chancePercent` is an extra roll at each placement attempt, from 0 to 100, default 100. `carve` defaults to true.
* A manual entry or structure tag can select a structure shared across dimensions. Doing so redirects its placement in this preset to eligible deep biomes. Use care with structures that should also appear on the surface.
* The loader works with Minecraft's standard structure generation path. Custom generators that require the Nether dimension, fixed heights, a lava ocean or their own placement system may skip sites or produce unexpected terrain. Features and standalone template files without a structure set are outside this system.

## Unlock the portals

* Build and light an obsidian frame as usual. Travel stays locked for each player until their feet reach block Y −1000 or deeper in this Overworld. Spectators do not qualify. Creative mode and command teleports count.
* Reaching that depth awards **We Need to Go Deeper**, the Nether advancement root, and **The Long Descent**. Each player earns access separately.
* Enter unmounted. A portal above the threshold leads down. A portal below it leads up. Both exits stay in the same dimension at matching horizontal coordinates, without 8:1 scaling.
* The game checks the column at the lower left of the portal for an existing lit frame on the opposite side, preferring the highest match. Otherwise it looks for clear space for a new frame and platform. If no exit fits, move your frame or build a matching one manually. Avoid frames spanning Y −1000.

### Portal compatibility

All underground Nether biomes use the mod’s cave terrain and [local Nether mechanics](#nether-mechanics). The original Nether dimension stays registered for compatibility. The mod reroutes vanilla obsidian portals in this preset. Other mods' teleporters, commands and dimension checks may still reference the separate Nether. A mod that replaces the world preset or rewrites portal handling may conflict.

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
* Only `biome` is required. Defaults are Y −2032 through −1000, weight 1 and a netherrack floor. Weights range from 1 to 1000. Minecraft samples biomes in four-block cells and blends the edges. A thin buffer near Y −1000 keeps imported biomes below the portal threshold.
* Use a solid, opaque floor block without gravity, fluid or a block entity. Missing IDs, invalid ranges, unsupported floors and conflicting feature orders are logged and skipped. Back up the world before changing the list of installed mods.

Imported biomes keep their registered IDs, spawn lists, effects and compatible features. The Long Descent supplies the cave shape and floor. A mod's separate Nether surface rules, features tied to fixed heights or checks for the Nether dimension may behave differently or be absent. Use `floor` to supply a block required by local plants, or `exclude` to skip an incompatible biome. The loader leaves each biome's structure tags intact.

## Modded Nether mobs

Install your mob mods and their dependencies, then open a Long Descent world. With default settings, the server reads the biome spawn lists after NeoForge has applied biome modifiers. Look for **Long Descent Nether mobs** in the log to see which IDs it added or changed and which were already registered. This works in previously generated chunks, too.

Vanilla and imported Nether biomes keep their own spawn lists. Mobs unique to an imported biome stay in that habitat. The loader also carries modded mobs from these vanilla biomes into the three custom ones, starting at Y −1000.

| Custom biome | Inherits modded spawns from |
|---|---|
| Crimson Rift | Crimson Forest and Warped Forest |
| Soul Catacombs | Soul Sand Valley |
| Cinder Sea | Basalt Deltas and Nether Wastes |

The loader keeps the original spawn category, weight and group size. A mob already present in the target biome keeps its entry. When two source biomes supply the same mob, the higher weight wins. Hostile mobs that spawn naturally receive the usual depth bonuses.

Minecraft and the mob mod still control light, floor, fluid, difficulty, population caps and other spawn checks. For example, a fish may still require lava. A mod that checks specifically for the separate Nether dimension or uses its own spawning system may require further integration. The loader leaves structure-specific spawn lists, spawners, spawn eggs and summons alone.

### Configuring mob spawns

Edit `config/long-descent-mobs.json` on the server or in your single-player instance. Restart the server or reopen the world. Changes apply to future natural spawn attempts. Existing mobs stay in place.

The following Enderman Overhaul example excludes one variant and limits another to Crimson Rift and Crimson Forest within the first Nether layer.

```json
{
  "autoDiscover": true,
  "exclude": ["endermanoverhaul:warped_forest_enderman"],
  "extra": [
    {
      "entity": "endermanoverhaul:crimson_forest_enderman",
      "biomes": ["descent:crimson_rift", "minecraft:crimson_forest"],
      "minY": -1319,
      "maxY": -1000,
      "weight": 4,
      "minCount": 1,
      "maxCount": 2
    }
  ]
}
```

* Use `extra` to add a registered mob by entity ID or replace its ordinary underground Nether spawn entries. Only `entity` is required. Omit `biomes` or use an empty list for all active Nether biomes. Entries can also be biome tags such as `#minecraft:is_nether`.
* Heights are inclusive and default to −2032 through −1000. Weight ranges from 1 to 1000 and defaults to 5. It controls relative odds within a spawn category. Group bounds range from 1 to 32 and default to 1 through 2.
* The last valid rule per entity ID wins. `exclude` takes priority and removes that ID from ordinary underground Nether spawn lists, including native entries. Set `autoDiscover` to false to disable automatic additions. Other mods' existing registrations remain unless explicitly overridden or excluded.
* Unavailable IDs, invalid ranges, miscellaneous entities, the Wither, the Ender Dragon and entities tagged `c:bosses` are skipped for additions. Keep boss encounters under the original mod's control.

Pack authors can tag a modded mob that lacks a Nether biome spawn entry in `data/descent/tags/entity_type/nether_mobs.json`. With discovery enabled it gets weight 5 and group size 1–2 across the underground Nether. The loader also recognizes `c:nether_mobs` and `is_nether` entity tags in the `minecraft`, `c`, `forge` and `neoforge` namespaces.

## Modded Nether vegetation and other features

Install your world generation mods and their dependencies, then open a Long Descent world. The server log entry **Long Descent underground features** lists the placed feature IDs selected for underground generation. This includes compatible vegetation, crystals, springs, lakes and other decorations. The changes apply to newly generated chunks. Travel horizontally into unexplored terrain when upgrading an existing save.

The loader reads the active underground biomes after NeoForge applies biome modifiers. Features retain their source biomes, and the three custom biomes also inherit decorations from the same [vanilla biomes used for mobs](#modded-nether-mobs). For example, Crimson Rift can receive modded plants from both Nether forests. A feature unique to a modded biome stays there by default.

The loader schedules each managed feature once per chunk after regular decoration. Each feature may make multiple attempts. It uses the installed mod's configured feature, adapts vertical placement to the deep caves and checks the destination biome. The final shape and survival requirements still belong to the installed mod. Plants that need a specific substrate may also need a [biome floor override](#changing-the-mix).

### Configuring feature placement

Edit `config/long-descent-features.json` on the server or in the single-player instance. Reopen the save or restart the server. The example below limits rose quartz to Crystalline Chasm and directs one Nether Depths Upgrade seagrass feature to submerged lava floors.

```json
{
  "autoDiscover": true,
  "maxAttemptsPerFeature": 64,
  "exclude": ["biomesoplenty:blood_lake"],
  "extra": [
    {
      "feature": "biomesoplenty:large_rose_quartz",
      "biomes": ["biomesoplenty:crystalline_chasm"],
      "placement": "floor",
      "minY": -1850,
      "maxY": -1200,
      "attempts": 12
    },
    {
      "feature": "netherdepthsupgrade:crimson_seagrass_short_feature_placed",
      "placement": "lava",
      "attempts": 24
    }
  ]
}
```

| Placement | Starting position |
|---|---|
| `auto` | Samples cave surfaces and open volume. Low Nether height rolls from Y 0 through 39 favor submerged lava floors. |
| `floor` | Air immediately above solid ground |
| `ceiling` | Air immediately below a solid ceiling |
| `lava` | Lava above a solid floor at Y −1952 or deeper |
| `buried` | Solid material, excluding bedrock |
| `random` | Any position in the selected depth range |

* Supply a registered **placed feature ID** in `feature`. Other fields are optional. Omit `biomes` to retain default targets, or supply biome IDs and tags such as `#minecraft:is_nether`. Entries without an active source biome default to all underground Nether biomes.
* Nether limits default to −2026 through −1001. For caves, use −999 through −68. They apply to starting positions and normal block writes through Minecraft's world generation region. Leave room around tall trees and large formations to avoid clipping.
* `attempts` defaults to −1 for automatic counts. A positive value overrides standard count modifiers. The per-feature cap defaults to 64 and can be set from 1 to 256. Automatic every-layer placement uses 16 samples. Rarity, available space and the feature's own checks can reduce actual placements.
* Set `autoDiscover` to false to manage only explicit IDs. The last entry for an ID wins. `exclude` leaves placement to the original mod. Use `attempts: 0` in a rule to suppress a supported feature in this preset. Exclusions take priority.
* Pack authors can add placed feature IDs to `data/descent/tags/worldgen/placed_feature/nether_features.json`. The loader also recognizes `c:nether_features` and `is_nether` placed feature tags in the `minecraft`, `c`, `forge` and `neoforge` namespaces.

Vanilla placement, shared surface features, recognized ore generators, fixed-position features and carving-mask placements keep their existing behavior. Carvers, biome surface rules and standalone templates use different systems. Features with custom dimension checks, direct chunk writes or special generation order requirements may need individual support.

## Ore compatibility

The server reads `config/long-descent-ores.json` when loading tags and on `/reload`. Changes affect newly generated chunks. Automatic detection collects other mods' blocks in `c:ores`, `c:ores/*`, `forge:ores`, and `forge:ores/*`. The log entry **Long Descent ore pools** lists the resolved blocks.

* Standard ores roll between Y −999 and −65. The netherrack host tag or a block path starting with `nether_` or `netherrack_` selects the Y −2026 to −1000 pool.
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

Use inclusive heights from −2026 to −65. Attempts range from 0 to 256 and size from 1 to 32. Set `autoDiscover` to false for explicit entries only. The initial configuration has empty `exclude` and `extra` lists.

Custom ore and feature placements start at least six blocks above the world floor. The classic preset clamps lower bounds to Y −1994. A range wholly below the allowed region is skipped.

## Build and test

Use a JDK with Java 21 support, Python 3.10+, and the [NeoForge 21.1.269 installer](https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.269/neoforge-21.1.269-installer.jar). Install server files into a clean directory to provide the mapped libraries. For the creature renderers, also install the matching NeoForge client and point `DESCENT_CLIENT` or `--client` at its mapped client JAR. The build can find the JAR automatically if it is in the same libraries directory. Compiling the optional winch also requires the local Create 6.0.10 distribution with its nested dependencies. Pass it with `--create-api` or set `DESCENT_CREATE`. Use `--create` to also load Create in the integration tests. Only the mod's classes and resources go into the output JAR.

```sh
java -jar neoforge-21.1.269-installer.jar --installServer build/deps
export DESCENT_DH="/path/to/DistantHorizons-3.5.0-1.21.1-fabric-neoforge.jar"
export DESCENT_CREATE="/path/to/create-1.21.1-6.0.10.jar"
export DESCENT_CLIENT="/path/to/launcher/libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar"
python3 build.py build/deps/libraries --test-models
```

The five JARs are under `build/`. Set `DESCENT_DH` or use `--dh-api` to compile the DH client adapter and run its headless API checks with `--test-models`. Without the JAR the build omits this adapter. Minecraft does not require DH to load the release. Use `--core-only` to compile the terrain JAR without Create. The full build compiles each companion against core and its own dependencies. The shared asset source stays under `src/main/resources` for the model generators. `modules.py` partitions it by owner, generates conditional recipes and checks asset references. Only the three animated companions compile the shared rig code.

```sh
python3 build.py build/deps/libraries --core-only
python3 build.py build/deps/libraries --test --modules
python3 build.py build/deps/libraries --test --modules industry inhabitants
python3 build.py build/deps/libraries --upgrade-from /path/to/the-long-descent-1.21.1-2.3.4.jar --create /path/to/create.jar --beyond
```

`--modules` selects which companions are installed in the temporary test instance. An empty list tests core alone. Omitting the flag runs the full suite. The upgrade test writes synthetic 2.3.4 data and reads it in a separate process using the new build. Use `--reuse` only after a fresh full build.

The `--test-models` option checks the world type picker and uses ICU4J from the launcher libraries for the headless widget test. It also bakes the lift, spindle, three rotating machine parts, five railway and cabin models and 29 creature meshes, checks shaft clearance and samples motion without a display. To edit the creatures, change `tools/creatures.py` and run `python3 tools/creatures.py` to regenerate the checked-in JSON rigs and PNG atlases. Regenerate the lift art with `python3 tools/lifts.py` and the settlement art with `python3 tools/market.py`. Run `python3 tools/industry.py` for the industrial art and recipes, then `python3 tools/rail.py` for the railway assets, recipes and guide entries. The animations live in `descent/client/Rig.java` and `descent/client/CabinRenderer.java`.

Run the optional integration tests on Linux with Java 21. Use `--terrain-test massive`, `--terrain-test deep`, `--terrain-test vanilla` and `--terrain-test legacy` to verify saved options, generator compatibility and height rules. Use `--test --hadal` for the trench, chunk serialization, structure and Nether boundary tests. Use `--test --vanilla-nether` to check the separate dimension and immediate portal access. Use `--test --large-oceans` with or without `--vanilla-nether` to check the wide seas, island, mountain, iceberg and seabed structures. For a five-seed comparison of predicted ocean depths, run `--ocean-survey` and then `--ocean-survey --large-oceans`. Use `--test --beyond` for Beyond Bedrock. The default is the original preset. The expanded test checks serialized chunks, the old floor crossing, a deep portal, vault rides and the Heart upgrade. Rebuild the reef art, mining tags and upgrade recipe with `python3 tools/reef.py`. Use `--java /absolute/path/to/java` to select a runtime.

```sh
python3 build.py build/deps/libraries --test
python3 build.py build/deps/libraries --test --beyond --test-models
python3 build.py build/deps/libraries --test --test-biomes --test-structures --test-mobs --test-features
python3 build.py build/deps/libraries --test --mod /path/to/endermanoverhaul.jar --mod /path/to/netherdepthsupgrade.jar --mod /path/to/creeperoverhaul.jar --mod /path/to/geckolib.jar --mod /path/to/resourcefullib.jar --mod /path/to/resourcefulconfig.jar
python3 build.py build/deps/libraries --test --create /path/to/create.jar --mod /path/to/BiomesOPlenty.jar --mod /path/to/TerraBlender.jar --mod /path/to/GlitchCore.jar --mod /path/to/dungeons-and-taverns.jar --mod /path/to/repurposed_structures.jar
```

For the lighting and server benchmarks, use `--runtime-benchmark --create /path/to/create.jar` in place of `--test`. Add `--render-client /path/to/mapped-client.jar` for the CPU snapshot test. It requires a local 1.21.1 client development JAR in Mojang mappings. The test isolates the renderer class in a temporary package to avoid a split Java module. Add `--disable-runtime` for the comparison run. The dedicated server runs without the client JAR.

The optional renderer test covers snapshot reuse and Nether visual rules. Run `--terrain-test living` to check 3.5 generator compatibility and `--terrain-test legacy` for earlier Hadal worlds. Other cases include `massive`, `deep` and `vanilla`.

The launcher creates a temporary GameTest world. Open `build/probe-*.log` for results. The release JAR excludes the launcher and test mod.

* **Base game** — Sample all three Nether layers across two seeds. Inspect generated biomes, ground materials, huge fungi, monster scaling, bedrock, ore drops and portal access. Check 25 fortress and bastion sites, both locator commands, spawners and loot.
* **Nether mechanics** — Compare bed use, spawn validity, anchor charging and consumption, buckets, ice, sponges, machine placements and fluid delays at Y −999 and −1000. Measure lava reach and check falling water at the boundary. With Create installed, test open pipes and hose pulleys. The optional renderer test checks fog, brightness, clock and compass targets, and music selection without a display or audio device.
* **Test packs** — Use `--test-biomes` to check discovery, exclusions, manual depth and floor settings, missing IDs and conflicting feature order. Use `--test-structures` for automatic registration, depth overrides, exclusions and a zero-percent rule. Use `--test-mobs` for a tagged test entity, depth and biome filters, group sizes, exclusions and invalid entries. Use `--test-features` to check surface placement, tags, exclusions, duplicate prevention, ceiling placement and write limits.
* **Third-party mods** — Check Create zinc, all five Biomes O' Plenty Nether biomes, hellbark logs, rose quartz and Nether Depths Upgrade lava plants underground. For Dungeons and Taverns and Repurposed Structures, inspect structure bounds, saved piece coordinates and placed blocks in generated chunks.

In the third-party test set, Dungeons and Taverns supplies two advancement files that Minecraft could not load, `minecraft:wander_add_map` and `minecraft:give_quest_trader_trade`. Structure generation and the Long Descent progression tests still ran. The checks use disposable test worlds. Full modpack play, GPU frame times and live multiplayer need separate testing.

The 1.0.0 headless test used Create 6.0.10, Biomes O' Plenty 21.1.0.14, TerraBlender 4.1.0.8, GlitchCore 2.1.0.2, Dungeons and Taverns 4.4.4, Repurposed Structures 7.5.22, Enderman Overhaul 2.0.3, Nether Depths Upgrade 3.3 and Creeper Overhaul 4.0.6. The tests check location and loot conditions at every block height, entry and exit advancements, the Nether Depths Upgrade bobber’s loot selection and the Repurposed Structures fire feature. A controlled test runs Minecraft's natural spawning routine in a dark room in Crimson Rift. It filters out unrelated rolls so that it can verify an actual crimson forest enderman spawn. Minecraft reported two unloaded Dungeons and Taverns trader advancements (`minecraft:wander_add_map` and `minecraft:give_quest_trader_trade`). The portal advancement tests passed. Client visuals and live multiplayer still need in-game playtesting.
