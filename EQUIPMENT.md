# The Long Descent · Equipment guide

> **Historical equipment reference for 3.8.2:** Custom ores and equipment were removed in the 3.9.0 development series. Keep this guide only for older versions. Back up saves before upgrading; removed items and blocks may disappear.

**Minecraft Java 1.21.1 · NeoForge · 3.8.2**

The main JAR adds 32 pieces of equipment, ten crafting items and four types of cache. Open **equipment.html** locally to rotate each piece and calculate materials. All 32 pieces and the ten crafting items appear in the mod’s creative tab. World generation places the caches.

The 3.8.2 designs apply to your existing inventory. The three sets each have five tools with different strokes. The Rift Pike extends on a thrust and the Seam Hammer lights up during its downswing. The Belay Reel crank turns while attached. The Depth Gauge needle follows its cooldown, so use the on-screen message for the depth reading. Open [the gallery](https://github.com/Sgtwaffles22/the-long-descent/releases/download/v3.8.2/the-long-descent-3.8.2.zip) to compare all 19 items with 3.8.1.

## Get started

1. Choose **Hadal Depths** for survival progression. Integrated and separate Nether worlds both work. Use existing shards in an upgraded world or mine them with an iron pickaxe or better.
2. Craft a Depth Gauge from two iron ingots, two string and one redstone dust. Use it facing across a rim. Looking straight down measures under your feet.
3. Craft four Inlay Patterns from one paper, one copper ingot and one redstone dust. The recipes below accept any arrangement on a crafting table.
4. Put a pattern in the left smithing slot, the matching base item in the middle and one upgrade material in the right slot. Each upgrade retains its item type. An iron helmet becomes a Verdite helmet.
5. Wear all four matching armour pieces. Press **G** to activate Lamplight, check an automatic ability or read your visor. You can change this key under **Options → Controls → Key Binds → The Long Descent**. If G conflicts with another mod, assign an unused key there.

The gauge reports the first solid collision or fluid in a loaded column up to 2.75 blocks ahead and 256 blocks down from foot level. It also gives the sampled X and Z. An unavailable column or the edge of the world can give “Unknown”. Wait two seconds between readings. A fluid reading could mean lava.

## Three families · 27 pieces

Each family includes a **helmet, chestplate, leggings, boots, sword, pickaxe, axe, shovel and hoe**.

| Family | Matching base | Pattern | Craft one upgrade material |
|---|---|---|---|
| Verdite | Iron | Inlay | **Verdite Plate** from 3 Verdite shards and 1 copper ingot |
| Rimeguard | Diamond | Inlay | **Rime Plate** from 2 Rime shards, 2 Violet Opal shards and 1 gold ingot |
| Abyssal | Netherite | Echo | **Abyssal Core** from 4 Echo Opal shards, 1 Bloodstone shard, 1 Ghostglass shard, 1 Sunheart shard and 1 obsidian |

**Making Echo Patterns.** Use Inlay Patterns on an Opal Prism at Y −2002 or lower in a supported deep Overworld. Each use converts up to four held patterns one for one. The prism stays intact. If you have more than four blanks in hand, leave room for the converted stack. You can bring your own prism. The standalone Nether cannot charge a pattern.

**Full Abyssal armour** requires four Netherite armour pieces, four Echo Patterns, 16 Echo Opal shards, four each of Bloodstone, Ghostglass and Sunheart shards and four obsidian. One batch of blanks covers the patterns. A nine-piece family uses nine patterns, so crafting three batches leaves three spare.

| Family | Armour by slot¹ | Toughness, full | Sword damage² | Mining speed | Tool durability |
|---|---|---:|---:|---:|---:|
| Verdite | 2 / 7 / 6 / 2 = 17 | 4 | 6 | 7 | 780 |
| Rimeguard | 3 / 8 / 6 / 3 = 20 | 10 | 7.5 | 8.5 | 1,792 |
| Netherite reference | 3 / 8 / 6 / 3 = 20 | 12 | 8 | 9 | 2,031 |
| Abyssal | 3 / 9 / 7 / 3 = 22 | 16 | 9 | 10 | 2,560 |

¹ Helmet, chestplate, leggings and boots. Each Abyssal piece adds 0.1 knockback resistance. Dropped Abyssal gear resists fire.

² Total attack damage including the player base before enchantments at full attack strength. Swords have 1.6 attack speed. Tools keep the harvest level of the base family. Bedrock stays unbreakable.

### Set abilities

* **Verdite · Lamplight** grants 20 seconds of Night Vision on a 60-second cooldown. Press G to use it. A stronger effect, an infinite effect or an effect with at least 20 seconds remaining is preserved.
* **Rimeguard · Heat Shield** automatically prevents up to six points of eligible fire or lava damage and grants six seconds of Fire Resistance. Existing immunity prevents a wasted trigger. Cooldown is 90 seconds. When spent, the blue fittings darken.
* **Abyssal · Echo Guard** automatically absorbs up to eight points of a direct hostile mob hit that would leave eight health points or fewer. Cooldown is 90 seconds. Player attacks, projectiles, explosions, environmental damage and falls do not trigger it.

Cooldowns belong to the player. Swapping armour, reconnecting or respawning cannot reset them. Mixed pieces retain their individual stats. You can convert each Rimeguard piece to Netherite with a Netherite Upgrade template and a Netherite ingot. That piece then stops counting towards Heat Shield.

## Four unique finds

Look for glowing boxes on broad, dry rock ledges in **newly generated chunks**. The world must have structures enabled and use the deep Overworld floor at Y −2032. A region may have no cache if the site lacks a safe floor, room to move or sufficient distance from a structure. Existing explored chunks stay as they are.

**In Survival, empty your main hand and right-click the cache.** It breaks open immediately and drops one usable item and one matching pattern. You can also mine it in Survival. Breaking it in Creative can discard the loot. Players on the same server share that loot.

| Find | Search range | How to use it |
|---|---|---|
| **Belay Reel** | Y −300 to −700 | Aim at a solid face within eight blocks. Hold Use to anchor and lower yourself. Carry string. Sneak to brake. |
| **Rift Pike** | Y −900 to −1300 | Thrust at one visible target. Adds one block of entity reach, with 7 damage and 1.1 attack speed. No sweep or extra block reach. |
| **Ghostglass Visor** | Y −1790 to −1910 | Hold it, sneak and use it on a ledge to mark the location. Wear it and press G for a bearing, horizontal distance and height difference. |
| **Seam Hammer** | Y −2002 to −2027 | Mine a row of up to three matching rock blocks across your facing direction in Survival. Sneak for one block. |

**Plan a landing before using the reel.** Each anchor costs one string in Survival. The line pays out at most 32 blocks and costs one durability per four blocks descended. You get a warning with six blocks left. Letting go, reaching the limit, losing the anchor or breaking the reel releases you. The reel controls falls and cannot pull you up.

The visor gives three armour and three toughness and occupies the helmet slot. Each visor remembers one ledge in its recorded dimension. A new mark replaces the old one. It gives directions without loading the destination or teleporting you.

The hammer has 1,024 uses. Each successful break costs normal durability and uses Minecraft's normal drop and protection checks. The side cuts skip ores, containers, machines and unrelated blocks. Fluids, denied breaks or unloaded edges can stop a row. The centre block still follows ordinary pickaxe rules.

### Repairs and replacement

Repair any damageable piece at an anvil with its smithing material. Smithing preserves compatible enchantments, trims, custom names, repair costs and proportional wear. It rounds wear up, with at least one use remaining on an unbroken item. Fishing enchantments cannot transfer to a reel. Sweeping Edge cannot transfer to a pike.

**Copy a pattern before using the last one.** Craft one cache pattern with a paper, a copper ingot and one shard from the second column below. You get two patterns. Store one and use the other in a smithing table to replace a lost item or equip another player. A copied visor starts without a marker.

| Find | Shard for copying | Base item | Smithing and repair material |
|---|---|---|---|
| Belay Reel | Verdite | Fishing rod | Verdite Plate |
| Rift Pike | Rime | Diamond sword | Rime Plate |
| Ghostglass Visor | Ghostglass | Diamond helmet | Ghostglass Lens from 4 Ghostglass shards |
| Seam Hammer | Echo Opal | Netherite pickaxe | Abyssal Core |

## Shard depths

These are approximate ranges at the default Hadal Depths settings. The selected Nether thickness can shift boundaries. Fortune and Silk Touch work.

| Shard | Default range |
|---|---|
| Verdite | Upper custom caves down to −532 |
| Violet Opal | −533 to −1118 |
| Rime | −1119 to −1776 |
| Bloodstone | −1777 to −1835 |
| Ghostglass | −1836 to −1897 |
| Sunheart | −1898 to about −1995 |
| Echo Opal | −2002 down to the bedrock floor |

## Visual options

**Toggle equipment motion** is available under Key Binds and starts unassigned. Assign it to switch between animated and static highlights, fittings and custom hand poses. The same preference is stored as `equipmentMotion` in `config/long-descent-unified-client.toml`. Gameplay and cooldowns stay the same. The motion switch in the offline guide affects the guide only.
