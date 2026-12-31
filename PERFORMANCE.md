# Terra Profunda 4.1.16 · Performance

[Player guide](GUIDE.md) · [Run the checks](VERIFICATION.md#automated-checks) · [Report an issue](https://github.com/Sgtwaffles22/terra-profunda/issues)

For a long view with less work near spawn, keep your preferred Distant Horizons (DH) distance, start with **Detail radius 25%** and leave **Adaptive work** on. At 256 chunks, that allows detailed generation out to 64 chunks after startup. Surface previews can still extend to the full 256.

## Distant Horizons settings

Open **Mods → Terra Profunda → Config → Distant Horizons**. Select **Done** on both screens to save. These controls were tested with DH 3.5.0.

| Setting | What it changes |
| --- | --- |
| **CPU** | Sets a temporary worker budget in singleplayer. **DH default** gives DH control of CPU use, detail radius and travel priority. |
| **Detail radius** | Sets the maximum share of the DH radius eligible for detailed generation after startup. **Surface only** skips the detailed pass. |
| **Adaptive work** | Reduces work during travel or slow frames and server ticks. Work ramps back up as conditions improve. |
| **Statistics** | Shows FPS, local server tick time when available, and scheduling status. During managed generation, look for jobs per second and coverage. |
| **View overrides** | Enables quality profiles, texture simplification and culling options. It starts off. CPU and detail settings work independently. |
| **Hide distant ocean detail below Y 0** | Starts on. From above, it hides deep detail in distant oceans. Diving restores full depth. Land, lakes, rivers and cached terrain are unaffected. |

**Ocean culling** is a separate option under **View overrides**. It starts off. When enabled, it can suppress distant rendering deep underwater or when looking straight down over deep water. Leave it off to keep distant views while diving.

## What happens after joining

In a singleplayer deep world with a managed CPU budget, Terra Profunda gives surface previews priority while the horizon fills. Nearby gaps, outward expansion and DH’s normal requests share turns. A surface preview may lack trees, structures or small openings until more detail arrives.

At DH distances of 128 chunks or more, the scheduler can defer large tiles entirely outside both the camera and zoom target areas. It keeps a two-chunk margin and partially visible tiles. When you stay still, a missing outer tile can become eligible for a spare request after 15 seconds. DH decides whether to accept it.

With adaptive work enabled, one server tick of at least 75 ms or two consecutive ticks of at least 50 ms trigger a temporary worker runtime cap of 25% or less. The worker count and target distance stay in place. The integration leaves DH’s vertical scan limits alone.

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| The view ends at Minecraft’s render distance | Confirm that DH rendering and distant generation are enabled in DH. In singleplayer, stay unpaused and still above ground. Watch whether **horizon** increases. |
| The game stutters while the view fills | Enable **Adaptive work**. Try a lower **CPU** budget or **Surface only**. Change one setting at a time. |
| Distant terrain disappears in a cave | Terra Profunda hides distant surface previews in enclosed dry caves and the integrated Nether to prevent surface colors showing through. Check the view again in open air. |
| The integrated Nether looks too hazy | Open [Fog distance](GUIDE.md#fog-distance). Set a custom Nether distance, then raise the fade start percentage to keep nearby terrain clear. |
| The seabed looks different from a boat | Dive below the surface to check full depth. To compare from above, toggle **Hide distant ocean detail below Y 0**. |
| Looking down a shaft hurts FPS | With Sodium 0.8.15, reduce **Extra shaft depth** or use **Adaptive** instead of **Full detail** for distant surfaces. |

## Compare two runs

1. Use fresh worlds with the same seed, terrain options, mod list and graphics settings. Record both render distances. For a repeatable example, use 12 chunks in Minecraft and 256 in DH.
2. Start timing when you join. Stay still above water near spawn with the game unpaused. Keep the same camera direction. Measure travel separately.
3. Record **near**, **horizon**, **jobs/s**, FPS and local server **ms/t** at one-minute intervals for five minutes. Note pauses and any **limited** periods.
4. Compare coverage at equal times. A job can cover different areas at different resolutions, so jobs per second cannot be read as chunks per second. The overlay tracks initial coverage. Check the visible horizon separately for gaps.

## Checks for 4.1.16

The [verification guide](VERIFICATION.md) covers request order, tile bounds, delayed requests, spike recovery and vertical rendering. The renderer can reuse a sort order for matching layouts while reading color, light and material from the current column. The checks compare packed output against DH. Their timings measure isolated workloads and cannot predict gameplay FPS.
