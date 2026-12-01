"""Writes the demo world's functions (data/functions/maid/*.mcfunction) for the Maid Companions demo instance.

Layout (superflat, ground at y=3, stand at y=4):
  panel   z=-5, x=-13..13: command blocks with a button (south side) and a sign above each
  arena   x=-12..12, z=6..30, glass walls 2 high, opening at x=-2..2 on the north side
  porter  barrel at 18 4 2, maid spawns at 16 4 2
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
    (["Porter", "fills the", "barrel (east)", ""], "function maid:porter"),
    (["ALL SIX", "one of each", "maid", ""], "function maid:all"),
    (["Hurt me", "for the", "Field Medic", ""], "execute @p ~ ~ ~ maiddemo hurt"),
    (["Low stacks", "for the", "Quartermaster", ""], "function maid:lowstacks"),
    (["Drop loot", "for the", "Collector", ""], "function maid:loot"),
    (["Spawn wave", "zombies and", "skeletons in", "the arena"], "function maid:wave"),
    (["Reset arena", "removes mobs", "and drops", ""], "function maid:reset"),
    (["Send maids", "away", "(removes yours)", ""], "execute @p ~ ~ ~ maiddemo clear"),
    (["Guide book", "what each", "maid does", ""], "function maid:book"),
]

BOOK_PAGES = [
    "Maid Companions demo\n\nPress a button on the panel to get a maid. She is already yours and follows you.\n\nPress Spawn wave, then walk into the glass arena with your maids and watch them fight.",
    "Mace Fencer\n\nFights with the mace. About 1 in 4 hits is a smash: a loud thump, dust, and mobs around the target thrown back. You and other maids are never thrown.",
    "Crossbow Archer\n\nShoots the crossbow: she loads it while she draws, then fires on her next shot. Stand back and let her pick off skeletons.",
    "Field Medic\n\nShe doesn't treat creative players, so play in survival. Press Hurt me, then stand next to her. She throws a Healing potion at you, gives you milk for the poison, then feeds you. It takes a few seconds.",
    "Quartermaster\n\nPress Low stacks: your hotbar gets 2 torches, 2 arrows, 3 cobblestone and 1 bread. Stand near her: she tops each stack up to 64 and tells you above your hotbar.",
    "Collector\n\nHolds a bundle. Press Drop loot: items and experience orbs land around you. She runs to the items and picks them up, and the experience comes to you.",
    "Porter\n\nWorks on her own by the barrel east of the panel, with a full inventory of cobblestone. She walks to the barrel and empties into it. Open the barrel to check.",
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
        "fill -16 4 -8 22 8 34 air",
        "fill -16 3 -8 22 3 34 grass",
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
        "setblock 18 5 0 minecraft:wall_sign 2 replace %s" % sign_text(["Porter's barrel", "she empties", "into it", ""]),
        "setblock 0 4 4 minecraft:standing_sign 8 replace %s" % sign_text(["Arena", "walk in with", "your maids", ""]),
    ]
    f["build"] = build

    f["porter"] = [
        "setblock 18 4 2 villagerbackport:barrel 1",
        # execute with coordinates: she spawns (and makes her home) at the station, still contracted to you.
        "execute @p 16 4 2 maiddemo porter",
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
