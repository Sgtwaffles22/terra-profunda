# The Long Descent 3.8.2 · Equipment checks

> **Historical verification for 3.8.2:** These equipment checks apply to the earlier release, not to the 3.9.0 development series after custom equipment removal.

**Minecraft Java 1.21.1 · NeoForge 21.1.269 · Java 21**

Open [the comparison gallery](https://github.com/Sgtwaffles22/the-long-descent/releases/download/v3.8.2/the-long-descent-3.8.2.zip) and select **Compare** to drag between versions. The ten pairs come from Minecraft clients running 3.8.1 and 3.8.2. Keep the previews folder beside the gallery. The [equipment guide](https://github.com/Sgtwaffles22/the-long-descent/releases/download/v3.8.2/the-long-descent-3.8.2.zip) also works offline.

## Results

- The main JAR contains all 32 pieces of equipment. Comparing both JARs found 116 new or changed entries, confined to the 19 weapons and tools, client animation and tether classes, and version metadata. The 158 data files, terrain generator, server logic, armour and cache assets match 3.8.1.
- The asset checks passed for 42 item designs, their animated and static textures, and 9,569 cuboids including action variants. The tests checked the pike’s sliding joint, dial and crank positions, hammer colours, UVs, exposed edges and model overrides.
- The first captures showed clipping at the outer pickaxe tip and hammer head. After adjusting the grip positions and backstrokes, all 19 models passed 201 samples per hand at a 1440 × 920 viewport. The test checks the side edges within the view, the camera near plane and mirrored arm poses. Handles may enter from below the screen.
- Two isolated clients captured 53 views each. One ran the mod alone and one added Create 6.0.10, Sodium 0.8.15 and Distant Horizons 3.5.0. Both passed the grip checks, active-hand switching, reduced motion, ability trigger, reel attachment and release. The offline test blocked the Distant Horizons update check.
- Integrated Nether with Create, separate Nether and disabled structures all passed. Tests included 40 smithing recipes, ten crafting recipes, 31 anvil repairs, equipment behaviour and cache support. The hammer left the Create gearbox intact. All four cache types generated with structures enabled. None appeared with structures off.
- Both gallery layouts passed control checks. The guide passed 3,072 material calculations and 32 model selections. A clean rebuild from the source archive reproduced all generated resources, both HTML files and the JAR byte for byte.

The isolated clients used disposable worlds and software rendering. The tests do not cover every display shape, shader or animation mod. The full modpack was left closed for installation.

**JAR SHA-256** `848169f85e99c0db863f18d57cf56a45c9a6d1a98bd928e0f92d38e992411765`
