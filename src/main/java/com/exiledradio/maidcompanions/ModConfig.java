package com.exiledradio.maidcompanions;

import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.event.ConfigChangedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * {@code config/maidcompanions.cfg}. Every helper has its own switch. Category classes extend Object (a subclassed
 * category crashes 1.12's config loader).
 */
@Config(modid = MaidCompanions.MOD_ID)
@Config.LangKey("config.maidcompanions")
public final class ModConfig {

    @Config.Comment("Fencer maids fight with Tricky Trials Backport's mace. Does nothing without it.")
    @Config.LangKey("config.maidcompanions.mace")
    public static final Mace mace = new Mace();

    @Config.Comment("Archer maids use Village & Pillage Backport's crossbow. Does nothing without it.")
    @Config.LangKey("config.maidcompanions.crossbow")
    public static final Crossbow crossbow = new Crossbow();

    @Config.Comment("Maids that are following you go through Nether and End portals with you.")
    @Config.LangKey("config.maidcompanions.follow")
    public static final Follow follow = new Follow();

    @Config.Comment("A maid following you tops up the stacks in your hotbar from her own inventory.")
    @Config.LangKey("config.maidcompanions.quartermaster")
    public static final Quartermaster quartermaster = new Quartermaster();

    @Config.Comment("Collector maids: a bundle in her hand makes her pick up drops and experience around you.")
    @Config.LangKey("config.maidcompanions.collector")
    public static final Collector collector = new Collector();

    @Config.Comment("A maid working on her own with a full inventory empties it into any nearby container, not only chests.")
    @Config.LangKey("config.maidcompanions.porter")
    public static final Porter porter = new Porter();

    @Config.Comment("Farmer maids (a hoe) also harvest cocoa, nether wart, melons, pumpkins and berries, and replant them.")
    @Config.LangKey("config.maidcompanions.harvester")
    public static final Harvester harvester = new Harvester();

    @Config.Comment("Rancher maids: a lead in her hand makes her breed the animals around her with food from her inventory.")
    @Config.LangKey("config.maidcompanions.rancher")
    public static final Rancher rancher = new Rancher();

    @Config.Comment("Beekeeper maids (Buzzy Bees Backport): a glass bottle in her hand makes her take honey from full hives.")
    @Config.LangKey("config.maidcompanions.beekeeper")
    public static final Beekeeper beekeeper = new Beekeeper();

    @Config.Comment("Archaeologist maids (Trails & Tales Backport): a brush in her hand makes her brush suspicious sand and gravel.")
    @Config.LangKey("config.maidcompanions.archaeologist")
    public static final Archaeologist archaeologist = new Archaeologist();

    @Config.Comment("Sorter maids: a chest in her hand makes her carry items from a chest you show her into the chests around.")
    @Config.LangKey("config.maidcompanions.sorter")
    public static final Sorter sorter = new Sorter();

    @Config.Comment("Lancer maids (Tricky Trials Backport): a spear in her hand makes her fight with the spear: jabs, and a lunge charge every few seconds.")
    @Config.LangKey("config.maidcompanions.lancer")
    public static final Lancer lancer = new Lancer();

    @Config.Comment("Harpooner maids (Update Aquatic Backport): a trident in her hand makes her throw it at targets from range.")
    @Config.LangKey("config.maidcompanions.harpooner")
    public static final Harpooner harpooner = new Harpooner();

    @Config.Comment("The Guard stance: a shield in her offhand while she fights makes her a bodyguard.")
    @Config.LangKey("config.maidcompanions.guard")
    public static final Guard guard = new Guard();

    @Config.Comment("The Patrol stance: a banner in her offhand while she fights in freedom mode makes her walk a loop around her home.")
    @Config.LangKey("config.maidcompanions.patrol")
    public static final Patrol patrol = new Patrol();

    @Config.Comment("Miner maids: a pickaxe in her hand makes her mine the rest of each ore vein you break into.")
    @Config.LangKey("config.maidcompanions.miner")
    public static final Miner miner = new Miner();

    @Config.Comment("Merchant maids: emeralds in her hand make her sell what she carries to villagers nearby.")
    @Config.LangKey("config.maidcompanions.merchant")
    public static final Merchant merchant = new Merchant();

    @Config.Comment("Any maid following you feeds you, heals you with potions and cures you with milk.")
    @Config.LangKey("config.maidcompanions.medic")
    public static final Medic medic = new Medic();

    private ModConfig() {
    }

    public static final class Mace {
        @Config.RequiresMcRestart
        @Config.Comment("Fencer maids take the mace as a sword.")
        @Config.LangKey("config.maidcompanions.mace.enabled")
        public boolean enabled = true;

        @Config.Comment({"Maids do not jump, so a maid's mace hit smashes this often, in percent.",
                "A maid that really falls more than 1.5 blocks always smashes, as a player does."})
        @Config.LangKey("config.maidcompanions.mace.smashChance")
        @Config.RangeInt(min = 0, max = 100)
        public int smashChance = 25;

        @Config.Comment({"The fall a maid's chance smash hits as, in blocks. 3 adds 12 damage, 8 adds 22.",
                "Density adds 0.5 per block per level, as for a player."})
        @Config.LangKey("config.maidcompanions.mace.smashHeight")
        @Config.RangeDouble(min = 2.0, max = 64.0)
        public double smashHeight = 3.0;
    }

    public static final class Crossbow {
        @Config.RequiresMcRestart
        @Config.Comment("Archer maids take the crossbow as a bow.")
        @Config.LangKey("config.maidcompanions.crossbow.enabled")
        public boolean enabled = true;
    }

    public static final class Follow {
        @Config.Comment("Maids follow you to another dimension.")
        @Config.LangKey("config.maidcompanions.follow.enabled")
        public boolean enabled = true;

        @Config.Comment("How close to you a maid must be when you go through, in blocks.")
        @Config.LangKey("config.maidcompanions.follow.range")
        @Config.RangeInt(min = 1, max = 64)
        public int range = 16;

        @Config.Comment("Also through the End portal, and back from the End.")
        @Config.LangKey("config.maidcompanions.follow.end")
        public boolean end = true;
    }

    public static final class Quartermaster {
        @Config.Comment("Maids keep your hotbar stocked.")
        @Config.LangKey("config.maidcompanions.quartermaster.enabled")
        public boolean enabled = true;

        @Config.Comment({"Her first this many inventory slots pick what she tops up: whatever is in them.",
                "With nothing there (sugar and cake don't count), she tops up what is on the items list. 0: always the list."})
        @Config.LangKey("config.maidcompanions.quartermaster.pickSlots")
        @Config.RangeInt(min = 0, max = 18)
        public int pickSlots = 4;

        @Config.Comment({"What she tops up when her first slots are empty. Item ids (modid:name or modid:name:meta) or groups:",
                "#torch (blocks that give light), #arrow, #food, #block (other placeable blocks), #firework."})
        @Config.LangKey("config.maidcompanions.quartermaster.items")
        public String[] items = {"#torch", "#arrow", "#food", "#block", "#firework"};

        @Config.Comment("She tops a stack up once it is down to this many, or fewer.")
        @Config.LangKey("config.maidcompanions.quartermaster.threshold")
        @Config.RangeInt(min = 1, max = 63)
        public int threshold = 8;

        @Config.Comment("How close she must be, in blocks.")
        @Config.LangKey("config.maidcompanions.quartermaster.range")
        @Config.RangeInt(min = 1, max = 32)
        public int range = 8;

        @Config.Comment("Tell you on the action bar when she hands something over.")
        @Config.LangKey("config.maidcompanions.quartermaster.message")
        public boolean message = true;
    }

    public static final class Collector {
        @Config.RequiresMcRestart
        @Config.Comment("The Collector job.")
        @Config.LangKey("config.maidcompanions.collector.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a collector when in her hand. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as collector:modid:name."})
        @Config.LangKey("config.maidcompanions.collector.triggers")
        public String[] triggers = {"trickytrialsbackport:bundle", "minecraft:hopper"};

        @Config.Comment("How far around her she goes for experience, in blocks.")
        @Config.LangKey("config.maidcompanions.collector.range")
        @Config.RangeInt(min = 2, max = 24)
        public int range = 10;

        @Config.Comment("Experience she collects goes to you. Off, it levels her up instead.")
        @Config.LangKey("config.maidcompanions.collector.experienceToMaster")
        public boolean experienceToMaster = true;
    }

    public static final class Porter {
        @Config.Comment("Maids use any container, not only chests.")
        @Config.LangKey("config.maidcompanions.porter.enabled")
        public boolean enabled = true;

        @Config.Comment("How far she looks for a container, in blocks.")
        @Config.LangKey("config.maidcompanions.porter.range")
        @Config.RangeInt(min = 2, max = 32)
        public int range = 12;

        @Config.Comment("The fewest slots a container must have (LittleMaidReengaged's own chest rule is 18).")
        @Config.LangKey("config.maidcompanions.porter.minSlots")
        @Config.RangeInt(min = 1, max = 256)
        public int minSlots = 18;

        @Config.Comment("Blocks she never puts things in, modid:name.")
        @Config.LangKey("config.maidcompanions.porter.blacklist")
        public String[] blacklist = {};

        @Config.RequiresMcRestart
        @Config.Comment("The Porter job: delivery runs from your maids working on their own to a container you show her.")
        @Config.LangKey("config.maidcompanions.porter.job")
        public boolean job = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a Porter when in her hand. Sneak-right-click a container holding one to make it her drop-off.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as porter:modid:name."})
        @Config.LangKey("config.maidcompanions.porter.triggers")
        public String[] triggers = {"minecraft:chest_minecart"};

        @Config.Comment("How far from her drop-off the maids she hauls for may work, in blocks (8 up or down).")
        @Config.LangKey("config.maidcompanions.porter.haulRange")
        @Config.RangeInt(min = 4, max = 64)
        public int haulRange = 32;

        @Config.Comment("A maid gets a delivery run once she has this many stacks to spare (or a full inventory).")
        @Config.LangKey("config.maidcompanions.porter.haulAt")
        @Config.RangeInt(min = 1, max = 18)
        public int haulAt = 9;
    }

    public static final class Medic {
        @Config.Comment("Maids look after you.")
        @Config.LangKey("config.maidcompanions.medic.enabled")
        public boolean enabled = true;

        @Config.Comment("She feeds you when your hunger is at this or lower (20 is full).")
        @Config.LangKey("config.maidcompanions.medic.hunger")
        @Config.RangeInt(min = 0, max = 19)
        public int hunger = 14;

        @Config.Comment("She heals you with a potion when your health is at this share of the most, in percent, or lower.")
        @Config.LangKey("config.maidcompanions.medic.health")
        @Config.RangeInt(min = 1, max = 99)
        public int health = 40;

        @Config.Comment("She gives you milk when you are poisoned, withering or otherwise harmed by an effect.")
        @Config.LangKey("config.maidcompanions.medic.milk")
        public boolean milk = true;

        @Config.Comment("How close she must be, in blocks.")
        @Config.LangKey("config.maidcompanions.medic.range")
        @Config.RangeInt(min = 1, max = 16)
        public int range = 5;
    }

    public static final class Harvester {
        @Config.Comment("Farmer maids harvest more than wheat, carrots, potatoes and beetroot.")
        @Config.LangKey("config.maidcompanions.harvester.enabled")
        public boolean enabled = true;

        @Config.Comment("Ripe cocoa pods, replanted.")
        @Config.LangKey("config.maidcompanions.harvester.cocoa")
        public boolean cocoa = true;

        @Config.Comment("Ripe nether wart, replanted.")
        @Config.LangKey("config.maidcompanions.harvester.netherWart")
        public boolean netherWart = true;

        @Config.Comment("Melons and pumpkins grown from a stem. The stem stays.")
        @Config.LangKey("config.maidcompanions.harvester.melonsAndPumpkins")
        public boolean melonsAndPumpkins = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Plants she picks the way a player does, with a right-click, once ripe. Block ids, modid:name.",
                "Ripe means a \"berries\" property that is true, or an \"age\" property at its top or one below."})
        @Config.LangKey("config.maidcompanions.harvester.pickBlocks")
        public String[] pickBlocks = {"villagerbackport:sweet_berry_bush", "futuremc:sweet_berry_bush",
                "cavesandcliffsbackport:cave_vines", "cavesandcliffsbackport:cave_vines_plant"};

        @Config.Comment("How far around her she looks, in blocks.")
        @Config.LangKey("config.maidcompanions.harvester.range")
        @Config.RangeInt(min = 2, max = 16)
        public int range = 8;
    }

    public static final class Rancher {
        @Config.RequiresMcRestart
        @Config.Comment("The Rancher job.")
        @Config.LangKey("config.maidcompanions.rancher.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a rancher when in her hand. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as rancher:modid:name."})
        @Config.LangKey("config.maidcompanions.rancher.triggers")
        public String[] triggers = {"minecraft:lead"};

        @Config.Comment("She breeds a kind of animal only while fewer than this many grown ones of it are near her.")
        @Config.LangKey("config.maidcompanions.rancher.cap")
        @Config.RangeInt(min = 2, max = 64)
        public int cap = 10;

        @Config.Comment("She also feeds young animals so they grow up faster.")
        @Config.LangKey("config.maidcompanions.rancher.feedYoung")
        public boolean feedYoung = true;

        @Config.Comment("How far around her she looks for animals, in blocks.")
        @Config.LangKey("config.maidcompanions.rancher.range")
        @Config.RangeInt(min = 4, max = 32)
        public int range = 16;
    }

    public static final class Beekeeper {
        @Config.RequiresMcRestart
        @Config.Comment("The Beekeeper job. Does nothing without Buzzy Bees Backport.")
        @Config.LangKey("config.maidcompanions.beekeeper.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a beekeeper when in her hand. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as beekeeper:modid:name."})
        @Config.LangKey("config.maidcompanions.beekeeper.triggers")
        public String[] triggers = {"minecraft:glass_bottle"};

        @Config.Comment({"She only takes honey from hives with a campfire below, as a player should.",
                "Off, she takes it from any full hive; the bees come out but never turn on anyone."})
        @Config.LangKey("config.maidcompanions.beekeeper.needsCampfire")
        public boolean needsCampfire = true;

        @Config.Comment("How far around her she looks for hives, in blocks.")
        @Config.LangKey("config.maidcompanions.beekeeper.range")
        @Config.RangeInt(min = 4, max = 32)
        public int range = 16;
    }

    public static final class Archaeologist {
        @Config.RequiresMcRestart
        @Config.Comment("The Archaeologist job. Does nothing without Trails & Tales Backport.")
        @Config.LangKey("config.maidcompanions.archaeologist.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid an archaeologist when in her hand, besides every brush. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as archaeologist:modid:name."})
        @Config.LangKey("config.maidcompanions.archaeologist.triggers")
        public String[] triggers = {"trailsandtalesbackport:brush"};

        @Config.Comment("How far around her she looks for suspicious sand and gravel, in blocks.")
        @Config.LangKey("config.maidcompanions.archaeologist.range")
        @Config.RangeInt(min = 4, max = 32)
        public int range = 12;
    }

    public static final class Sorter {
        @Config.RequiresMcRestart
        @Config.Comment("The Sorter job.")
        @Config.LangKey("config.maidcompanions.sorter.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a sorter when in her hand. Sneak-right-click a chest holding one to make it her input. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as sorter:modid:name."})
        @Config.LangKey("config.maidcompanions.sorter.triggers")
        public String[] triggers = {"minecraft:chest", "minecraft:trapped_chest", "trickytrialsbackport:copper_chest"};

        @Config.Comment("How far across from her she looks for chests to fill, in blocks (8 up or down).")
        @Config.LangKey("config.maidcompanions.sorter.range")
        @Config.RangeInt(min = 4, max = 48)
        public int range = 32;
    }

    public static final class Lancer {
        @Config.RequiresMcRestart
        @Config.Comment("The Lancer job. Does nothing without Tricky Trials Backport.")
        @Config.LangKey("config.maidcompanions.lancer.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a lancer when in her hand, besides every spear. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as lancer:modid:name."})
        @Config.LangKey("config.maidcompanions.lancer.triggers")
        public String[] triggers = {};

        @Config.Comment("Seconds between a lancer's lunge charges, her power move. Between them she jabs.")
        @Config.LangKey("config.maidcompanions.lancer.chargeCooldown")
        @Config.RangeInt(min = 1, max = 120)
        public int chargeCooldown = 8;
    }

    public static final class Harpooner {
        @Config.RequiresMcRestart
        @Config.Comment("The Harpooner job. Does nothing without Update Aquatic Backport.")
        @Config.LangKey("config.maidcompanions.harpooner.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a harpooner when in her hand, besides the trident. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as harpooner:modid:name."})
        @Config.LangKey("config.maidcompanions.harpooner.triggers")
        public String[] triggers = {};

        @Config.Comment("How far she throws, in blocks. Closer than 4 blocks she fights in melee.")
        @Config.LangKey("config.maidcompanions.harpooner.range")
        @Config.RangeInt(min = 6, max = 32)
        public int range = 16;
    }

    public static final class Guard {
        @Config.Comment("The Guard stance. Off: a shield in her offhand does nothing.")
        @Config.LangKey("config.maidcompanions.guard.enabled")
        public boolean enabled = true;

        @Config.Comment({"How far from you a guarding maid may be drawn, in blocks. Farther, she drops her target and comes back.",
                "She also leaves alone what is more than twice this far from you."})
        @Config.LangKey("config.maidcompanions.guard.leash")
        @Config.RangeInt(min = 4, max = 32)
        public int leash = 8;
    }

    public static final class Patrol {
        @Config.Comment("The Patrol stance. Off: a banner in her offhand does nothing.")
        @Config.LangKey("config.maidcompanions.patrol.enabled")
        public boolean enabled = true;

        @Config.Comment("How far from her home she walks her loop, in blocks. Kept 2 blocks inside her home distance.")
        @Config.LangKey("config.maidcompanions.patrol.radius")
        @Config.RangeInt(min = 3, max = 24)
        public int radius = 12;
    }

    public static final class Miner {
        @Config.RequiresMcRestart
        @Config.Comment("The Miner job.")
        @Config.LangKey("config.maidcompanions.miner.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a miner when in her hand, besides every pickaxe. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as miner:modid:name."})
        @Config.LangKey("config.maidcompanions.miner.triggers")
        public String[] triggers = {};

        @Config.Comment("Blocks she treats as ore besides the ore dictionary's ore* entries. Block ids, modid:name.")
        @Config.LangKey("config.maidcompanions.miner.ores")
        public String[] ores = {};

        @Config.Comment("The most blocks of one vein she mines after you break into it.")
        @Config.LangKey("config.maidcompanions.miner.maxVein")
        @Config.RangeInt(min = 1, max = 128)
        public int maxVein = 32;

        @Config.Comment("Strip mining: how long her main tunnel is. Sneak-right-click a miner with a pickaxe to start one.")
        @Config.LangKey("config.maidcompanions.miner.tunnelLength")
        @Config.RangeInt(min = 1, max = 256)
        public int tunnelLength = 64;

        @Config.Comment("Strip mining: how long the side branches are, every 3 blocks to both sides. 0: no branches.")
        @Config.LangKey("config.maidcompanions.miner.branchLength")
        @Config.RangeInt(min = 0, max = 64)
        public int branchLength = 16;

        @Config.Comment("She lights dark spots underground, and her strip mines every 8 blocks, with torches from her inventory.")
        @Config.LangKey("config.maidcompanions.miner.torches")
        public boolean torches = true;
    }

    public static final class Merchant {
        @Config.RequiresMcRestart
        @Config.Comment("The Merchant job.")
        @Config.LangKey("config.maidcompanions.merchant.enabled")
        public boolean enabled = true;

        @Config.RequiresMcRestart
        @Config.Comment({"Items that make a maid a merchant when in her hand. Item ids, modid:name.",
                "LittleMaidReengaged's own Trigger.ItemIds config can add more as merchant:modid:name."})
        @Config.LangKey("config.maidcompanions.merchant.triggers")
        public String[] triggers = {"minecraft:emerald"};

        @Config.Comment("Items she never sells, besides her sugar and cake and what is in her hands or armor. Item ids, modid:name.")
        @Config.LangKey("config.maidcompanions.merchant.keep")
        public String[] keep = {};
    }

    @Mod.EventBusSubscriber(modid = MaidCompanions.MOD_ID)
    public static final class Sync {
        private Sync() {
        }

        @SubscribeEvent
        public static void onChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
            if (MaidCompanions.MOD_ID.equals(event.getModID())) {
                ConfigManager.sync(MaidCompanions.MOD_ID, Config.Type.INSTANCE);
            }
        }
    }
}
