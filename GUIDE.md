# Terra Profunda 4.1.16 · Player guide

[Download the release](https://github.com/Sgtwaffles22/terra-profunda/releases/tag/v4.1.16) · [World settings](#creating-a-world) · [Client settings](#in-game) · [Build from source](#building-from-source)

## Installation

Use **Minecraft Java Edition 1.21.1**, **Java 21** and **NeoForge 21.1.x**. The release was tested with NeoForge 21.1.269.

1. Close the game and place `terra-profunda-1.21.1-4.1.16.jar` in the instance’s `mods` folder. For multiplayer, install the same JAR on the server and every client.
2. Launch the NeoForge profile and look for **Terra Profunda** in **Mods**. The internal ID is `descent`.
3. Choose **Hadal Depths (Deep Oceans)** when creating a world. Minecraft’s **Default** preset uses its standard height.

Terra Profunda works on its own. Distant Horizons and Sodium provide optional rendering features. [Create: Abandoned Mines](https://github.com/Sgtwaffles22/create-abandoned-mines) adds custom mines, lifts and railways separately. A compatible version is `1.4.0-beta.10`.

## Creating a world

Open **Create New World → World → World Type → Hadal Depths (Deep Oceans)**. For a first trip, leave **Large Oceans** off and **Integrated Nether** on. You’ll get standard continents, deep oceans and a route through the caves into the Nether.

Open **Advanced Terrain Settings** to customize the world. Choose a preset under **Terrain presets and seed preview** before adjusting individual controls. A preset replaces your draft. Cycle through **Map**, **Depth** and **Section** to compare settings. Section shows a west–east slice at Z 0. Select **Done** on each screen to apply your choices.

### Oceans and trenches

**Oceans** controls the coastline. **Normal** keeps the standard continent layout. **Large** and **Massive** widen the seas. Choose **Depth** independently.

| Depth | Basin | Trench floor |
| --- | --- | --- |
| Vanilla | Natural seabed | No added trenches |
| Deep | Y −343 | Y −576 |
| Hadal | Y −1028 | Y −1728 |

These values use the default 256-layer integrated Nether. A thicker Nether raises the Hadal floors. On the **Oceans** preview tab, increase **Shelf width** for a longer shallow approach or set **Trenches** to zero for basins alone.

The deep basins and trenches have level sandy floors. Vents, flooded passages and structures can interrupt the sand. Shipwrecks, monuments, ruins and ocean portals have foundation checks near steep slopes.

### Caves, rivers and ores

**Caves** sets the size of chambers. Try **Large** or **Colossal** for taller spaces. **Frequency** ranges from 50% to 150%. Enable **Underground rivers** for winding waterways, waterfalls and lakes.

The nine cave biomes are Moss Hollows, Opal Galleries, Rime Vaults, Fungal Depths, Crystal Caverns, Subterranean Lakes, Forgotten Forest, Frozen Abyss and Magma Fissures.

At 100% **Ore yield**, the cave generator repeats the Y −64 through 63 ore distribution every 128 blocks below Y −64. Each band rolls its own veins. All nine biomes can contain coal, iron, copper, gold, redstone, lapis, diamonds and emeralds. A large open cavern leaves less rock for veins.

**Modded ores** allows compatible veins such as Create zinc. **Modded caves** allows additional cave biomes. The integrated Nether uses its own ore placement and the five vanilla Nether biomes.

### Faults and surface openings

**Openings** controls where deep faults can break through dry land as cracks or sinkholes. Choose **Off**, **Rare**, **Occasional** (default) or **Frequent**. For underground faults only, select **Off**. Setting **Geology → Faults** to zero disables both faults and their openings.

Approach cracks from the side. A distant preview can show solid ground until the nearby chunk loads.

### Nether and structure commands

With **Integrated Nether** on, the default Nether starts at Y −1777 and reaches the world floor at Y −2032. Choose 256 to 512 layers in steps of 64 to move the entrance higher. Turn the option off to travel by portal to the separate Nether.

With structures enabled and permission level 2, run `/descent locate fortress` or `/descent locate bastion` in the integrated Overworld. For the separate Nether, enter that dimension and use `/locate structure`.

## In game

Open **Esc → Terra Profunda** or **Mods → Terra Profunda → Config**. On narrow screens, look for **TP** in the pause menu. Select **Done** in each submenu and again on the parent screen. Client preferences live in `config/long-descent-unified-client.toml`.

- **Ocean visibility** changes how much of the ocean you see from above.
- **Dive fade** darkens open water gradually from 24 to 224 blocks below sea level. Light sources, Night Vision and Conduit Power help you see.
- **Deep calls** adds occasional ambient sounds at least 160 blocks down. Adjust **Ambient/Environment** volume or enable subtitles.
- **Vertical distance** starts at **Renderer default**. A manual limit uses 16-block sections and cannot exceed your horizontal distance. With Sodium 0.8.15 and a nonzero limit, **Extra shaft depth** extends the view below you. The far-right setting includes all loaded columns and costs more memory.
- **Distant Horizons** controls distant previews and local generation work. See [performance settings and troubleshooting](PERFORMANCE.md).

### Fog distance

Open **Fog distance** and choose **Underground caves** or **Integrated Nether**. Each has two sliders.

1. Move **Distance** right to choose where fog becomes opaque, up to 512 blocks in steps of four. The visible terrain range limits the effective distance. Move fully left for **Vanilla**, which lets Minecraft choose the distance and disables the start slider.
2. Choose where the fade starts as a percentage of the effective distance. At 160 blocks, 25% starts the fade at 40 blocks and 75% starts it at 120 blocks.
3. Select **Done** on both screens. **Defaults** on the fog screen resets both regions to Vanilla.

With both distances customized, the fade changes gradually over the last 64 blocks above the integrated Nether. Each region keeps its own color. Dry enclosed caves use black and the integrated Nether uses Nether Wastes red (`#330808`). The separate Nether, water and lava retain their own fog behavior.

## Building from source

Use the [4.1.16 source ZIP](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.1.16/terra-profunda-4.1.16-source.zip), Python 3 and a JDK with `javac --release 21`. Run [build.py](build.py) from the extracted project root. Set these shell variables to local paths first.

| Variable | Path |
| --- | --- |
| `LIBS` | NeoForge 21.1.269 server `libraries` directory, including the server and universal JARs |
| `DESCENT_CLIENT` | Mapped Minecraft 1.21.1 client JAR ending in `-srg.jar` |
| `NEOFORGE_CLIENT` | Matching `neoforge-21.1.269-client.jar` |
| `DESCENT_DH` | Distant Horizons 3.5.0 NeoForge JAR for Minecraft 1.21.1 |

```bash
python3 build.py "$LIBS" --client "$DESCENT_CLIENT" \
  --patched-client "$NEOFORGE_CLIENT" --dh "$DESCENT_DH"
```

The output is `build/terra-profunda-1.21.1-4.1.16.jar`. The build needs Distant Horizons to compile the integration. Players can run the mod without it.

[Verify the JAR and run the checks](VERIFICATION.md) · [Project overview](README.md)
