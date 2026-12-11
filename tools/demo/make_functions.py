"""Writes the demo world's functions (data/functions/maid/*.mcfunction) for the Maid Companions demo instance.

Layout (superflat, ground at y=3, stand at y=4):
  panel   z=-5, x=-13..13: command blocks with a button (south side) and a sign above each
  arena   x=-12..12, z=6..30, glass walls 2 high, opening at x=-2..2 on the north side
  porter  barrel at 18 4 2, maid spawns at 16 4 2; her worker at 17 4 22
  panel   continues x=15..21 (lancer, harpooner, guard, patrol)
  stations east along the same row, a button each at z=-5, the station south of it:
          harvester 30, rancher 40, beekeeper 50, archaeologist 60, sorter 70, merchant 80, miner 108
          (the miner's stone block is x=92..124, z=-1..30)
Run maid:build once, from the server console.
"""
import io
import json
import os
import sys

OUT = sys.argv[1]


def sign_text(lines):
    out = []
    for i in range(4):
        t = lines[i] if i < len(lines) else ""
        style = {"text": t}
        if i == 0:
            style["bold"] = True
            style["color"] = "dark_blue"
        out.append("Text%d:%s" % (i + 1, json.dumps(json.dumps(style))))
    return "{" + ",".join(out) + "}"


BUTTONS = [
    (["Mace Fencer", "maid with", "Tricky Trials", "mace"], "execute @p ~ ~ ~ maiddemo fencer"),
    (["Crossbow", "Archer", "maid with V&P", "crossbow"], "execute @p ~ ~ ~ maiddemo archer"),
    (["Field Medic", "heals, cures,", "feeds you", ""], "execute @p ~ ~ ~ maiddemo medic"),
    (["Quarter-", "master", "refills your", "hotbar"], "execute @p ~ ~ ~ maiddemo quartermaster"),
    (["Collector", "picks up drops", "and XP", ""], "execute @p ~ ~ ~ maiddemo collector"),
    (["Porter", "delivery runs", "to the barrel", "(east)"], "function maid:porter"),
    (["ALL SIX", "one of each", "maid", ""], "function maid:all"),
    (["Hurt me", "for the", "Field Medic", ""], "execute @p ~ ~ ~ maiddemo hurt"),
    (["Low stacks", "for the", "Quartermaster", ""], "function maid:lowstacks"),
    (["Drop loot", "for the", "Collector", ""], "function maid:loot"),
    (["Spawn wave", "zombies and", "skeletons in", "the arena"], "function maid:wave"),
    (["Reset arena", "removes mobs", "and drops", ""], "function maid:reset"),
    (["Send maids", "away", "(removes yours)", ""], "execute @p ~ ~ ~ maiddemo clear"),
    (["Guide book", "what each", "maid does", ""], "function maid:book"),
    (["Lancer", "jabs, lunge", "charges with a", "spear"], "execute @p ~ ~ ~ maiddemo lancer"),
    (["Harpooner", "throws Update", "Aquatic", "tridents"], "execute @p ~ ~ ~ maiddemo harpooner"),
    (["Guard", "blocks with a", "shield, sticks", "close to you"], "execute @p ~ ~ ~ maiddemo guard"),
    (["Patrol", "walks a loop", "around the", "arena"], "function maid:patrol"),
]

