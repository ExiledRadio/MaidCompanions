# Changelog

### 1.1.0 (in progress)

- **Harvester**: Farmer maids (a hoe) also harvest ripe cocoa and nether wart and replant them, take melons and pumpkins grown from a stem, and pick sweet berries (Village & Pillage Backport, Future MC) and glow berries (Caves & Cliffs Backport). More picked plants can be added in the config.
- **Rancher** job: a lead in her hand. She breeds the animals around her with food from her inventory, up to 10 grown animals of each kind, and feeds the young so they grow faster. Tamed pets are left alone.
- **Beekeeper** job (Buzzy Bees Backport): a glass bottle in her hand. She bottles the honey of full hives with a campfire below, or shears honeycomb when she has no spare bottles.
- **Archaeologist** job (Trails & Tales Backport): a brush in her hand. She brushes out the suspicious sand and gravel around her and keeps what she finds.
- **Sorter** job: a chest in her hand. Sneak-right-click a container while holding a chest and your nearest Sorter maid takes from it, carrying each kind of item to a nearby chest that already holds it or is empty, as the copper golem does.
- **Lancer** job (Tricky Trials Backport): a spear in her hand. She jabs as a Fencer fights, and every 8 seconds makes her power move, the lunge charge: she raises the spear for a moment, then dashes at a foe 3 to 10 blocks off and runs it through, with heavy damage and a strong knockback, hitting any other hostile mob in her path too.
- **Harpooner** job (Update Aquatic Backport): a trident in her hand. She throws tridents at targets up to 16 blocks away, leading a moving target and allowing for the drop, and keeps her own; each throw wears it by one.
- **Guard** stance: a shield in a fighting maid's offhand. She blocks hits from the front with it, goes for whoever hurts you and whatever you hit, and doesn't stray more than 8 blocks from you.
- **Patrol** stance: a banner in a fighting maid's offhand, in freedom mode. She walks a loop around her home, pausing at each point, and fights what she meets.
- **Miner** job: a pickaxe in her hand. Break into an ore while she follows you and she mines the rest of the vein, takes the drops, and lights the dark with torches from her inventory. Sneak-right-click her with a pickaxe and she strip mines on her own at that height, the way you face: a 2-high tunnel with side branches every 3 blocks. She keeps the ore, leaves the stone, puts up torches, and stays clear of water and lava.
- **Merchant** job: emeralds in her hand. She sells what she carries to the villagers nearby through their own offers, as a player would, and keeps the emeralds. She never sells her sugar, cake, or what you list in the config.
- **Fixes from play-testing**:
  - A maid's held items show as soon as you see her. Before, a crossbow or brush stayed invisible until her inventory changed or you opened it.
  - Work swings show: LittleMaidReengaged hid every job's arm swing from players.
  - Lancers no longer restart their charge over and over (each restart replayed the spear sound), and Harpooners throw. LittleMaidReengaged's melee dropped their target as their goal took over.
  - Guard shields are drawn upright at her side and sized to her.
  - An Archaeologist wags her brush while she brushes.
  - Sorters open the chests they work at, and put an item with its kind before using an empty chest.
  - Merchants take the experience a villager lets out on a trade.
  - Sorters skip an item that has nowhere to go and move on to the next. Before, she took it out, put it back, and took the same stack again forever.
  - A Lancer's spear (any item set in a maid's hand as she appears) shows from the start, not only after her first hit.
  - Maids never hurt or knock back their master, other maids or their master's pets: a spear charge or a thrown trident passes them by.- **Porter** job: a chest minecart in her hand. Sneak-right-click a container holding a chest minecart and she delivers there: she fetches the loads of your maids working on their own nearby and carries them to it. Miners keep their torches.
- **Quartermaster**: what she tops up is yours to pick. She keeps whatever is in her first 4 inventory slots coming (`quartermaster.pickSlots`); with nothing there, the `quartermaster.items` list as before.
- **Collector**: she walks to drops on snowy ground too. LittleMaidReengaged's own collecting looks from her feet, so a snow layer she stood in hid every drop from her.

### 1.0.1

- **Collector**: every Tricky Trials bundle works as her trigger, the sixteen dyed ones too, not only the plain one. What a bundle in her hand holds stays in it: she collects into her own inventory, and the bundle comes back out whole.

### 1.0.0

First release.

- **Follow**:
  - Maids following you go through Nether and End portals with you.
  - They also follow long teleports (waystones, `/home`, `/tp`) and your respawn.
  - Each one arrives with her job, contract and inventory.
- **Quartermaster**: a maid following you tops up the low stacks in your hotbar and offhand from her inventory: torches, arrows, food, blocks and rockets.
  - She never gives away her sugar or cake, an archer's arrows, or a torch layer's lights.
- **Collector** job: a bundle or a hopper in her hand.
  - She picks up every drop around you and goes after experience orbs.
  - The experience goes to you, or to her own level if you set it that way.
- **Porter**: a maid working on her own with a full inventory empties it into any container with 18 slots or more: barrels, shulker boxes, Iron Chests, Sophisticated Storage.
  - LittleMaidReengaged's own porter only fills vanilla chests, so a vanilla chest nearby still comes first.
- **Field medic**: a maid following you looks after you.
  - At low health she uses a Healing or Regeneration potion: she throws splash potions on you and keeps the bottle from a drinkable one.
  - She cures poison, wither and other harmful effects with milk, but never takes an omen away.
  - When you're hungry, she feeds you the food that fills you best. A Healer maid keeps her own feeding job and only adds the milk.
- **Mace** (Tricky Trials Backport): fencer maids fight with the mace.
  - Maids don't jump, so 25% of their hits smash as if from a 3-block fall, with the sound, the dust, the knockback and Wind Burst. You, other maids and your pets are never knocked back.
  - This moved here from Tricky Trials 1.1.2, and its settings are copied over on first start. While Tricky Trials 1.1.2 still has its own version switched on, that one runs and this one stands down, so no hit smashes twice.
- **Crossbow** (Village & Pillage Backport): archer maids use the crossbow. Moved here from Village & Pillage.
- Every helper can be switched off on its own, in `config/maidcompanions.cfg` or under Mod Options. With Backport Core installed, the settings are in its settings screen.
- 18 languages.
