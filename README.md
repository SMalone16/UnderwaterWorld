# UnderwaterWorld — EagleSpongeBob v1.0

Unofficial fan-made classroom adventure. Paper 1.21.11 / Java 21. Uses only standard blocks, entities and sounds (no Nickelodeon audio, images, or resource pack distributed). Intended for the existing Eaglercraft 1.12.2 → ViaVersion → Paper stack. No Velocity plugin required.

## Build and install

Run `mvn clean verify` with Java 21, or use the Build plugin GitHub Actions artifact. Copy `target/UnderwaterWorld-1.0.0.jar` into the **Paper** server's plugins directory and restart. Back up the server first. Do not install on the proxy. A new world named `bikini_bottom_v1` is generated on demand by chunks; never point world-name at an existing survival map. Set require-ocean-entry: false for classroom testing from any biome. No server repo changes are required.

## Play

**Standalone classroom mode:** If UnderwaterWorld is the only enabled gameplay plugin, each survival/adventure player automatically enters the generated ocean world beside SpongeBob's pineapple on their first join of that server launch (including returning players). ViaVersion, ViaBackwards, ViaRewind and TuffXPlus/TuffX+ are compatibility plugins and do not count. No ocean search or command is needed. The normal helmet, inventory safety, death respawn and exit rules still apply. Standalone sessions have no automatic expiry. Leaving or reconnecting during the same launch does not automatically start another visit; a new launch can start a new visit without the previous entry cooldown. If the helmet slot and inventory are both full, free a slot and use `/spongebob mod` (no ocean required in standalone mode). The main world's spawn is never changed. With any other enabled non-core plugin, the existing ocean-entry behavior remains in effect.

- In an ocean biome, run /spongebob mod. The plugin supplies a temporary air helmet. If you already wear a helmet, the chainmail air helmet goes in an empty inventory slot; drag it into the helmet slot before Sandy's airlock.
- Swim in your camera direction; sprint to dash, sneak to descend. Movement is a server-side velocity assist, not a replacement client animation. Swim up/down inside flooded buildings to access upper floors.
- You breathe underwater without equipment; in the dry dome you must wear the issued helmet. Right-click its blue airlock panel to enter/exit. Removing it ejects you to water.
- Right-click each of six supply chests once per visit to obtain temporary weapons/food. They are individual claims, not shared chest inventories. The action bar shows cache count, location, day/night and visit time.
- Evil Squidward emerges near his home at night. 15 hearts of health, 2 hearts per attack by default, capped territory; defeating him protects the area until the next night.
- Leave after the next dawn via /spongebob leave. The visit ends automatically after three Minecraft days; /spongebob emergency always works. Reentry opens the following in-game day. Temporary equipment is removed on exit, not your original inventory.
- Dying in the city respawns you at the pineapple without losing inventory. Sessions and claims persist on restart/reconnect. The city has a 220-block world border, no natural mobs, no ordinary PvP (only jellyfish stings), and block/flow protections.

## Map

Coordinates (x,z), seabed Y40. All six builds face south.

| Site | Center | Features |
|---|---|---|
| Patrick's rock | -40,-35 | brown rounded rock, gold antenna, excavated sand furniture room |
| Squidward | 0,-35 | tall cyan Moai, eye portholes, nose, ears, lounge, bedroom, gallery & music stand |
| Pineapple | 40,-35 | orange crosshatch, green crown, blue hatch, exhaust pipe, living room, kitchen, bedroom/library |
| Krusty Krab | -44,36 | wooden arch, flag bunting, clam sign, red tables, boat register, kitchen |
| Chum Bucket | 0,36 | tapered steel pail, curved handle, red block lettering, diner counter and Karen-style lab |
| Sandy | 66,36 | sealed glass hemisphere, blue airlock, oak, picnic table, exercise wheel, workbench |

