# Maid Companions: project plan

A standalone 1.12.2 add-on for LittleMaidReengaged (FirisPatch) that makes maids real helpers. It takes over the maid code now in Tricky Trials and Village & Pillage, and adds new jobs and helpers on top.

Written 2026-11-30.

## Status (2026-12-09)

**Phase 1 is committed locally as 1.0.0 and 1.0.1 (every bundle makes a Collector). Phase 2, all 11 professions (section 7), is built and committed locally, one commit each, toward 1.1.0; the version number is not bumped yet. Nothing is pushed or released.**

- **Phase 2 done (2026-12-09):** Harvester, Rancher, Beekeeper, Archaeologist, Sorter, Lancer, Harpooner, Guard, Patrol, Miner, Merchant. Self-tests: dev all suites 128/0; latest rig all suites 176/1, the one failure being the Collector snow issue below (fixed: 179/0). Not play-tested in a client yet.
- **Phase 2 findings:**
  - Her avatar has no network connection, so `PlayerInteractionManager.tryHarvestBlock` NPEs in Forge's break hook. The Miner runs vanilla's harvest steps itself.
  - LMR's maid update marks every arrow near her as pickable and has her avatar touch it. The Harpooner's thrown trident copies are therefore tagged and removed as they land.
  - Editing the list `EntityVillager.getRecipes` returned didn't reach the villager in the dev selftest, so the Merchant test sets its `buyingList` directly. The Merchant itself trades on whatever `getRecipes` returns, as the vanilla trade screen does.
  - In selftests a maid's AI can run more often than she moves, so give-ups must count lack of progress, not time (Patrol).
  - Tricky Trials 1.3.1 logs a NoSuchFieldException (`LoomPatterns.arrangeLoom`, field `ORDER`) against V&P 2.9.2's loom at startup. It's not ours; worth telling the TT side.
- **Second rig, from 2026-12-09:** `G:/VBPTest/maidcompanions-latest` (port 25974) runs the current family set: Core 1.8.1, Buzzy Bees 1.4.2, C&C 1.4.4, T&T 1.2.1, TT 1.3.1, UA 1.5.1 and V&P 2.9.2, plus LMR and Fluidlogged API. The old rig keeps Core 1.5.1, TT 1.1.2 and V&P 2.8.1.
- **Found on the new rig (Phase 1, not yet fixed):**
  - **Fixed (2026-12-10): "UA breaks the Collector" was snow.** LittleMaidReengaged's collect task only starts if a ray from her *feet* to the drop's block corner is clear, so a snow layer at her feet hides every drop (other thin blocks at her feet may too; untested). With UA the rig's test area is a cold biome and gets snow on the floor; UA's code is not involved. The Collector now has its own fetch task (priority 23, looks from her eyes). Selftest `collector` has a snowy-floor case. Rig all suites 179/0. The same LMR check also stops sugar pickup on snow in every other job; that's LMR's code, untouched.
  - **Core 1.8.0's "P134-packet" patch** (`SPacketEntityEffect`) throws a VerifyError the first time an effect packet is built (the medic suite). Core 1.8.1 doesn't have this problem.

- In the add-on: the mace and crossbow (moved), follow through portals and teleports, Quartermaster, the Collector job, Porter to any storage, and Field medic.
- Hooks used: LittleMaidReengaged's plugin API, Forge events, and reflection for the triggers. No mixins.
- Self-tests:
  - dev server: 49/0;
  - real Forge server with Tricky Trials 1.1.2 (its maid mace still on, so ours stands down) and V&P 2.8.1: 60/0;
  - the same server with Tricky Trials' maid mace off, so ours runs and its settings import is tested: 61/0;
  - LittleMaidReengaged only: 49/0;
  - without LittleMaidReengaged: boots, does nothing.
