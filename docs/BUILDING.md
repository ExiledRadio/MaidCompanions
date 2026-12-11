# Building and testing

ForgeGradle 2.3, Forge 14.23.5.2847 (don't raise it: 2848+ only publishes the userdev3 format FG2.3 can't read), Java 8.

## LittleMaidReengaged jars

They aren't in the repository (their license is non-commercial and they aren't ours to ship). Before building:

1. Put `LittleMaidReengaged_FirisPatch-9.3.8.fp.058.jar` and `LMLibrary-1.1.5.jar` (from their GitHub releases) in `deps/release/`.
2. Make MCP-named copies in `deps/`, named `LittleMaidReengaged-9.3.8.fp.058-dev.jar` and `LMLibrary-1.1.5-dev.jar`. Caves & Cliffs Backport's `tools/height/run.sh DeobfJar <srg-mcp.srg> <release jar> <dev jar>` does it (`srg-mcp.srg` is in the ForgeGradle MCP cache, `mcp_stable/39/1.12.2/srgs`).

The build compiles against the dev jars with plain `compile` (never `deobfCompile` from a flatDir, which silently compiles against the SRG jar). They are never bundled; on the dev run class path they make `runServer` a world with maids.

## Build

```
./gradlew build -PdeployDir=
```

`build/libs/MaidCompanions-<version>.jar`. Always build a release last, after any test run: a `-Pselftest` build puts the test classes in the jar. Check `unzip -l <jar> | grep -c /selftest/` is 0.

## Self-tests

```
./gradlew runServer -Pselftest=all
```

Suites: `weapons`, `follow`, `quartermaster`, `collector`, `porter`, `medic`, `harvester`, `rancher`, `beekeeper`, `archaeologist`, `sorter`, `lancer`, `harpooner`, `guard`, `patrol`, `miner`, `stripmine`, `merchant`, and the live ones, which run last over real server ticks: `arena` (30 seconds: a Lancer and a Harpooner left to LittleMaidReengaged's own targeting against husks, with nothing re-aimed by the test), `sorterlive` (the demo's Sorter station), `friendly` (a master and a maid in the line of a lunge charge and a trident) and `porterlive` (a Porter's delivery run from a full maid 20 blocks off). The server stops itself and writes `eclipse/selftest-report.txt`. Mace and crossbow parts are skipped without Tricky Trials or Village & Pillage.

The dev run dir needs `spawn-animals=true` in `eclipse/server.properties`: maids are animals, and vanilla deletes every animal on its first move when animal spawning is off.

On a real server (SRG names, with the other mods): build with `-Pselftest=all`, put the jar in the server's mods, start it with `-Dmaidcompanions.selftest=all`. The rig used for 1.0.0 is `G:/VBPTest/maidcompanions` (port 25972): LittleMaidReengaged, LMLibrary, Backport Core 1.5.1, Fluidlogged API, Tricky Trials 1.1.2, Village & Pillage 2.8.1; `mods-full/` holds the full set. Delete `world/` whenever the mod list changes.

Before a release: `python -I tools/sideonly_scan.py --srg <mcp_stable/39 dir> <forgeSrc jar> build/libs/MaidCompanions-<version>.jar` must report 0 classes.

## Languages

18 languages through the backport family's tool: `python -I tools/lang/build_langs.py` (`config`, `todo`, `build`, `snapshot`; its header explains). English is `src/main/resources/assets/maidcompanions/lang/en_us.lang`; the config tooltips at its end are generated from `ModConfig` by `config`. Our translations are in `tools/lang/translations/`.

## Demo world

A `-Pselftest` jar also has `/maiddemo <job>`, which gives you a maid already set up for one job. The demo world's functions come from `Workspaces/MaidCompanionsDemo/make_functions.py`. To build the world:

1. Make an empty world folder with `data/functions` in it, and run `make_functions.py <that folder>/data/functions`.
2. Start a server on that world with `-Dmaidcompanions.selftest=demobuild`. It loads the area's chunks and runs `function maid:build`.
3. Run `-Dmaidcompanions.selftest=demo` on a copy of the world. It presses every button and checks that each maid does her job.

Both run only when you name them; `all` skips them.
