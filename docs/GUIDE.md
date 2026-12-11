# Maid Companions guide

For players and pack makers. Every helper works with LittleMaidReengaged FirisPatch 9.3.8. Settings are in `config/maidcompanions.cfg`, or in game under Mod Options (Backport Core's settings screen when Core is installed).

A maid is **following** you when she is contracted to you, not waiting (sitting), and not in freedom mode. A maid in **freedom** mode works on her own around her home spot.

To switch freedom mode on or off, right-click her with a feather. She shows hearts when it goes on and smoke when it goes off. Her home spot is wherever she stands at the moment it goes on. To move her home, feather her off, walk her to the new spot, and feather her on again. Every station job (Harvester, Rancher, Beekeeper, Archaeologist, Sorter, Miner, Merchant, Patrol, and the maids a Porter fetches from) works around that spot.

## Follow

Maids following you within 16 blocks (`follow.range`) go with you when you change dimension: Nether portals, End portals (`follow.end`), commands, other mods' teleporters. They arrive next to you with their job, contract and inventory.

They also follow a long jump inside one dimension (more than 48 blocks in one tick: a waystone, `/home`, `/tp`), and your respawn after death.

## Quartermaster

Every 2 seconds, a maid following you within 8 blocks (`quartermaster.range`) checks your hotbar and offhand. A stack at 8 or fewer (`quartermaster.threshold`) gets topped up from a matching stack in her inventory: the same item, damage and NBT.

What she tops up is yours to pick: whatever is in her first 4 inventory slots (`quartermaster.pickSlots`). Put cobblestone, torches and steak there and she keeps exactly those coming, from all the stacks she carries. Her sugar and cake don't count.

With nothing in those slots, she tops up what is on the `quartermaster.items` list:

| Entry | Means |
|---|---|
| `#torch` | any block that gives light |
| `#arrow` | arrows, including tipped and spectral |
| `#food` | any food |
| `#block` | any other placeable block |
| `#firework` | firework rockets |
| `minecraft:cobblestone` | one item |
| `minecraft:wool:14` | one item with one damage value |

She never hands over sugar or cake (her contract), arrows while she is an archer, or light blocks while she is a torch layer.

## Collector (job)

Put a bundle from Tricky Trials Backport (any color), or a hopper, in her hand slot. She becomes a Collector. What the bundle holds stays in it; take the bundle back out of her hand slot and everything is still there.

- she follows you and picks up every drop she can reach;
- she takes experience orbs within 10 blocks (`collector.range`); the experience goes to you, or to her own level with `collector.experienceToMaster=false`;
- she doesn't fight.

Other trigger items: `collector.triggers`, or LittleMaidReengaged's own `Trigger.ItemIds` config with `collector:modid:name`.

## Harvester (Farmer upgrade)

LittleMaidReengaged's Farmer (a hoe in her hand) only tills, sows and reaps wheat-like crops. With this mod she also harvests, within 8 blocks of her (`harvester.range`):

- ripe cocoa pods, replanted on their log with one of the beans;
- ripe nether wart, replanted;
- melons and pumpkins that grew from a stem; the stem stays, and ones you placed yourself are left alone;
- plants picked with a right-click: sweet berries (Village & Pillage Backport or Future MC) and glow berries (Caves & Cliffs Backport). `harvester.pickBlocks` adds more, as `modid:name`. Ripe means a `berries` property that is true, or an `age` property at its top or one below.

She works around her home in freedom mode, or within 8 blocks of you while following. Each harvest goes through her as a player would, so claim mods can stop her. What she harvests goes into her inventory, and the porter stores it.

## Rancher (job)

Put a lead in her hand slot (`rancher.triggers`). She becomes a Rancher and looks after the animals within 16 blocks (`rancher.range`) of her work area:

- With the food an animal breeds on in her inventory (wheat for cows and sheep, carrots for pigs, seeds for chickens, and whatever a modded animal takes), she walks to two grown animals of one kind that are ready and feeds them, so they breed.
- She only breeds a kind while fewer than 10 grown animals of it (`rancher.cap`) are near her, so pens don't fill up and lag.
- She feeds young animals so they grow up faster (`rancher.feedYoung`).
- She never feeds tamed pets or other maids.
- The porter leaves the feed in her inventory.

## Beekeeper (job, Buzzy Bees Backport)

Put a glass bottle in her hand slot (`beekeeper.triggers`). She becomes a Beekeeper and looks for full beehives and bee nests within 16 blocks (`beekeeper.range`), up to 8 blocks above her:

- She fills a glass bottle from her inventory with honey. The bottle in her hand is only used when she holds two or more, so she stays a beekeeper.
- With no spare bottles, she shears 3 honeycombs off with shears from her inventory, and the shears wear.
- Like a player, she only takes honey from a hive with a lit campfire up to 5 blocks below it. With `beekeeper.needsCampfire=false` she takes it from any full hive; the bees come out but never turn on anyone.
- The porter leaves her bottles and shears.

Without Buzzy Bees Backport the job doesn't exist, and a glass bottle picks no job.

## Archaeologist (job, Trails & Tales Backport)

Put a brush in her hand slot. She becomes an Archaeologist and looks for suspicious sand and gravel within 12 blocks (`archaeologist.range`), 4 up and down. She stands next to each one and brushes it as a player does, from the side facing her. What it held drops and she takes it, and each block she finishes wears the brush by one. Her finds go to the porter.

Without Trails & Tales Backport the job doesn't exist.

## Sorter (job)

Put a chest in her hand slot (a chest, trapped chest, or a Tricky Trials copper chest). She becomes a Sorter. Then show her where to take from: hold a chest yourself, sneak, and right-click the container she should empty. Your nearest Sorter maid within 16 blocks takes it as her input, and the action bar says so.

She takes up to 16 of the first stack in the input that has somewhere to go and carries it to the nearest chest within 32 blocks (`sorter.range`), 8 up or down, that already holds that item, or, if none does, the nearest empty one. She opens each chest she works at, lid and all. Copper chests count. A chest with no room is skipped for 5 minutes. A stack with nowhere to go stays in the input, and she moves on to the next. When a chest fills on her way and nothing else fits, she puts the items back and waits a few seconds. She only takes from her input, never from other chests, and she doesn't pick up drops while sorting. She remembers her input across saves.

## Lancer (job, Tricky Trials Backport)

Put a spear in her hand slot, any tier. She becomes a Lancer and picks her targets as a Fencer does: whoever hurts her or you, then the nearest hostile. Mostly she jabs with the spear, as a Fencer fights. Every 8 seconds (`lancer.chargeCooldown`) she makes her power move, the **lunge charge**, at a foe 3 to 10 blocks off that she can see. She raises the spear for half a second (the spear's own right-click charge, with its sound), then dashes straight at the foe and runs it through. The hit does twice the spear's attack damage plus 4, with its enchantments, knocks the foe well back and throws it off whatever it rides. Any other hostile mob in her path is hit too. You, your maids and your pets never are: her charge, and every other maid's hit, passes them by.

Without Tricky Trials Backport the job doesn't exist.

## Harpooner (job, Update Aquatic Backport)

Put a trident in her hand slot. She becomes a Harpooner and picks her targets as a Fencer does. She throws at targets 4 to 16 blocks away (`harpooner.range`) that she can see, about every 2 seconds, thrown as hard as a player throws. She aims where a moving target will be when the trident arrives, and higher for the drop at range. She keeps her own trident. Each throw is a copy of it, carrying its enchantments (Impaling, Channeling) but not Loyalty or Riptide, and wears hers by one. The thrown copy can't be picked up and disappears where it lands. It flies through you, your maids and your pets. Closer than 4 blocks she fights with ordinary melee.

Without Update Aquatic Backport the job doesn't exist.

## Guard (stance)

Put a shield in her offhand while she has a fighting job: Fencer, Bloodsucker, Archer, Lancer or Harpooner. She stands guard. She carries it upright at her side. A hit from in front of her lands on the shield instead, as it would on a player's: the shield wears and the attacker is pushed back. A hit from behind gets through, and an axe can knock the shield aside for 5 seconds. She goes for whoever hurts you and whatever you hit. When a fight would take her more than 8 blocks from you (`guard.leash`), she drops it and comes back. In freedom mode there is no leash.

Without a fighting job (a Sorter, a Farmer), a shield does nothing.

## Patrol (stance)

Put a banner in her offhand while she has a fighting job (Fencer, Bloodsucker, Archer, Lancer or Harpooner). Walk her to the middle of the area to guard and right-click her with a feather: freedom mode goes on and that spot becomes her home. She patrols a loop of 8 points around her home, 12 blocks out (`patrol.radius`, always 2 blocks inside her home distance). She pauses at each point to look around. When a hostile comes near, she fights it as usual, then goes back to the loop. A point she can't reach is skipped that round.

Without freedom mode, or without a fighting job, a banner does nothing. A shield and a banner share the offhand, so she either guards or patrols.

## Miner (job)

Put a pickaxe in her hand slot, any tier. She becomes a Miner, your mining buddy. While she follows you, break into an ore and she mines the rest of that vein: every block of the same ore touching it, within 16 blocks, up to 32 blocks (`miner.maxVein`). Ores are the ore dictionary's `ore*` entries (modded and Caves & Cliffs deepslate ores included) plus any you list in `miner.ores`.

She breaks each block as you would, so claims can refuse it, Fortune and Silk Touch apply, and her pickaxe wears. She takes what drops. She skips ore her pickaxe can't harvest (diamond with a stone pickaxe), and she stops with one use left on it and tells you. Underground, give her torches and she places one wherever it's dark (`miner.torches`). She never breaks anything but the ore.

**Strip mining.** Sneak-right-click her with a pickaxe and she strip mines from where she stands, at that height, in the direction you face. She goes into freedom mode with her home at the start. She digs a 2-high main tunnel 64 blocks long (`miner.tunnelLength`), with 2-high side branches 16 blocks long (`miner.branchLength`) to both sides every 3 blocks. She keeps the ore she digs and mines any vein she uncovers within reach. Stone, dirt and gravel drop and stay in the tunnel. Give her torches: one goes on the main tunnel's wall every 8 blocks.

She never breaks a block that touches water or lava. A branch ends there, and the main tunnel stops. She also stops when the tunnel is done, her pickaxe is nearly broken, her inventory is full, or she runs out of torches, and tells you why in chat. Then she walks back to her home. Sneak-right-click her with an empty hand to stop her early. Taking her pickaxe or calling her back to follow you stops her too.

## Merchant (job)

Put emeralds in her hand slot. She becomes a Merchant and sells what she carries to villagers within 16 blocks (near you while she follows you, near her home in freedom mode). She takes any offer that buys an item she has for emeralds, one trade a second, the same trade you would make. The villager's limits apply: uses run out, it restocks, and it gains experience (Village & Pillage villagers too). She keeps the emeralds, and the experience the villager lets out on a trade goes to her.

She never sells her sugar or cake, anything in her hands or armor, or the items you list in `merchant.keep`. She doesn't pick up drops while she is a Merchant.

## Porter (job)

Put a chest minecart in her hand slot. She becomes a Porter. Show her where to deliver: hold a chest minecart yourself, sneak, and right-click the container (any kind: chest, barrel, Iron Chest, Sophisticated Storage). Your nearest Porter maid within 16 blocks takes it as her drop-off, and the action bar says so.

She makes delivery runs for your maids working on their own (freedom mode) within 32 blocks of the drop-off (`porter.haulRange`). Once one has 9 stacks to spare (`porter.haulAt`) or a full inventory, the Porter walks over, takes everything but what that maid's job keeps, and carries it to the drop-off. She opens a chest's lid while she puts things in. What a maid keeps: her sugar and cake, a farmer's seeds, a rancher's feed, a beekeeper's bottles, a miner's torches. Sorters and Merchants are left alone, since their inventory is their work. When the drop-off is full she tries again a minute later.

Other trigger items: `porter.triggers`, or LittleMaidReengaged's own `Trigger.ItemIds` config with `porter:modid:name`.

## Any container

LittleMaidReengaged's porter only fills vanilla chests. With this mod, a maid in freedom mode with a full inventory also uses any container within 12 blocks (`porter.range`) that has at least 18 slots (`porter.minSlots`): barrels, shulker boxes, Iron Chests, Sophisticated Storage and so on.

- A vanilla chest within 10 blocks comes first: LittleMaidReengaged's own porter handles it.
- She keeps what LittleMaidReengaged's porter keeps for her job (a lumberjack's saplings, for example) and her sugar and cake.
- `porter.blacklist` lists blocks she never fills, as `modid:name`.
- A container that takes nothing is skipped for a minute.

## Field medic

Every 2 seconds, a maid following you within 5 blocks (`medic.range`) does one of these:

1. **Potion**: at 40% health or less (`medic.health`), a potion of Healing or Regeneration. A normal potion works at once and she keeps the bottle; a splash or lingering potion she throws on you.
2. **Milk**: poison, wither or another harmful effect (more than 3 seconds left): a milk bucket, and she keeps the bucket. Never while you have Bad Omen or another omen, which milk would take away. Off with `medic.milk=false`.
3. **Food**: at hunger 14 or less (`medic.hunger`), the food that fills you best without waste. Never rotten flesh, spider eyes, raw chicken, poisonous potatoes or pufferfish.

A maid in LittleMaidReengaged's Healer job already feeds and heals you, so a healer only adds the milk.

## Mace (Tricky Trials Backport)

A mace in her hand slot makes her a fencer. Maids don't jump, so 25% of her hits (`mace.smashChance`) smash as if from a 3-block fall (`mace.smashHeight`): 12 extra damage, with the sound, dust and knockback, and Wind Burst if the mace has it. A real fall of more than 1.5 blocks always smashes. The knockback never hits you, other maids or your pets.

Tricky Trials Backport 1.1.2 had this built in. With 1.1.2 installed, this mod lets Tricky Trials keep doing it, so no hit smashes twice. Set Tricky Trials' `mace > littleMaid > enabled` to false, or update Tricky Trials, to use this mod's version. The first time this mod starts, it copies Tricky Trials' smash chance and height into its own config.

## Crossbow (Village & Pillage Backport)

A crossbow in her hand slot makes her an archer. She loads it as she draws and fires it on her next shot.

## For pack makers

- LittleMaidReengaged's config (`config/lmreengaged.cfg`) already lets you add job items without code: `Trigger.ItemIds` (in `02_JOB`) takes entries like `fencer:modid:item`, `archer:modid:item`, `collector:modid:item`. It can only add items, not take them away.
- `Favorite.Sugar` and `Favorite.Cake` there set what keeps a contract going; the quartermaster and porter never give those away.
- Every helper here has its own `enabled` switch.