# Job stations: (button x, sign, function name, setup commands, where she spawns)
STATIONS = [
    (30, ["Harvester", "farms cocoa,", "wart, melons,", "pumpkins"], "harvester", [
        "kill @e[type=item,x=26,y=3,z=-2,dx=9,dy=5,dz=11]",
        "fill 27 4 0 33 4 0 nether_wart 3",
        "fill 27 3 2 33 3 4 farmland 7",
        "fill 27 4 2 33 4 4 wheat 7",
        "fill 27 3 6 33 3 6 farmland 7",
        "setblock 28 4 6 melon_stem 7",
        "setblock 28 4 7 melon_block",
        "setblock 32 4 6 pumpkin_stem 7",
        "setblock 32 4 7 pumpkin",
        "setblock 30 4 7 cocoa 8",
        "setblock 30 5 7 cocoa 8",
    ], (30, 4, -1)),
    (40, ["Rancher", "breeds and", "feeds the", "animals"], "rancher", [
        "kill @e[type=cow,x=36,y=3,z=-1,dx=9,dy=5,dz=10]",
        "kill @e[type=sheep,x=36,y=3,z=-1,dx=9,dy=5,dz=10]",
        "kill @e[type=chicken,x=36,y=3,z=-1,dx=9,dy=5,dz=10]",
        "kill @e[type=pig,x=36,y=3,z=-1,dx=9,dy=5,dz=10]",
        "kill @e[type=item,x=36,y=3,z=-1,dx=9,dy=5,dz=10]",
        "summon cow 38 4 2", "summon cow 42 4 2",
        "summon sheep 38 4 5", "summon sheep 42 4 5",
        "summon pig 39 4 3", "summon pig 41 4 3",
        "summon chicken 39 4 6", "summon chicken 41 4 6",
    ], (40, 4, 1)),
    (50, ["Beekeeper", "bottles honey", "from smoked", "hives"], "beekeeper", [
        "setblock 48 6 4 buzzybeesbackport:beehive",
        "setblock 52 6 4 buzzybeesbackport:beehive",
    ], (50, 4, 1)),
    (60, ["Archae-", "ologist", "brushes the", "sand"], "archaeologist", [
        "kill @e[type=item,x=56,y=3,z=-2,dx=9,dy=5,dz=10]",
        "fill 57 3 1 63 3 6 sand",
        "setblock 58 3 2 trailsandtalesbackport:suspicious_sand",
        "setblock 61 3 2 trailsandtalesbackport:suspicious_sand",
        "setblock 59 3 4 trailsandtalesbackport:suspicious_sand",
        "setblock 62 3 5 trailsandtalesbackport:suspicious_sand",
        "setblock 57 3 6 trailsandtalesbackport:suspicious_sand",
    ], (60, 4, -1)),
    (70, ["Sorter", "empties the", "trapped chest", "into chests"], "sorter", [
        "setblock 68 4 2 air", "setblock 72 4 2 air", "setblock 72 4 5 air", "setblock 68 4 5 air",
        "setblock 68 4 2 trapped_chest 2 replace {Items:[%s]}" % ",".join(
            '{Slot:%db,id:"minecraft:%s",Count:%db}' % (i, item, n) for i, (item, n) in enumerate(
                [("cobblestone", 16), ("dirt", 16), ("wheat", 12), ("bone", 8), ("iron_ingot", 5), ("cobblestone", 16)])),
        'setblock 72 4 2 chest 2 replace {Items:[{Slot:0b,id:"minecraft:cobblestone",Count:1b}]}',
        'setblock 72 4 5 chest 2 replace {Items:[{Slot:0b,id:"minecraft:dirt",Count:1b}]}',
        "setblock 68 4 5 chest 2",
    ], (70, 4, 0)),
    (80, ["Merchant", "sells wheat", "and carrots", "to the villager"], "merchant", [
        "kill @e[type=villager,x=76,y=3,z=-1,dx=9,dy=5,dz=10]",
        "summon villager 80 4 4 {Profession:0,Career:1,CareerLevel:1}",
    ], (80, 4, 2)),
    (108, ["Miner", "strip mines", "south into", "the stone"], "miner", [
        "kill @e[type=item,x=90,y=3,z=-2,dx=36,dy=6,dz=34]",
        "fill 92 4 -1 124 7 30 stone",
        "fill 109 4 0 110 5 0 coal_ore",
        "fill 106 5 4 107 5 4 iron_ore",
        "fill 109 4 9 110 4 9 gold_ore",
        "setblock 107 4 15 redstone_ore",
        "setblock 109 5 22 diamond_ore",
        "setblock 107 4 27 lapis_ore",
        "setblock 113 5 7 coal_ore",
        "setblock 103 4 19 iron_ore",
        # Lava in the east branch at z=13: she stops that branch a block short of it.
        "setblock 117 4 13 lava",
    ], (108, 4, -2)),
]

