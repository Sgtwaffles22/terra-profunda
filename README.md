![Terra Profunda](docs/banner.png)

# Terra Profunda

*From the highest peaks to the darkest depths.*

Terra Profunda extends the Overworld down to **Y −2032** in the Hadal Depths world type. Follow underground rivers through nine cave biomes, dive into ocean trenches, or descend into the Nether without a portal.

**[Download 4.1.12 (JAR)](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.1.12/terra-profunda-1.21.1-4.1.12.jar)** · [Final release notes](https://github.com/Sgtwaffles22/terra-profunda/releases/tag/v4.1.12) · [Source ZIP](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.1.12/terra-profunda-4.1.12-source.zip) · [SHA-256 checksums](https://github.com/Sgtwaffles22/terra-profunda/releases/download/v4.1.12/SHA256SUMS.txt)

**Minecraft Java Edition 1.21.1** · **Java 21** · **NeoForge 21.1.x** (tested with 21.1.269)

## Start a world

1. Close Minecraft and place `terra-profunda-1.21.1-4.1.12.jar` in your instance’s `mods` folder. For multiplayer, install the same version on the server and every client.
2. Open **Create New World → World → World Type** and choose **Hadal Depths (Deep Oceans)**. Minecraft’s **Default** world type keeps the standard world height.
3. Leave **Large Oceans** off for standard continents or turn it on for wider seas. Enable **Integrated Nether** to explore the five vanilla Nether biomes below the caves, or turn it off to keep the Nether as a separate dimension.

## Choose your terrain

Choose **Depth** independently of ocean size in **Advanced Terrain Settings**.

| Depth | Ocean basin | Trench floor |
| --- | --- | --- |
| Vanilla | Minecraft’s seabed | No added trenches |
| Deep | Y −343 | Y −576 |
| Hadal | Y −1028 | Y −1728 |

With the default 256 layers, the integrated Nether starts at Y −1777. A thicker Nether raises the Hadal ocean floor.

- **Caves and faults.** Explore the Moss Hollows, Crystal Caverns and Magma Fissures. Set **Openings** to **Off** to keep faults underground, or allow occasional surface cracks and sinkholes.
- **Ores.** All nine cave biomes can contain the eight vanilla Overworld ores. Below Y −64, the distribution repeats every 128 blocks in the cave region. Enable **Modded ores** for compatible ores such as Create zinc.
- **Deep dives.** Open water darkens gradually between 24 and 224 blocks below sea level. Light sources, Night Vision and Conduit Power help. Toggle **Dive fade** and **Deep calls** separately under **Mods → Terra Profunda → Config**.

## Optional mods

- **Distant Horizons 3.5.0** can show distant surface previews while detailed terrain loads. In singleplayer, 4.1.12 defers large tiles outside the view and eases generation during server slowdowns. DH keeps your chosen distance and scan limits. Diving restores full underwater detail.
- **Sodium 0.8.15** enables the **Extra shaft depth** control for looking down long shafts.
- **[Create: Abandoned Mines](https://github.com/Sgtwaffles22/create-abandoned-mines)** adds custom mines, lifts and railways. Version `1.4.0-beta.10` was tested with Terra Profunda 4.1.12. Keep it installed separately on the server and clients in worlds that use it.

## Upgrading an existing world

Back up your world first. Replace the previous Terra Profunda or **The Long Descent** JAR. Keep only one terrain JAR. The internal mod ID remains `descent`. Remove the obsolete `descent_horizons` companion if present. You can keep Distant Horizons itself.

Existing worlds retain their saved generation settings. New terrain features appear in newly generated chunks where those settings allow them. For all 4.1.12 defaults, use **Create New World**. **Re-Create** can copy older settings.

> [!WARNING]
> Saving a 3.8.2 world in 4.1.12 can permanently remove custom ores, equipment and caches. Test the upgrade on a copy.

## Documentation and support

[World settings](GUIDE.md#creating-a-world) · [Client settings](GUIDE.md#in-game) · [Build from source](GUIDE.md#building-from-source) · [Performance tests](PERFORMANCE.md#checks-for-4112) · [Report an issue](https://github.com/Sgtwaffles22/terra-profunda/issues)