Original procedural voxel interpretations, not exact replicas. Reference artwork: [pineapple](https://spongebob.fandom.com/wiki/SpongeBob_SquarePants%27_house), [Patrick](https://80.lv/articles/awesome-spongebob-fan-art-by-max-degtyarev), [Squidward](https://spongebob.fandom.com/wiki/122_Conch_Street), [Krusty Krab](https://wallpaperaccess.com/full/2171227.jpg), [Chum Bucket exterior](https://www.thesbcommunity.com/captures/gallery.php?limit=60&page=1&prod=061a), [laboratory](https://thesbcommunity.com/captures/gallery.php?limit=60&page=1&prod=163b), [Treedome](https://ru.wikifur.com/wiki/Сэнди_Чикс). Images are reference links only.

## Test checklist (not yet live-tested)

1. Build on Java 21. Install on a disposable server with a fresh city world. Join with both native Java and Eaglercraft clients. Verify movement, air, chunks and visibility. With only UnderwaterWorld and core compatibility plugins enabled, first join starts an initialized visit at the pineapple; reconnect does not duplicate equipment or reset claims. Exit and reconnect in the same launch to verify no forced reentry. Repeat with another classroom plugin enabled to verify the normal spawn and ocean gate.
2. Swim through every entrance and upper floor; verify chests and recognizable silhouettes. Check airlock with and without chainmail air helmet and inspect dry dome after restart.
3. Two players claim the same cache independently; full inventory denies without consuming claim. Attempt dropping, crafting, placing and storing temporary items.
4. Set city time to 14000; approach the Moai, verify pursuit/damage, kill with a cache weapon. Verify no respawn until following night and no chase outside territory.
5. Try early leave, emergency exit, dawn leave, three-day expiry, reentry cooldown, death and reconnect. Verify original items and return location.
6. Observe TPS with 20 players and adjust movement speed or view distance as needed. Do not assume browser-client prediction or visual fidelity is verified by a Maven build.

Design decisions: the brief's 15-heart value is boss health rather than one-hit damage; generated dedicated world is larger than its 100×100 sketch; vanilla sounds replace proprietary dialogue/clarinet recordings. The ocean-entry gate is configurable. Future versions can add additional locations, quests, authorized custom sound packs and more detailed models.

## Bright water and Jellyfish Jam

Bikini Bottom visitors receive a hidden, refreshed night-vision effect, allowing the legacy browser client to see the seabed without changing the underlying sunlight engine. Client-side water fog still depends on the renderer. The plugin removes its effect when visitors leave.

- Right-click either outdoor supply chest at (45, 41, -22) or (-45, 41, -22) to collect one unbreakable Jellyfishing Net (a normal fishing-rod model). These chests are installed in existing worlds on startup if their positions are water; no world reset is required.
- Swim underwater, point toward a pink-labelled squid surrounded by pink particles, and right-click the net within 14 blocks and clear line of sight. This is a custom instant net cast, not vanilla bobber fishing. Casts have a two-second cooldown; misses and escapes are normal. An escaped jellyfish swims out of play rather than offering guaranteed retries.
- Weights are mostly small and random; distance from the Bikini Bottom spawn adds at most 1.5 lb. Normal jellyfish weigh 0.5–14.0 lb; rare giant jellyfish weigh 18–43.5 lb and can spawn near the active Evil Squidward at night. Heavier jellyfish are less likely to be caught.
- The first successful catch unlocks a shared three-place sidebar with names and weights for all active visitors, including future arrivals. The best three individual catches (not unique players) persist in config.yml through restarts. Ties favor the earlier catch. The sidebar restores the previous scoreboard on exit.
- The net and pink-dye catch souvenirs are temporary adventure items. A full inventory does not invalidate a leaderboard catch. Jellyfish use ordinary squid and legacy-friendly effects, capped at 36 worldwide with local population control, and are cleaned up when visitors leave their area.

Existing worlds and config files remain compatible. Set `bright-water: false` or `jellyfishing.enabled: false` to disable each feature on restart. Automated tests cover the probability and weight rules; in-game Paper and Eaglercraft testing is still needed for visual appearance, interaction packets, and balance.


## Classroom playtest update: Krusty Krab economy

- A full day/night cycle lasts 150 seconds at 20 TPS: nightfall repeats every 2.5 minutes, with the existing 13000–23000 hostile night window. The standalone classroom mode no longer expires after three accelerated days; shared mode still has the three-day limit. The overworld clock is unchanged.
- Physical sea lanterns are installed on a six-block grid in exposed sand/gray-road seabed, two loaded chunks per five-tick pass. They work in old worlds without regeneration and remain after disabling the installer. Night vision stays enabled; vanilla sky light cannot be made brighter than its maximum or remove the client water fog.
- Swim assistance is capped at five evaluations per player per second, rejects look-only packets and tiny motion before expensive water checks, caches speed settings, and avoids sending negligible velocity changes. Dome and surface guards still run on movement.
- Hold a caught jellyfish and right-click toward a target within 16 blocks. The throw uses a pink particle trail and a raycast rather than persistent projectile entities. Hits deal four magic damage (two hearts before other damage modifiers) to players, ten damage to Evil Squidward. A 1.5-second throwing cooldown and two-second target sting protection apply. A miss consumes the catch. Normal PvP stays disabled. Authentic pink-dye catches from older builds remain usable; new catches use a throwable snowball item with stored weight.
- Mr. Krabs stands in the Krusty Krab. Right-click the left shop chest (-49,42,39) with a catch to sell one, or sneak-right-click to sell all inventory catches. The right chest (-47,42,39) previews the next net upgrade; sneak-right-click confirms purchase. One jellyfish earns 5 Moneys per pound (rounded, minimum 3). Balance and purchased tier persist by UUID; upgraded nets are issued from the existing supply chests on later visits.
- Reinforced net costs 75 Moneys, Pro costs another 200, and Golden costs another 450. Range rises from 14 to 16/18/20 blocks, cooldown from 2 seconds to 1.8/1.6/1.4, and base catch chance is multiplied by 1.15/1.35/1.6 (maximum 85%). Big jellyfish remain hard to catch. Selling or throwing a catch does not erase a leaderboard record.
- Back up world and config before installing; test shop interactions, stings, lighting and swim behavior in the legacy client. No benchmark or client playtest is implied by passing unit tests.