BOOK_PAGES = [
    "Maid Companions demo\n\nPress a button on the panel to get a maid. She is already yours and follows you.\n\nPress Spawn wave, then walk into the glass arena with your maids and watch them fight.",
    "Mace Fencer\n\nFights with the mace. About 1 in 4 hits is a smash: a loud thump, dust, and mobs around the target thrown back. You and other maids are never thrown.",
    "Crossbow Archer\n\nShoots the crossbow: she loads it while she draws, then fires on her next shot. Stand back and let her pick off skeletons.",
    "Field Medic\n\nShe doesn't treat creative players, so play in survival. Press Hurt me, then stand next to her. She throws a Healing potion at you, gives you milk for the poison, then feeds you. It takes a few seconds.",
    "Quartermaster\n\nPress Low stacks: your hotbar gets 2 torches, 2 arrows, 3 cobblestone and 1 bread. Stand near her: she tops each stack up to 64. She tops up whatever is in her first 4 slots: swap them for your own picks.",
    "Collector\n\nHolds a bundle. Press Drop loot: items and experience orbs land around you. She runs to the items and picks them up, and the experience comes to you.",
    "Porter\n\nA chest minecart in her hand. She delivers to the barrel east of the panel: she walks to the Worker 20 blocks south, takes her full load of cobblestone and brings it back. Your own: sneak-right-click a container holding a chest minecart.",
    "Lancer, Harpooner\n\nFighters: take them into the arena with a wave. The Lancer jabs with a spear and every 8 seconds makes a lunge charge. The Harpooner throws tridents from up to 16 blocks, leading moving targets, and keeps her own.",
    "Guard\n\nThe Guard holds a shield in her offhand: hits from the front are blocked. She attacks whatever hurts you or you hit, and stays within 8 blocks of you.",
    "Patrol\n\nThe Patrol has a banner in her offhand and walks a loop around the arena on her own.",
    "Job stations\n\nWalk east along the panel. Each station has its own button: it resets the station and gives you a maid working there on her own (freedom mode). Press it again any time to reset.",
    "Harvester, Rancher\n\nThe Harvester (a hoe) harvests and replants wheat, nether wart and cocoa, and takes melons and pumpkins.\n\nThe Rancher (a lead) breeds the animals in her pen with wheat, seeds and carrots, and feeds the young.",
    "Beekeeper, Archaeologist\n\nThe Beekeeper (glass bottles) bottles honey from hives with a campfire below.\n\nThe Archaeologist (a brush) brushes out the suspicious sand and keeps the finds.",
    "Sorter\n\nThe Sorter (a chest) carries what is in the trapped chest to the chest that holds the same item, or an empty one. To pick her input yourself: sneak-right-click a chest while holding a chest.",
    "Merchant\n\nThe Merchant (emeralds) sells wheat and carrots to the villager.",
    "Miner\n\nShe strip mines south into the stone block: a 2-high tunnel with branches every 3 blocks, torches every 8. She keeps the ore and stops a branch short of lava.",
    "Miner (more)\n\nYour own: hold a pickaxe and sneak-right-click a Miner maid. Sneak-right-click with an empty hand stops her.",
    "Your own maids\n\nIn a normal world maids spawn like animals. Right-click one with a cake: she is yours. Give her sugar now and then, as her pay.",
    "Your own maids (more)\n\nRight-click her to open her inventory. What is in her hand slot picks her job: a sword, a bow, a hoe, a pickaxe, a lead and so on.",
    "Also try\n\nGo through a Nether portal with maids following: they come with you.\n\nEvery maid wears diamond armor here so she lasts through a wave.\n\nSettings: Mod Options > Maid Companions.",
]


