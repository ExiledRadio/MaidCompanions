package com.exiledradio.maidcompanions.selftest;

import com.exiledradio.maidcompanions.MaidCompanions;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.PrintWriter;
import java.util.Arrays;
import java.util.List;

/**
 * Runs the headless self-tests on a dedicated server, then stops it.
 *
 * <pre>    ./gradlew runServer -Pselftest=all      (or names: weapons,follow,quartermaster,collector,porter,medic)</pre>
 *
 * <p>Also on a real server: start it with {@code -Dmaidcompanions.selftest=all} and a jar built with {@code -Pselftest}.
 * Logs one line per failure and {@code SELFTEST DONE pass=N fail=M}, and writes {@code selftest-report.txt}. Compiled in
 * only with {@code -Pselftest}; never in a release jar.
 */
public final class SelfTestRunner {

    private final List<String> wanted;
    private int ticks;
    /** Live tests still to tick, in order; the check they share. */
    private final List<LiveTest> live = new java.util.ArrayList<LiveTest>();
    private Check check;
    private boolean finished;
    private LiveTest current;

    private SelfTestRunner(List<String> wanted) {
        this.wanted = wanted;
    }

    public static void start(String which) {
        MaidCompanions.LOGGER.info("SELFTEST requested: {}", which);
        MinecraftForge.EVENT_BUS.register(new SelfTestRunner(Arrays.asList(which.split(","))));
    }

    /** Built here, not in a field: they name LittleMaidReengaged's classes. */
    private static SelfTest[] tests() {
        return new SelfTest[] {
                new WeaponsSelfTest(),
                new FollowSelfTest(),
                new QuartermasterSelfTest(),
                new CollectorSelfTest(),
                new PorterSelfTest(),
                new MedicSelfTest(),
                new HarvesterSelfTest(),
                new RancherSelfTest(),
                new BeekeeperSelfTest(),
                new ArchaeologistSelfTest(),
                new SorterSelfTest(),
                new LancerSelfTest(),
                new HarpoonerSelfTest(),
                new GuardSelfTest(),
                new PatrolSelfTest(),
                new MinerSelfTest(),
                new StripMineSelfTest(),
                new MerchantSelfTest(),
                new ArenaLiveTest(),
                new SorterLiveTest(),
                new FriendlyLiveTest(),
                new PorterLiveTest(),
                new DemoBuild(),
                new DemoSelfTest(),
        };
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ++this.ticks;
        if (this.finished) {
            return;
        }
        if (this.check != null) {
            tickLive();
            return;
        }
        if (this.ticks != 20) {
            return;
        }
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        WorldServer world = server.getWorld(0);
        Check check = new Check(world);
        this.check = check;
        if (!Loader.isModLoaded(MaidCompanions.LMR)) {
            check.section("setup");
            check.ok(true, "LittleMaidReengaged not installed: nothing to test");
        } else {
            for (SelfTest test : tests()) {
                if (this.wanted.contains("all") && !test.name().startsWith("demo") || this.wanted.contains(test.name())) {
                    check.section(test.name());
                    try {
                        test.run(check);
                        if (test instanceof LiveTest) {
                            this.live.add((LiveTest) test);
                        }
                    } catch (Throwable t) {
                        MaidCompanions.LOGGER.error("SELFTEST {} threw", test.name(), t);
                        check.fail(test.name() + " threw " + t);
                    }
                }
            }
        }
        tickLive();
    }

    private void tickLive() {
        Check check = this.check;
        while (!this.live.isEmpty()) {
            LiveTest test = this.live.get(0);
            if (test != this.current) {
                check.section(test.name());
                this.current = test;
            }
            boolean done;
            try {
                done = test.tick(check);
            } catch (Throwable t) {
                MaidCompanions.LOGGER.error("SELFTEST {} threw", test.name(), t);
                check.fail(test.name() + " threw " + t);
                done = true;
            }
            if (!done) {
                return;
            }
            this.live.remove(0);
        }
        finish(check);
    }

    private void finish(Check check) {
        this.finished = true;
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        MaidCompanions.LOGGER.info("SELFTEST DONE pass={} fail={}", check.passed(), check.failed());
        try {
            PrintWriter out = new PrintWriter(server.getFile("selftest-report.txt"), "UTF-8");
            out.println("pass=" + check.passed() + " fail=" + check.failed());
            for (String line : check.failures()) {
                out.println(line);
            }
            out.close();
        } catch (Exception ignored) {
        }
        server.initiateShutdown();
    }
}