- Dev client reaches the main menu. Client-only scan: 0 classes.
- Not tested:
  - real play in a client (a player walking through a portal, the hotbar refill as you play);
  - LittleMaidReengaged 8.0.1 (it can't run a dedicated server).
- Not done yet:
  - Phase 1b, removing the maid code from TT and V&P. TT needs no `MaceApi` after all: Wind Burst is reached by reflection on TT's public `WindBurst`.
  - the GitHub repo.

---

## Top recommendations

1. **Name: Maid Companions, modid `maidcompanions`.** Package `com.exiledradio.maidcompanions`. It's an add-on for maids, not a backport. Other names that fit: "Handy Maids" or "Maid Works".
2. **Our code can be MIT and public on GitHub.** The maid mod uses a custom **non-commercial** license (Japanese, not Chinese; see below). An add-on that ships none of its code isn't bound by it. Two conditions: we never copy code out of LMR, and we compile against it without shipping it. **Decide before uploading to CurseForge:** if any part counts as a "remix" (a mixin into LMR, or copied code), it can't earn CurseForge rewards.
3. **Use LMR's own plugin API and don't patch it.** FirisPatch has a real extension point: a class marked `@LittleMaidPlugin` that implements `ILittleMaidPlugin` can register new jobs (`EntityModeBase` subclasses). Item triggers are open to us too (`ModeTrigger`), and so are two Forge events. Everything in the MVP fits these hooks plus plain Forge events. No mixins or ASM until a later phase, and only if a feature really needs them.
4. **Target FirisPatch 9.3.8 `ver.fp.058` + LMLibrary 1.1.5 only.** It's the final release (2021-08-01) and the one our selftests run on. LMR 8.0.1.66 crashes dedicated servers on its own; we only keep the two trigger fallbacks TT/V&P already have for it.
5. **MVP (1.0.0):** move the mace and crossbow support in, then add these top 5:
   1. **Follow through portals**: a contracted maid that is following changes dimension with her master.
   2. **Quartermaster**: she refills the player's torches, arrows, food and blocks from her own inventory.
   3. **Collector**: holding a bundle, she picks up drops and XP orbs around the player.
   4. **Porter to any storage**: she deposits into barrels, Sophisticated Storage, Iron Chests and any `IItemHandler`, not just vanilla chests.
   5. **Field medic**: she feeds the master when hungry and throws healing potions in a fight (an upgrade to the existing Healer job).
6. **Moving code out of TT and V&P is safe for worlds.** The maid code registers no blocks, items or entities. TT needs one small public `MaceApi` so the add-on can trigger a smash without reaching into TT's internals. The add-on stands down while an old TT or V&P still ships its own maid code, so there's never a double smash.

---

## 1. The maid mod

### Origin and license

- **Repo:** https://github.com/firis-games/LittleMaidReengagedFirisPatch, tag `ver.fp.058` (commit 6148ba5, 2021-08-01). The source and jars were already downloaded to `E:\MincraftModding\Downloads\lmr-src` (`firis/`, `lmlib/`, `jar/LittleMaidReengaged_FirisPatch-9.3.8.fp.058.jar`, `jar/LMLibrary-1.1.5.jar`). That's the same build TT's selftest used, so nothing was downloaded again.
- **It's Japanese, not Chinese.** The README, comments and license are all in Japanese. Its lineage: MMM's LittleMaidMob (1.6), then LittleMaidReengaged (Verclene, EMB4), then firis-games' unofficial patch. The Chinese mod is **Touhou Little Maid** (TartaricAcid), a different 1.12.2 maid mod with its own task API. That may be what the user had in mind. **Ask the friend which maid mod the pack uses.** This plan assumes LMR FirisPatch.
- **License:** "LittleMaid Licence" (`LICENSE.md`), built on `original/MMM_LICENSE.md` and `original/Verclene_LICENSE.md`:
  - It allows videos, modifying/remixing, and copying/redistributing.
  - It allows **non-commercial use only**. Remixed material must also be made and used non-commercially.
  - It needs no credit and no license inheritance.
- **What that means for us:**
  - **Our own code:** an add-on that calls LMR's API and ships none of its code isn't "remixed material". We can license our code as MIT, the same as the family (Core and V&P are MIT, © 2026 ExiledRadio).
  - **Mixins/ASM into LMR:** the license explicitly allows modifying it, so these are permitted. Arguably they make the add-on a remix, though, and that would add the non-commercial condition. That's another reason to stay on the API.
  - **Copied code:** never copy LMR code into our repo. Write jobs from scratch against `EntityModeBase`.
  - **Distribution:** shipping LMR or LMLibrary jars in our repo or releases is allowed, but unnecessary and best avoided. Compile against them, don't bundle them.
  - **CurseForge:** a plain listing is fine. Leave rewards **off** for this project to stay clear of the non-commercial clause. That's the user's call.

### Versions in the wild

| Build | Status for us |
|---|---|
| LittleMaidReengaged FirisPatch 9.3.8 fp.058 + LMLibrary 1.1.5 | **Target.** Plugin API, events, trigger config. Dedicated servers work. |
| LittleMaidReengaged 8.0.1.66 (CurseForge "littleMaidMobX" page) | Crashes any dedicated server by itself (a client class in its main class). Only the existing trigger fallbacks (`TriggerSelect`) are kept; no jobs. |
| LittleMaidMob / LMMX (1.7.10 and older) | Out of scope. |
| Touhou Little Maid (Chinese, 1.12.2) | A different mod. It could get an adapter later if the friend uses it (Phase 5). |

### Extension points (FirisPatch)

| Hook | What it gives us |
|---|---|
| `@LittleMaidPlugin(modid=…)` + `ILittleMaidPlugin.registerLittleMaidMode(MaidModeManager)` | LMR scans for the annotation with the ASM table in its pre-init and calls us during its init. We register `EntityModeBase` subclasses, which become **new jobs**. The class is only loaded when LMR is present, so it can't crash without LMR. |
| `EntityModeBase` | One instance per maid. Its overridable methods cover the whole job: `priority`, `addEntityMode` (AI task lists), `changeMode`/`setMode`, `isTriggerItem`, `getNextEquipItem`, `checkItemStack` (which drops to pick up), `attackEntityAsMob`, the block search (`isSearchBlock`, `checkBlock`, `executeBlock`…), entity search (`checkEntity`), `updateAITick`/`onUpdate`, `read/writeEntityToNBT`, `onWarp`, `attackEntityFrom`, follow and teleport distances, `isCancelPutChestItemStack`, `getTiles`/`isUsingTile`. |
| `ModeTrigger` (`registerTrigger`, defaults per selector such as `"Fencer:Sword"`, `"Archer:Bow"`, `"Lumberjack:Trigger"`) | Which held item picks a job. Our own jobs register their own selectors. Existing selectors gain items through reflection on `defaultTrigger`, which is what TT and V&P do now. Each maid saves her own trigger overrides in NBT. |
| LMR config `Trigger.ItemIds` (`mode:modid:item`), `Favorite.Sugar`, `Favorite.Cake`, arrow and no-cook lists | A pack maker can already add trigger items and sugars with no code. Our guide should mention this. |
| `EventLMRE.ItemPutChestEvent` (cancelable) | Fires when the porter puts an item in a chest. |
| `EventLMRE.MaidLevelUpEvent` (cancelable) | Fires on level-up. Our hook for perks and skills. |
| `ClientEventLMRE.RendererLittleMaidAddLayerEvent` | Lets us add render layers (backpacks, held-item poses, a status icon). Client only. |
| `IItemSpecialSugar` | Lets our items act as special sugar (buffs or job effects when she eats them). |
| Public entity methods | `isContract`, `getMaidMasterEntity`, `isMaidContractOwner`, `isMaidWait`, `isFreedom`, `isTracer`, `getMaidModeString`/`setMaidMode`, `addMaidExperience`, `getExperienceHandler().getMaidLevel()`, `setHomePosAndDistance`, `maidInventory` (18 main slots, then armor and hands), `getModeTrigger`, `maidAvatar` (an `EntityPlayerMP` FakePlayer). |

### Jobs already in LMR (fp.058)

| Job (mode string) | Trigger | What it does |
|---|---|---|
| Wild / Escort | none | Escort follows the master |
| Fencer | sword (`Fencer:Sword`) | melee |
| Bloodsucker | axe (`Fencer:Axe`) | aggressive melee |
| Archer / Blazingstar | bow (`Archer:Bow`); flint and steel | ranged, fire arrows |
| Cooking | fuel in hand | runs any `TileEntityFurnace` nearby |
| Pharmacist | brewing items | runs a brewing stand |
| Healer | food/potion | feeds or doses the master |
| Farmer | hoe | tills and harvests `BlockCrops` only |
| TorchLayer | light-giving `ItemBlock` | lights dark spots |
| Ripper / TNT-D / Detonator | shears; TNT | shears sheep; TNT jobs |
| Lumberjack | axe (`Lumberjack:Trigger`) | fells trees, replants |
| SugarCane | trigger | farms sugar cane |
| Angler | fishing rod | fishes |
| Porter modes (`*Port`) | Basic mode with a chest | carries a job's output to a `TileEntityChest` |
| Playing | snowball | snowball fights |

**Gaps the add-on can fill:**
- The porter only fills `TileEntityChest`, so barrels and modded storage are ignored.
- Farmer only harvests `BlockCrops`: no berries, cocoa, nether wart, melons or pumpkins.
- The follow teleport stays inside one dimension.
- Fencer pickup is hard-coded to `instanceof ItemSword/ItemAxe` (`checkItemStack`).
- There's no mining, guarding, restocking or trading.
- Cooking should already work with V&P's smoker and blast furnace, since `TileEntityFurnaceVariant` extends `TileEntityFurnace`. It needs a check: a smoker refuses non-food.

### Contract, owner, levels

- **Contract:** `EntityTameable` plus a time limit fed by sugar. When the contract runs out she becomes "free/wild" again (`isRemainsContract`, `getContractLimitDays`). An everyone's-maid config exists.
- **Modes:** wait (sit), freedom (works around her home position), tracer, follow.
- **Experience:** `LMExperienceController` holds her level and exp, and levels raise her max HP. Sources call `addMaidExperience(float)`. `MaidLevelUpEvent` fires on level-up. Our progression features build on this rather than adding a second level system.

---

## 2. Family maid code inventory and migration

`git grep` for `littlemaid`, `net.blacklab`, `lmreengaged` and `maid` across all 10 repos in `Workspaces\release` (branch `release-1128`) found two places:

### Tricky Trials (TT 1.1.2, GitHub test build `v1.1.2`)

| File | What it is | Moves? |
|---|---|---|
| `mace/LittleMaidMace.java` | Adds the mace to the `Fencer:Sword` triggers (FirisPatch) or the `TriggerSelect "Sword"` list (8.0.1). On `LivingHurtEvent` HIGHEST/LOWEST, a chance smash for maids (sound, dust, knockback, Wind Burst that spares friends). | **Moves.** It uses TT internals: `ItemMace.canSmash/SMASH_FALL/WIND_BURST/SMASH_REACH`, `WindBurst`, `MaceContent`, `Content.sound`, `MaceEvents`. |
| `ModConfig.mace.littleMaid {enabled, smashChance=25, smashHeight=3.0}` | config section | **Moves** (imported once, see below). |
| `TrickyTrialsBackport.java:127-130` | load-complete `LittleMaidMace.install()` call | removed |
| `en_us.lang:23-26, 346-349` + the other 17 langs | config names and tooltips | removed (TT), rebuilt in the add-on |
| `selftest/LittleMaidSelfTest.java`, its `SelfTestRunner` entry | selftest `littlemaid` (475/0) | **Moves** |
| `docs/curseforge/CHANGELOG.md:4`, `DESCRIPTION.md:158` | text | changelog stays as history; description line replaced by "maid support: see Maid Companions" |

**What TT keeps (new, small):** a public `api/MaceApi`, next to the existing `api/TrialChambersApi`:
- `isMace(ItemStack)`
- `canSmash(EntityLivingBase)`
- `smashFall()`
- `smashEffects(EntityLivingBase attacker, EntityLivingBase target, ItemStack mace, float fall, Predicate<Entity> spared)`: sound, dust, knockback and Wind Burst, which already exist in `ItemMace` and `LittleMaidMace`.

The add-on calls it from a class that loads only when `trickytrialsbackport` is loaded. The smash damage itself still comes from TT's own `MaceEvents.onHurt`, which reads `fallDistance`. That's why the add-on only has to raise the maid's `fallDistance` before TT's handler runs, which is what `LittleMaidMace` does now. Without `MaceApi` (an older TT), the add-on falls back to damage only and skips the effects.

### Village & Pillage (VillagerBackport, since 2.7.6, commit 27301d5)

| File | What it is | Moves? |
|---|---|---|
| `compat/LittleMaidCompat.java` | adds `villagerbackport:crossbow` to the `Archer:Bow` triggers | **Moves** |
| `VillagerBackport.java:199` | the install call | removed |
| `crossbow/ItemCrossbow.drawNeeded` | any `FakePlayer` loads at any draw | **Stays.** It's generic fake-player behavior (deployers, auto-users), not maid code. The javadoc wording gets neutral. |
| `selftest/LittleMaidSelfTest.java` (113 lines) and its runner entry | crossbow trigger test | **Moves.** V&P keeps a FakePlayer crossbow test. |
| `docs/curseforge/CHANGELOG.md:65` | text | stays as history |

No other repo (Core, UA, Buzzy Bees, Nether Update, C&C, Wild Update, T&T, Game Drops) has maid code.

### Without breaking worlds or configs

- **Worlds:** no maid code registers anything, so nothing is missing when it goes. Each maid's saved trigger overrides (`lmreengaged:MODETRIGGER`) name items by registry name. The mace and crossbow items stay in TT and V&P, so those entries still resolve.
- **Overlap while old jars exist** (the friend has TT 1.1.2 now):
  - The add-on checks for `com.exiledradio.trickytrialsbackport.mace.LittleMaidMace` and `com.exiledradio.villagerbackport.compat.LittleMaidCompat`.
  - If one is present, it logs "Tricky Trials still handles maid maces; update it" and skips its own copy of that feature.
  - Adding a trigger is idempotent (`containsKey`), so only the smash events need this guard.
  - No double smash, no double knockback.
- **Config:** a changed `@Config` never reaches installed instances (`feedback_forge_config_defaults_dont_migrate`).
  - On first start, if `config/maidcompanions.cfg` doesn't exist yet, the add-on reads `mace.littleMaid.*` from `config/trickytrialsbackport.cfg` and copies the values.
  - TT drops the section. Forge leaves the orphaned keys in the old file, which is harmless.
- **Release order:**
  1. Maid Companions 1.0.0 ships.
  2. TT's and V&P's next builds drop the maid code, with the changelog line "LittleMaidMob support moved to Maid Companions".
  3. Under the beta rule (`feedback_beta_builds_not_released`), TT 1.1.2 is still a GitHub test build. The removal can go into the 1.1.2 jar in place, or into 1.1.3. The user decides.
- **Core update notices:** whether the add-on appears in Core's `Family.java` / `updates/*.json` is the user's call. It isn't a backport.

---

## 3. Idea catalog

**Hook key:**
- **P**: a new job via the plugin API (`EntityModeBase`)
- **T**: add items to an existing job's triggers
- **E**: Forge events on the maid or her avatar, or a server tick handler over maids
- **R**: reflection into LMR fields
- **X**: a mixin (MixinBooter, late loader); last resort

**Effort:** S is about a day, M a few days, L a week or more. **Needs:** the family mods are always optional; "vanilla" means nothing extra.

### Combat

| Idea | Player sees | Hook | Effort | Risk | Needs |
|---|---|---|---|---|---|
| **Mace fencer** (moved) | a fencer with a mace; 25% of hits smash as if from 3 blocks | T + E (+ TT `MaceApi`) | S (port) | low, already tested | TT |
| **Crossbow archer** (moved) | an archer with a crossbow loads as she draws and fires next shot | T | S (port) | low | V&P |
| Mace pickup | a fencer picks up a dropped mace like a sword | E: a tick handler pulls nearby matching drops into her inventory, no ASM | S | low | TT |
| **Spear lancer** | holding a spear: a charge attack on targets 4+ blocks away, a jab up close | P (new `Lancer` job) + E | M | med (the charge needs her move speed boosted briefly) | TT 1.21.11 spears |
| Trident thrower | holding a trident: throws it at range and it returns (Loyalty) or she fetches it; Riptide in rain | P (`Harpooner`) | M | med (thrown entity owner = avatar) | UA |
| **Shield bearer** | a shield in her offhand blocks frontal hits and raises when a creeper is near | E (`LivingAttackEvent` on the maid: angle check, cancel, durability) | S | low | vanilla |
| Wind charge support | archer/fencer throws wind charges to knock mobs off the master or break falls | E/P | M | low | TT |
| Potion combat | throws splash Harming at undead and Healing at the master; drinks Fire Resistance in lava | extends the Healer job via E, or a P `Alchemist` | M | low | vanilla |
| **Bodyguard / guard stance** | "guard me" (whistle item): she targets anything that hurts or is attacked by the master, never strays past 8 blocks, returns when the fight ends | P (`Guard`) or E on `LivingAttackEvent` setting her target | M | med (target-selection feedback, `feedback_ai_mutex_hides_bookkeeping`) | vanilla |
| Totem guardian | a maid holding a Totem pops it when the master would die and loses it | E (`LivingDeathEvent` on the master) | S | low; check balance | vanilla |
| Raid defender | maids in freedom mode near a village fight raiders and won't hit villagers or iron golems | E (target filter) | S | low | V&P raids |
| Ranged ammo variety | tipped and spectral arrows, fireworks in crossbows | T/E | S | low | V&P |

### Gathering

| Idea | Player sees | Hook | Effort | Risk | Needs |
|---|---|---|---|---|---|
| **Collector (allay-like)** | holding a bundle, she sweeps drops and XP within 8 blocks of the master. A note or item frame shown to her filters what she keeps. XP is stored and paid back on interact. | P (`Collector`) | M | low | TT bundle (or vanilla fallback: any item set by config) |
| **Mining buddy** | holding a pickaxe and following, she mines the rest of an ore vein the master started and the cobble around a tunnel face, placing torches with the TorchLayer logic | P (`Miner`) + E (`BlockEvent.BreakEvent` from the master) | L | high (griefing; needs ownership/claim respect and a whitelist of ores and stone) | vanilla; C&C deepslate ores |
| Brushing archaeologist | holding a brush, she brushes suspicious sand and gravel nearby and loot drops for the master | P (`Archaeologist`) | M | med (T&T block API) | T&T |
| **Harvest everything** | farmers also harvest berries, cocoa, nether wart, melons, pumpkins, glow berries and sweet berries, and replant | P (`Harvester`, a hoe plus a seed-bag trigger) or E alongside Farmer | M | low | V&P berries, C&C glow berries, Nether Update |
| Beekeeper | holding a glass bottle or shears, she harvests full hives (bottles or shears) with a campfire under them, and never angers bees | P (`Beekeeper`) | M | low | Buzzy Bees, V&P campfire |
| Angler+ | uses the Lure/Luck enchantments, fishes from boats; UA fish buckets | extend Angler via E | S | low | UA |
| Shepherd+ | the Ripper also milks cows, collects eggs, and shears mooshrooms/snow golems | E | S | low | vanilla |
| Lumberjack+ | knows modern logs (cherry, mangrove, pale oak, crimson/warped stems) via LMR's `lj_log_block_ids` config defaults | config + T | S | low | family woods |
| Sniffer handler | leads a sniffer and collects the seeds it digs up | E | M | med | T&T |

### Utility

| Idea | Player sees | Hook | Effort | Risk | Needs |
|---|---|---|---|---|---|
| **Quartermaster (restock the player)** | while she follows, if the master's torches, arrows, food, building blocks or rockets fall below a threshold in the hotbar, she tops them up from her inventory, with a chat line or sound | E (server tick over contracted following maids) | S/M | low (only moves items between two inventories, both server-side) | vanilla |
| **Porter to any storage** | the porter and freedom maids deposit into barrels, shulker boxes, Sophisticated Storage/Backpacks, Iron Chests and any `IItemHandler` | E (cancel `ItemPutChestEvent` for non-chest targets) + P (`Porter+` that searches `IItemHandler` tiles) | M | med (LMR's porter is chest-only internally) | V&P barrel, Sophisticated Storage |
| Restock from chests | a maid at a "supply chest" (shown with a stick) refills her own torches, arrows, sugar and food before following | P/E | M | low | vanilla |
| Sorting maid (copper golem style) | in freedom mode, she moves items from an input chest to chests that already hold the same item | P (`Sorter`) | M | med (performance: cap scans per tick) | vanilla; TT copper chests as input |
| Backpack maid | equip a Sophisticated Backpack on her back: a bigger inventory (render layer) | E + client layer + R into the backpack capability | L | high (two mods' inventories) | Sophisticated Backpacks Legacy |
| Light keeper | the TorchLayer also uses lanterns, soul torches, sea pickles and glow lichen, and replaces broken lights in her home area | T + config | S | low | V&P lanterns, Nether Update soul torch |
| **Modern cooking** | the cook uses smokers (food only), blast furnaces (ores only) and campfires (raw meat) | E/P (route each item by recipe type) | S/M | low; first verify the current behavior with a smoker | V&P |
| Brewer+ | the Pharmacist brews from a config "recipe list", e.g. keeps 3 Healing II ready | extend via E | M | low | vanilla |
| Composter | freedom maids compost surplus seeds and saplings and take the bonemeal to the farmer | P/E | S | low | V&P composter |
| Rancher | holding wheat, seeds or carrots, she breeds pens to a cap (config, default 10 per type) and feeds babies | P (`Rancher`) | M | low; the cap stops lag farms | vanilla; Buzzy Bees bees (flowers) |
| Merchant maid | given emeralds, she trades with a chosen villager for a chosen offer and brings the result to the porter chest | P | L | high (trade GUI-less API, V&P restock rules) | V&P |
| Repair maid | uses a grindstone to strip curses for XP, or an anvil to combine damaged tools with materials | P | M | med | V&P grindstone |
| Piglin barterer | in the Nether, given gold, she barters with piglins and collects the drops | P/E | M | med | Nether Update |

### Exploration

| Idea | Player sees | Hook | Effort | Risk | Needs |
|---|---|---|---|---|---|
| **Follow through portals** | contracted following maids within 16 blocks go through the Nether/End portal with the master (config: all following maids, or only the ones within range) | E (`PlayerChangedDimensionEvent`, server: `changeDimension` per maid, re-sync the avatar) | M | **high**: avatar FakePlayer world, LMR's `onWarp`, chunk loading. A key test target. | vanilla |
| Rides along | the maid sits on the master's horse/camel/strider/happy ghast as a passenger, and sits in boats | E (`startRiding` on dismount/interact) | M | med (LMR riding code is commented out) | T&T camel, NU strider, GD happy ghast |
| Elytra follow | if the master flies with an elytra and she has one, she glides or teleports to them on landing | E | M | med | vanilla |
| Locator bar dots | each contracted maid shows as a colored dot on the locator bar | E + TT locator API (if public) | S | low | TT locator bar |
| Swim and breathe | Respiration/Turtle Shell helmets and conduits work on her; she follows underwater | E | S | low | UA |
| Spyglass scout | a "scout" maid on high ground marks hostiles on the HUD | P + client | L | med | C&C spyglass |
| Waystone/teleport follow | maids follow Waystones, RFTools and `/tpa` teleports in the same dimension | E (`EnderTeleportEvent`, position-jump detection) | S | low | — |

### Base defense

| Idea | Player sees | Hook | Effort | Risk | Needs |
|---|---|---|---|---|---|
| **Patrol** | a stick or a set of banners marks points and the maid walks the loop, fighting what she meets | P (`Patrol`) | M | med (pathing cost, `feedback_follow_range_is_pathfinding_cost`) | vanilla |
| Alarm | a guard maid rings a nearby bell or blows a goat horn when a hostile comes near home, and sends the master a chat message | E | S | low | V&P bell, C&C goat horn |
| Raid response | when a raid starts at her home village, freedom maids gather at the bell | E (V&P raid events) | S | low | V&P raids |
| Wall menders | she replaces broken blocks in a marked area from a chest (creeper repair) | P | L | high (block state snapshots, griefing rules) | vanilla |

### Progression

| Idea | Player sees | Hook | Effort | Risk | Needs |
|---|---|---|---|---|---|
| **Job skills from levels** | each job gets perks at levels 10/20/30 (fencer: crit chance; farmer: bonemeal; porter: a bigger carry radius), listed in her GUI tooltip | E (`MaidLevelUpEvent`) + saved per-maid NBT (our capability) | M | low | vanilla |
| Gear tiers | her armor gives real stats; enchantments on her weapon work through the avatar (check what already works) | test first; E | S | low | vanilla |
| Training sugars | special sugars (`IItemSpecialSugar`) give XP, buffs or temporary skills | own items | S | low | vanilla |
| Bond | the contract length and her bonus stats grow with time spent near the master | E | S | low | vanilla |

### Pack-maker hooks

| Idea | What the pack maker gets | Effort |
|---|---|---|
| **Config** | per-feature on/off and numbers. Forge `@Config`; Core's settings screen when Core is installed. | S |
| **Data-driven jobs** | `config/maidcompanions/jobs/*.json`: a job = a trigger list (item ids, ore dict), behaviors from our palette (`collect`, `deliver`, `harvest`, `guard`, `patrol`), area, priority, perks. Same pattern as TT's trial-chamber pack JSON. Checked on server start, with errors logged with file and line. | M |
| **CraftTweaker** | `mods.maidcompanions.Jobs.addTrigger("Fencer", <item>)`, `Sugars.add(<item>, heal)`, `Skills.set(job, level, perk)`. The same zenscript style as Core's `docs/CRAFTTWEAKER.md`. | M |
| Public API + events | `MaidCompanionsApi`, `MaidJobEvent`, `MaidRestockEvent` and `MaidDimensionFollowEvent` (all cancelable) for the pack's own scripts and mods | S |
| **Guide** | `docs/GUIDE.md`: each job, its trigger, examples, LMR's own config keys (`Trigger.ItemIds` and so on) and the JSON format. An in-game book is optional (Patchouli if present). | S |

---

## 4. Architecture

- **Mod:**
  - `@Mod(modid="maidcompanions", name="Maid Companions", dependencies="after:lmreengaged;after:trickytrialsbackport;after:villagerbackport;after:backportcore;…")`.
  - LMR is a **soft** dependency: without it, the mod logs one line and does nothing, so packs can leave it installed.
  - Jobs live in a `@LittleMaidPlugin(modid="lmreengaged")` class, so LMR alone triggers class loading.
- **Builds:**
  - Compile against a **deobf (dev) jar** of FirisPatch fp.058 and LMLibrary built from source, with plain `compile`/`provided` and no `flatDir` deobfCompile (`feedback_flatdir_shadows_deobfcompile`). Not shipped.
  - Forge 14.23.5.2847 (`project_forgegradle_2847_ceiling`), FG2.3, the same Gradle layout as the backports.
  - Check that `reobfJar` really ran (`feedback_reobfjar_silently_skips`).
- **Optional integrations:** one class per mod in `compat/<modid>/`, reached only after `Loader.isModLoaded`, and only through a call that names no type from that mod.

  | Mod | Used for |
  |---|---|
  | TT | `MaceApi`, spear, wind charge, bundle, locator bar |
  | V&P | crossbow, barrel, smoker/blast furnace/campfire, composter, bell, raids, berries |
  | UA | trident |
  | Buzzy Bees | hives |
  | T&T | brush, camel |
  | C&C | glow berries, goat horn, deepslate ores |
  | NU | strider, soul torch, piglins |
  | Wild Update | — |
  | Game Drops | happy ghast |
  | Sophisticated Storage/Backpacks Legacy | storage targets, backpack layer |

  For items alone, registry names are enough (`trickytrialsbackport:mace`) and need no class link.
- **Client/server split** (`feedback_sided_class_verification_crash`, `feedback_sideonly_calls_kick_on_servers`):
  - All job logic is server-side.
  - Client code (render layers via `RendererLittleMaidAddLayerEvent`, any HUD) lives in `client/`, reached through `ClientSetup.init()` with no client types in signatures.
  - Run `tools/sideonly_scan.py` before every release.
  - Every phase ends with a dedicated-server boot.
- **Hook ladder:** config/triggers → plugin jobs → Forge events → reflection → mixin (never in the MVP).
  - If a mixin is ever needed (Fencer pickup is the only candidate so far, and the tick handler avoids it), it goes through MixinBooter's late loader (`feedback_late_register_cross_mod_mixins`).
  - It would be opt-in, and we'd check whether it makes the add-on a "remix" under LMR's license.
- **Saved data:**
  - Per-maid state goes in a Forge capability on `EntityLittleMaid`, saved under `maidcompanions:*`. If our mod is removed, LMR ignores the keys.
  - Our jobs' own NBT goes through `EntityModeBase.read/writeEntityToNBT`.
  - Removing the add-on while a maid is in one of our modes: LMR falls back to its default mode. Verify this in Phase 1.
- **Config and settings:**
  - Forge `@Config` (`maidcompanions.cfg`). Category classes extend Object (`feedback_forge_config_category_extends_object`).
  - With Backport Core installed: `BackportSettings.register("maidcompanions")` (Core's settings screen, `docs/SETTINGS.md`), called from a Core-only class.
  - Without Core: Forge's `GuiFactory`.
- **Lang:**
  - 18 languages with the family tool (`tools/lang/build_langs.py` + `langs.json`, `reference_backport_lang_tool`).
  - Mod names stay untranslated (Rule 3). The mod needs `pack.mcmeta` (`feedback_lang_pack_format_2_adapter`).
  - Recommended: the friend may want Japanese and Chinese most, given the maid audience.
- **Self-test and rig:**
  - A `selftest` source set like TT's, run with `-Pselftest=all` (`feedback_selftest_flag_needs_value`).
  - Suites: `mace` (moved), `crossbow` (moved), then one suite per job. Each contracts a maid (`setFirstContract`), sets her hand slot plus `maidInventory.markDirty()`, and ticks `maid.onUpdate()` with 32 loaded blocks (`reference_littlemaid_internals`).
  - Dev runs need FirisPatch + LMLibrary in the class path. Mixin-based family jars may need the DeobfJar setup (`feedback_dev_run_srg_mixin_mods`).
  - Test rigs:
    - `G:/VBPTest/maidcompanions`: a dedicated server with LMR + TT + V&P + Core, its own port.
    - A Cleanroom client in the Backport Showcase for play-testing.
  - Delete the test world when jars change (`feedback_dev_server_missing_blocks_prompt`). Kill test servers by PID (`feedback_kill_test_servers_by_pid`).
- **Repo layout:**
  - `Workspaces/MaidCompanions/` (this folder): `src/main`, `src/selftest`, `docs/` (GUIDE, CRAFTTWEAKER, JOBS_JSON), `docs/curseforge/` (DESCRIPTION, CHANGELOG), `tools/lang`, `LICENSE` (MIT), and a `README` that credits LMR and links its license.
  - Copy the family Gradle skeleton.

---

## 5. Roadmap

| Phase | Version | Contents | Done when |
|---|---|---|---|
| 0 | — | Ask the friend: which maid mod and build, which modpack mods, which helpers matter most. User approves the name, license and repo. | answers in hand |
| **1: MVP** | 1.0.0 | Skeleton (Gradle, dev jars of LMR, config, lang, selftest, rig). **Moved:** the mace fencer (with `MaceApi` in TT and a fallback without it) and the crossbow archer, including the overlap guard and the TT config import. **New:** follow through portals, Quartermaster, Collector, Porter to any storage, Field medic. Guide v1. | selftest all green on the dev server; release jar boots on the dedicated rig with LMR only, with LMR + TT 1.1.2 (guard stands down), and with neither; a play-test in the client |
| 1b | TT 1.1.2/1.1.3, V&P next | Remove the maid code from TT and V&P, add `MaceApi` to TT, update changelogs/descriptions, update Core notices if the user wants | both mods' selftests green; a world with maces/crossbow maids loads fine |
| **2: professions** | 1.1.0 | The user's list (2026-12-09), detailed in section 7: Harvester, Rancher, Beekeeper, Archaeologist, Sorter, Lancer, Harpooner, Guard, Patrol, Miner, Merchant | one selftest suite per job, all green on the dev server and on the rig with and without each optional mod |
| 3: combat extras | 1.2.0 | Shield bearer (unless Guard takes it), Wind charges, Potion combat, Totem guardian, Raid defender, Mace pickup | per-job selftests |
| 4: home extras | 1.2.x | Modern cooking, Composter, Light keeper, Restock from chests | — |
| 5: progression and pack tools | 1.3.0 | Job skills from levels, training sugars, Bond, **data-driven jobs JSON**, **CraftTweaker**, public API/events, guide v2 | a pack example folder in `docs/examples` |
| 6: exploration | 1.4.0+ | Rides along, Elytra follow, Locator bar dots, Alarm, Repair, Backpack maid; a Touhou Little Maid adapter if the friend needs it | — |

---

## 6. Decisions for the user

1. **Name:** ~~"Maid Companions" (`maidcompanions`)?~~ **Approved 2026-11-30.** The modid is permanent once released.
2. **License:** ~~MIT, GitHub `ExiledRadio/MaidCompanions`?~~ **Approved 2026-11-30: MIT, GitHub repo `ExiledRadio/MaidCompanions`.** We never copy LMR code into it.
3. **CurseForge:** list it? If so, rewards off (LMR's non-commercial clause)? Or GitHub-only for the friend?
4. **TT removal timing:** in the 1.1.2 test jar in place, or in 1.1.3?
5. **Family listing:** in Core's update notices and settings screen list, or kept separate?
6. **For the friend:** which maid mod and version, and the top 3 helpers they want first. The MVP five above are my pick.

---

## 7. Phase 2: professions (1.1.0)

The user's list, 2026-12-09. Eleven new jobs, built one at a time, each in its own commit with its own selftest suite.

### Rules every profession follows

- **A job is an `EntityModeBase`** in `lmr/jobs/`, registered by `CompanionsPlugin.registerLittleMaidMode` behind its own `ModConfig.<job>.enabled` switch (`@RequiresMcRestart`).
  - `init()` registers the trigger selector (`"<Job>:Trigger"`) with `ModeTriggerRegisterHelper.register`, filled from the job's `triggers` config list, so LMR's own `Trigger.ItemIds` can add more.
  - `addEntityMode` calls `owner.addMaidMode(MODE, {defaultMove, defaultTargeting})` and adds the job's own goals. That is the only safe moment to add goals (`feedback_ai_task_list_concurrent_modification`).
  - `changeMode`/`setMode`/`getNextEquipItem`/`isTriggerItem` follow the Collector's pattern. Priorities 6520-6620, never "xx00".
  - Job state saves through `write/readEntityToNBT` under `maidcompanions:<job>`.
- **Optional mod absent: the job is not registered at all.** The plugin checks `Loader.isModLoaded(<modid>)` and, for safety, that the mod's class is present (`Class.forName(name, false, loader)`). No trigger, no mode string, nothing in her GUI. A maid saved in that mode falls back to LMR's default job when the world loads (Phase 1 checked this).
- **The optional mods' code is reached only by reflection or registry name**, cached once per class, as `MaidMace` reaches Wind Burst. No compile dependency on any backport. One `compat/<Mod>Reflect` class per mod, and a failed lookup logs one warning and disables just that job.
- **She works through her avatar** (`maidAvatar`, an `EntityPlayerMP`): item use, block breaks and right-clicks go through it. Claim and protection mods then see a fake player and can refuse, and other mods' item hooks run.
- **Searching:**
  - Jobs on blocks at her feet (crops, berries) use LMR's own block search (`isSearchBlock`/`checkBlock`/`executeBlock`, run by `EntityAILMFindBlock`). It scans about 9 blocks around her, at her level and one up and down.
  - Jobs on blocks that are often higher or farther (hives, suspicious sand, chests) run their own goal on **mutex 0**, steering the navigator themselves (`EntityAILMFindBlock` starves mutex-3 goals), with scans capped per tick (one column slice every few ticks, not a full cube).
- **Where she works:** in freedom mode, around her home position, like LMR's Farmer. While following, the non-combat jobs only work within 8 blocks of her master and give up when the master moves on.
- **Output:** what she gathers goes into her inventory. Phase 1's porter empties a full inventory into any container. The quartermaster keeps working.
- **Lang and config:** every job gets config keys and lang lines for all 19 languages through `tools/lang`.
- **Selftest:** one suite per job in `src/selftest`, registered in `SelfTestRunner`. Each suite checks that the trigger makes the job, that the job does its work in a built test area, and, for optional jobs, that it is not registered when its mod is missing (the "LMR only" rig run).

### The professions

| # | Job (mode) | Trigger (hand slot) | What she does | Needs; without it | LMR hooks |
|---|---|---|---|---|---|
| 1 | **Harvester** (an upgrade to LMR's Farmer, not a new job) | a hoe, as for any Farmer | Harvests what Farmer can't: ripe cocoa (replanted on its log with one of its beans), nether wart at age 3 (replanted), melons and pumpkins a stem points at (the stem stays; placed ones are left), and picked plants, right-clicked as a player does: V&P's (or Future MC's) sweet berry bush and C&C's glow berry vines, plus any block on `harvester.pickBlocks`. | vanilla; the picked plants only exist with V&P, Future MC or C&C and are looked up by registry name | `FarmerHarvest`, a goal added to every maid in `CompanionHooks` that only runs in "Farmer" mode |
| 2 | **Rancher** | a lead (`minecraft:lead`) | Breeds the animals around her: for each type, if fewer than `rancher.cap` adults (default 10) are within 16 blocks and two are ready, she feeds both from her inventory (`EntityAnimal.isBreedingItem`, `setInLove(avatar)`). She also feeds babies to grow them. Never breeds tamed pets, maids or villagers. Modded animals that use `isBreedingItem` work too. | vanilla | own goal (mutex 0) |
| 3 | **Beekeeper** | a glass bottle (`minecraft:glass_bottle`; the Pharmacist's trigger is a water bottle) | Walks to full hives and nests (`BlockBeehive.honeyLevel == 5`) within 16 blocks and fills a bottle. With shears in her inventory and no bottles, she shears for 3 honeycombs (`BlockBeehive.dropHoneycomb`) instead. Then she resets the hive with `takeHoney`. By default only hives with a campfire below (`TileEntityBeehive.isSedated`), as for a player; `beekeeper.needsCampfire=false` lets her calm them anyway. | **Buzzy Bees Backport**; not registered without it | own goal (mutex 0), reflection on `BlockBeehive`/`TileEntityBeehive` |
| 4 | **Archaeologist** | a brush (`trailsandtalesbackport:brush`, by `ItemBrush` class) | Finds suspicious sand and gravel within 12 blocks (8 up and down), stands next to it, faces it, and brushes: `TileSuspicious.brush(time, avatar, face)` every 10 ticks, as the brush item does, with its sound. The loot drops and she collects it. The brush takes durability. | **Trails & Tales Backport**; not registered without it | own goal (mutex 0), reflection on `TileSuspicious` |
| 5 | **Sorter** | a chest (`minecraft:chest`, and TT's copper chest item) | The copper golem's job (TT's `CopperGolemTransport`), from **an input container you show her**: sneak-right-click a container while holding a chest, and your nearest Sorter maid within 16 blocks takes it as her input (the chest isn't placed; she says so on the action bar). She takes up to 16 of the first stack, walks to the nearest chest or trapped chest within 32 blocks (8 up and down) that is empty or already holds that item, and puts it in. She stands at each chest about 3 s with its lid open, remembers 10 chests she tried, and rests 7 s when nothing fits. She never takes from output chests. The input is saved on her. | vanilla | own goal (mutex 0), `PlayerInteractEvent.RightClickBlock`; `IItemHandler` for modded inputs |
| 6 | **Lancer** | a spear (any TT `ItemSpear`, all tiers) | A melee fighter. On a target 4+ blocks away she charges: a short speed boost, then TT's charge hit (`SpearAttacks.startCharge`, `stab`). Up close she jabs (`SpearAttacks.jab`). Same friendly-fire rules as the mace (never the master, other maids or pets). | **Tricky Trials Backport** with spears; not registered without it | `aiAttack` on, own charge goal, reflection on `SpearAttacks` |
| 7 | **Harpooner** | a trident (`updateaquaticbackport:trident`, by `ItemTrident` class) | Ranged: at 5-20 blocks she throws it (a UA `EntityTrident` thrown by her avatar, 8 damage, with its enchantments). With Loyalty it returns; without, she walks to pick it up before throwing again, and melees with it meanwhile. Riptide tridents are only used in water or rain. | **Update Aquatic Backport**; not registered without it | own ranged goal, reflection on the `EntityTrident` constructor |
| 8 | **Guard** (a stance, not a job) | **a shield in her offhand**, on any fighting job (Fencer, Bloodsucker, Archer, Lancer, Harpooner, mace) | A bodyguard: she raises the shield against hits from the front (cancels them, the shield takes durability), attacks whatever hurts her master or is hit by her master, never strays more than 8 blocks from them, and comes back when the fight ends. | vanilla | Forge events (`LivingAttackEvent`, `LivingHurtEvent`) + a goal added to every maid that only runs with the stance |
| 9 | **Patrol** (a stance, not a job) | **a banner in her offhand**, on any fighting job, in freedom mode | She walks a loop of points around her home (radius `patrol.radius`, default 12, inside her home distance), pausing at each, and fights hostiles she meets, then returns to the loop. Paths are short hops so pathfinding stays cheap (`feedback_follow_range_is_pathfinding_cost`). | vanilla | a goal added to every maid that only runs with the stance |
| 10 | **Miner** ("mining buddy") | a pickaxe (`ItemPickaxe` class) | While following, when her master breaks an ore (ore dictionary `ore*`, plus `miner.ores`), she mines the rest of that vein: connected blocks of the same ore within 16 blocks of it, at most `miner.maxVein` (default 32), if her pickaxe's harvest level allows. Each break goes through her avatar (claims can refuse) and wears the pickaxe; she stops before it breaks. She lights dark spots (light < 8) on her way with torches from her inventory. She never touches stone or builds while following. **Strip mining (built 2026-12-10):** see "Miner: strip mining" below. | vanilla; C&C deepslate ores count via the ore dictionary | `BlockEvent.BreakEvent` from the master + own goal |
| 11 | **Merchant** ("sells her surplus") | emeralds (`minecraft:emerald`) | Finds villagers within 16 blocks and sells them what she carries: for each offer that buys an item she has (and pays emeralds), she trades through the villager's `MerchantRecipeList` with no GUI (`getRecipes(avatar)`, `useRecipe`), as a player would, so the villager's stock and restock rules apply (V&P's too). She never sells her sugar, cake, her trigger, or what her job needs (her weapon, arrows, seeds a Farmer plants). The emeralds go into her inventory and on to the porter. | vanilla; V&P villagers work the same | own goal (mutex 0) |

### Build order

Simple block jobs first, so the shared search/walk/act code is settled before the combat jobs; the jobs that wait on the user's answers go last.

1. Harvester (shared block-job helper, berries by class name)
2. Rancher
3. Beekeeper (first reflection-only optional job)
4. Archaeologist
5. Sorter
6. Lancer
7. Harpooner
8. Guard
9. Patrol
10. Miner
11. Merchant

Each is one commit: job class, config, lang (19 languages), selftest suite, a changelog line under 1.1.0, and `docs/GUIDE.md`. The rig runs each suite with LMR only and with the optional mod installed before the commit.

### Decisions made (2026-12-09)

The user chose:
- Harvester: an upgrade to LMR's Farmer.
- Sorter: the input is the container you show her; the trigger is a chest.
- Guard: a shield stance.
- Patrol: a banner stance that circles her home.
- Miner: a mining buddy.
- Merchant: sells her surplus.

### Miner: strip mining (requested 2026-12-09, built 2026-12-10)

The user asked: "I want the miner to be able to strip mine too at a set y level". Their answers:

- **Setting the level:** sneak-right-click her with a pickaxe where the tunnel should start. She strip mines at that Y, in the direction you face. No new item, GUI or command. Doing it again moves the start; sneak-right-clicking her with an empty hand (or taking her pickaxe) stops it.
- **Layout:** a branch mine. A 2-high, 1-wide main tunnel straight ahead, with 1x2 side branches to both sides every 3 blocks, each `miner.branchLength` long (default 16). The main tunnel runs up to `miner.tunnelLength` (default 64).
- **Output:** she keeps ores and valuables (anything the ore dictionary calls `ore*`, or that drops a gem, dust or raw ore) and leaves cobblestone, stone, deepslate, dirt and gravel behind. She vein-mines any ore she uncovers, as the mining buddy does. The porter carries her finds to a chest.
- **Lighting:** a torch on the main tunnel's wall every 8 blocks, from her inventory. With no torches left, she stops and tells you.
- **Rules carried over from the mining buddy:** every block is broken through her avatar (claims can refuse), and her pickaxe wears and she stops one use short of breaking it. She never digs into lava or water: she stops at a block that touches a fluid and blocks it off with cobblestone if she has some. She never digs straight down or up. Strip mining is a freedom-mode task: she leaves her master to do it and goes home when done.
- **Decided while building:** she stops when every main slot is full. She tells her master in the action bar when she starts, and in chat when she stops and why (done, pickaxe worn, full, out of torches, water or lava ahead, can't dig on, stopped). Uncovered ore counts within 3 blocks of the tunnel. She also gives up on a branch at blocks she can't break (bedrock, ore her pickaxe can't harvest, a claim) or after 8 breaks in one spot (falling gravel); in the main tunnel those end the strip mine. Taking her pickaxe or setting her back to follow stops it. Self-test `stripmine`.

### Lang

Each commit adds the English config names. The 18 translations are written for the same commit through `tools/lang` (`todo`, then `build` must pass).