def main():
    d = os.path.join(OUT, "maid")
    os.makedirs(d, exist_ok=True)
    f = {}

    build = [
        "gamerule doDaylightCycle false",
        "gamerule doWeatherCycle false",
        "gamerule doMobSpawning false",
        "gamerule keepInventory true",
        "gamerule spawnRadius 0",
        "gamerule commandBlockOutput false",
        "time set 6000",
        "weather clear",
        "setworldspawn 0 4 -2",
        "fill -16 4 -8 126 8 34 air",
        "fill -16 3 -8 126 3 34 grass",
        # arena: glass walls 2 high, opening on the north side
        "fill -12 4 6 12 5 6 glass",
        "fill -12 4 30 12 5 30 glass",
        "fill -12 4 6 -12 5 30 glass",
        "fill 12 4 6 12 5 30 glass",
        "fill -2 4 6 2 5 6 air",
        "fill -11 3 7 11 3 29 sandstone",
    ]
    for i, (lines, cmd) in enumerate(BUTTONS):
        x = -13 + 2 * i
        build.append("setblock %d 4 -5 minecraft:command_block 0 replace {Command:%s,auto:0b}" % (x, json.dumps(cmd)))
        build.append("setblock %d 5 -5 minecraft:quartz_block" % x)
        build.append("setblock %d 4 -4 minecraft:stone_button 3" % x)
        build.append("setblock %d 5 -4 minecraft:wall_sign 3 replace %s" % (x, sign_text(lines)))
    # porter station
    build += [
        "fill 15 3 -1 21 3 5 planks",
        "setblock 18 4 2 villagerbackport:barrel 1",
        "setblock 18 5 1 minecraft:quartz_block",
        "setblock 18 5 0 minecraft:wall_sign 2 replace %s" % sign_text(["Porter's barrel", "she delivers", "here", ""]),
        "setblock 0 4 4 minecraft:standing_sign 8 replace %s" % sign_text(["Arena", "walk in with", "your maids", ""]),
    ]
    # Job stations: fixed parts here, the rest in each station's function (its button).
    build += [
        "setblock 23 4 -3 minecraft:standing_sign 4 replace %s" % sign_text(["Job stations", "walk east", "along the", "panel"]),
        "fill 27 3 0 33 3 0 soul_sand",
        "fill 27 3 5 33 3 5 water",
        "fill 27 4 8 33 5 8 log 3",
        "fill 36 4 -1 44 4 8 fence",
        "fill 37 4 0 43 4 7 air",
        "setblock 40 4 -1 fence_gate 0",
        "setblock 48 3 4 backportcore:campfire",
        "setblock 52 3 4 backportcore:campfire",
        "fill 66 3 -1 74 3 7 planks",
        "fill 79 4 3 81 4 5 fence",
        "setblock 80 4 4 air",
    ]
    for x, lines, name, setup, (sx, sy, sz) in STATIONS:
        build.append("setblock %d 4 -5 minecraft:command_block 0 replace {Command:%s,auto:0b}" % (x, json.dumps("function maid:" + name)))
        build.append("setblock %d 5 -5 minecraft:quartz_block" % x)
        build.append("setblock %d 4 -4 minecraft:stone_button 3" % x)
        build.append("setblock %d 5 -4 minecraft:wall_sign 3 replace %s" % (x, sign_text(lines)))
        f[name] = setup + ["execute @p %d %d %d maiddemo %s" % (sx, sy, sz, name)]
        build += setup
    f["patrol"] = ["execute @p 0 4 18 maiddemo patrol"]
    f["build"] = build

    f["porter"] = [
        "setblock 18 4 2 villagerbackport:barrel 1",
        # execute with coordinates: she spawns (and makes her home) at the station, still contracted to you.
        "execute @p 16 4 2 maiddemo porter",
        "execute @p 17 4 22 maiddemo worker",
    ]
    f["all"] = [
        "execute @p ~ ~ ~ maiddemo fencer",
        "execute @p ~ ~ ~ maiddemo archer",
        "execute @p ~ ~ ~ maiddemo medic",
        "execute @p ~ ~ ~ maiddemo quartermaster",
        "execute @p ~ ~ ~ maiddemo collector",
        "function maid:porter",
    ]
    helmet = "ArmorItems:[{},{},{},{id:\"minecraft:leather_helmet\",Count:1b}]"
    wave = []
    for x in (-6, 0, 6):
        wave.append("summon minecraft:zombie %d 4 26 {%s}" % (x, helmet))
    for x in (-6, 6):
        wave.append("summon minecraft:skeleton %d 4 28 {%s,HandItems:[{id:\"minecraft:bow\",Count:1b},{}]}" % (x, helmet))
    wave.append("say A wave of 3 zombies and 2 skeletons is in the arena.")
    f["wave"] = wave
    f["reset"] = [
        "kill @e[type=zombie]",
        "kill @e[type=skeleton]",
        "kill @e[type=item]",
        "kill @e[type=xp_orb]",
        "kill @e[type=arrow]",
        "say The arena is clear.",
    ]
    f["lowstacks"] = [
        "replaceitem entity @p slot.hotbar.1 minecraft:torch 2",
        "replaceitem entity @p slot.hotbar.2 minecraft:arrow 2",
        "replaceitem entity @p slot.hotbar.3 minecraft:cobblestone 3",
        "replaceitem entity @p slot.hotbar.4 minecraft:bread 1",
        "tellraw @p {\"text\":\"[Maid demo] Low stacks in your hotbar. Stand near the Quartermaster.\"}",
    ]
    loot = []
    for dx, dz, item in ((6, 0, "minecraft:iron_ingot"), (-6, 1, "minecraft:diamond"), (0, 7, "minecraft:emerald"),
                         (5, 5, "minecraft:gold_ingot"), (-5, 5, "minecraft:redstone")):
        loot.append("execute @p ~ ~ ~ summon minecraft:item ~%d ~1 ~%d {Item:{id:\"%s\",Count:5b},PickupDelay:40}" % (dx, dz, item))
    for dx, dz in ((7, 3), (-7, 3), (3, 7), (-3, 7)):
        loot.append("execute @p ~ ~ ~ summon minecraft:xp_orb ~%d ~1 ~%d {Value:20s}" % (dx, dz))
    loot.append("tellraw @p {\"text\":\"[Maid demo] Loot and experience dropped around you. Watch the Collector.\"}")
    f["loot"] = loot

    pages = ",".join(json.dumps(json.dumps({"text": p})) for p in BOOK_PAGES)
    f["book"] = ["give @p minecraft:written_book 1 0 {title:\"Maid Companions demo\",author:\"Maid Companions\",pages:[%s]}" % pages]

    for name, lines in f.items():
        with io.open(os.path.join(d, name + ".mcfunction"), "w", encoding="utf-8", newline="\n") as fh:
            fh.write("\n".join(lines) + "\n")
    print("wrote", len(f), "functions to", d)


main()
