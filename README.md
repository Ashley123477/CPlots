# CPlots for NeoForge 1.21.1

This ports the existing Forge 1.20.1 CPlots feature set: Region Protector, Rent Acceptor, Mine Generator, their menus, plot/team commands, protection rules, rent payments and plot snapshots. CalemiCrime 1.18 is the behavior reference. No other CalemiCrime gameplay content is included, and the separate CalemiCrime 1.21.1 project was not modified.

Targets Minecraft 1.21.1, Java 21 and NeoForge 21.1.262.

## Installation and building

The built mod is `../LATEST BUILT JARS/cplots-1.0.2.jar`. Install it on client and server with NeoForge and CEconomy 1.0.4 or newer. **CEconomy is CPlots' only required gameplay mod.** TaCZ, FTB Teams and Corpse integrations activate only when those mods are installed; CPlots does not require Curios, FTB Library or Architectury. Follow any requirements of your chosen CEconomy release. CEconomy and optional integrations are not bundled into CPlots.

The checked-in build script publishes checked releases to `C:\Users\Ashley\Desktop\Modding\C&KOrganizedCrime Workspace\LATEST BUILT JARS`, replacing older `cplots-*.jar` files there while preserving other mods. JAR intermediates live in that folder's `.staging/cplots/` directory. This convention is configured in `gradle/shared-release-output.gradle` and works without a separate sibling build-tools checkout.

CPlots 1.0.2 closes protection gaps around actions nobody owns: redstone/dispenser TNT, dispensed arrows, potions and fire charges, and dispensed TNT, fire, spawn eggs, armor stands, boats, minecarts, shulker boxes and heads. Pets count as their owner, explosion knockback follows damage rules, Create deployers can't reach into plots from outside, pistons work inside their own plot, and a plot can't be rented while its automatic reset is pending. It can be uploaded to CurseForge with `./gradlew publishMods` (changelog in `changelog-neoforge.md`).

CPlots 1.0.30 adds optional TaCZ protection for bullet-broken glass, incendiary fire, bullet-triggered bells/targets, entity/PvP hits and projectile explosions. Breaking/use/placement rules, tenant overrides, priority/global regions and creative overrides are respected at their changed cells. The minimal CEconomy-only setup and TaCZ integration have dedicated native regression suites. See [behavior and verification](docs/EIGHTEENTH_REVIEW_1.0.30.md).

CPlots 1.0.29 restores the original creative-mode override without requiring OP. This covers ordinary plot rules, CPlots block configuration and inherited CEconomy tenant security. Packet validation, distance checks, spectator denial, explicit command permissions and both-endpoint PvP rules remain enforced. See [behavior and verification](docs/SEVENTEENTH_REVIEW_1.0.29.md).

CPlots 1.0.28 refunds wallet/bank debits if the canonical rent write fails, blocks spectator rent payloads, protects both door halves against zombie breaking and covers native Wither/dragon destruction hooks. Team renames update live/client labels and unloaded leases, including FTB property changes; startup repairs stale labels from older saves. The automatic build gate includes payment, rename and fresh-process restart regressions. See [behavior and verification](docs/SIXTEENTH_REVIEW_1.0.28.md).

CPlots 1.0.27 protects blocks from spreading fire and Enderman theft/placement, including lava ignition. Failed plot resets restore original blocks and inventories before retaining the original entities and tenancy. A pending recovery backup blocks further resets; operators can restore it with `/cplots plots recover <dimension> <protector x y z>`. The unused `combatLogTimeTicks` setting was removed; PvP-zone logout behavior is unchanged. `check` and `build` now run native gameplay regressions as well as unit tests, and CI saves their evidence before publishing a checked JAR. See [behavior and verification](docs/FIFTEENTH_REVIEW_1.0.27.md).

CPlots 1.0.13 aligns rent-type validation and packets, resolves PvP logout warnings through the same policy as the penalty, shares a background mine-work budget across dimensions, and fixes fallback team rename/departure handling. Install matching 1.0.13 client and server builds because the network protocol version changed. See [behavior and regression coverage](docs/SECOND_REVIEW_1.0.13.md).

CPlots 1.0.14 adds snapshot placement validation before cleanup, pauses automatic resets after permanent failures, checks spawn restrictions in the destination dimension, and removes block right-click INFO logging. Use matching 1.0.14 builds on client and server. See [behavior and regression coverage](docs/THIRD_REVIEW_1.0.14.md).

CPlots 1.0.15 validates saved entity/passenger types before resetting, shares a deterministic tie-breaker for overlapping plot selection, and computes rent quotes with exact integer arithmetic. Use matching 1.0.15 builds on client and server. See [behavior and regression coverage](docs/FOURTH_REVIEW_1.0.15.md).

CPlots 1.0.26 closes forced-crouch chest access, hopper transfers across protected boundaries, farmland trampling and harmful splash/lingering effects bypassing protection. Internal plot hopper automation and beneficial effects remain available. Non-fluid dispenser behavior is unchanged as requested. See [behavior and regression coverage](docs/FOURTEENTH_REVIEW_1.0.26.md).

CPlots 1.0.25 allows public trading-post use regardless of plot block-use rules and permits interaction with every CustomNPC model through both entity-interaction paths. Trading-post stock/settings and NPC damage protection keep their existing permissions. See [behavior and regression coverage](docs/PUBLIC_INTERACTIONS_1.0.25.md).

CPlots 1.0.24 protects dispenser fluid placement/pickup through the shared behavior dispatcher, checks piston sources/destinations/destruction, and protects non-living entities from player-owned explosions. Snapshot validation now checks entity equipment and displayed items, and larger paintings keep their attachment cells through resets. Dispenser protection covers vanilla/modded buckets and fluid-capability containers. See [behavior and regression coverage](docs/THIRTEENTH_REVIEW_1.0.24.md).

CPlots 1.0.23 applies plot rules to explosion damage and bucket placement/pickup, waits for loaded and tracked entities before snapshot operations, rejects ambiguous rent-type names, and samples bank balances once per second. All fluids using Minecraft/NeoForge's flowing-fluid system, including modded fluids, and registered adjacent fluid reactions stay within bounded residential/commercial plots by default; `Server.containPlotFluids` controls this behavior. Existing spills require cleanup. See [behavior and regression coverage](docs/TWELFTH_REVIEW_1.0.23.md).

CPlots 1.0.22 validates detached snapshot captures before atomically replacing saved files and restores complete mounted entity trees with fresh UUIDs. Failed capture or passenger restoration retains the previous snapshot or original entities as applicable. See [behavior and regression coverage](docs/ELEVENTH_REVIEW_1.0.22.md).

CPlots 1.0.21 protects non-player entities against every player-owned projectile type, including spectral arrows and tridents, and exempts server shutdown logouts from combat-log death. Normal PvP logout penalties remain enabled. See [behavior and regression coverage](docs/TENTH_REVIEW_1.0.21.md).

CPlots 1.0.20 removes replaced snapshot entities without creating extra death/container loot and clears previous-session definitions before startup loading. Valid cache recovery and failed explicit reload preservation remain supported. See [behavior and regression coverage](docs/NINTH_REVIEW_1.0.20.md).

CPlots 1.0.19 makes configured PvP logout death bypass vanilla join protection and defenses, and preserves full signed mine offsets in both network directions. Install matching 1.0.19 client/server builds: the network protocol changed to version 3. See [behavior and regression coverage](docs/EIGHTH_REVIEW_1.0.19.md).

CPlots 1.0.18 validates Region Protector and Mine Generator geometry input before submission and preserves pending edits/errors through window and GUI-scale changes. The mine shell toggle also validates before changing state. See [behavior and regression coverage](docs/SEVENTH_REVIEW_1.0.18.md).

CPlots 1.0.17 rejects invalid operator numeric input with a visible error and uses a shared 100-character plot-key limit across the editor, packets and definitions. Oversized saved keys remain intact until explicitly repaired. Use matching 1.0.17 builds on client and server. See [behavior and regression coverage](docs/SIXTH_REVIEW_1.0.17.md).

CPlots 1.0.16 blocks hopper access to mine palettes, validates configuration reloads before publishing related settings, and shares expiry checks during acceptor loading. Use matching 1.0.16 builds on client and server. See [behavior and regression coverage](docs/FIFTH_REVIEW_1.0.16.md).

CPlots 1.0.12 validates every position in multi-block placements, reduces repeated lease-expiry work, counts placement limits through loaded chunk sections, fixes signed/large plot-volume calculations, and reports operator snapshot results. Placement-limit checks never load chunks; incomplete or excessively large scans reject placement with an explanation. See [changes and regression coverage](docs/REVIEW_IMPROVEMENTS_1.0.12.md).

CPlots 1.0.10 moves F3+B plot boundaries to a client world-render hook and adds persistent, immediately applied boundary visibility/distance settings under Mods → CPlots → Config. It uses region bounds for visibility and distance, independently of protector camera culling. All 46 unit tests pass; the config GUI and save/reload were verified in two world-free client launches. Regions whose protector data is unavailable to the client still cannot render. See [verification and limitations](docs/PLOT_BOUNDARIES_1.0.10.md).

CPlots 1.0.9 removes rent-registration and other direct production console prints, retaining all 1.0.8 fixes. Registration logs at debug level only when adding a record or changing its type. All 40 unit tests pass, including repeated registration and persistence checks without launching Minecraft. See [release verification](docs/RENT_REGISTRATION_LOGGING_1.0.9.md).

The development build uses the CEconomy jar in `libs/` and downloads the other dependencies listed in `build.gradle`. Corpse 1.21.1-1.1.13 is optional.

Run with Java 21:

```powershell
./gradlew.bat build
./gradlew.bat runGameTestServer
./gradlew.bat runGameTestServer -PwithoutCorpse
./gradlew.bat runClient
```

## Persistent protection, maintenance and CEconomy integration

CPlots 1.0.7 uses CEconomy 1.0.4 and a world-owned plot ledger. Initially vacant plots preserve existing economy owners; actual tenancy transitions carry persistent security provenance across unloads/restarts. It includes the five 1.0.6 review fixes and safely denies spectator menus, including the vanilla menu-provider shortcut. Existing 1.0.5 team-save work is retained. See [spectator fix and current release verification](docs/SPECTATOR_MENU_FIX_1.0.7.md), [five review fixes](docs/REVIEW_FIXES_1.0.6.md) and [commands and ownership policy](docs/PERSISTENT_PLOTS_AND_ECONOMY.md).

The current fixes also include the [Rent Acceptor status layout](docs/RENT_STATUS_LAYOUT_1.0.7.md): separate countdown/limit/warning rows, wrapped warnings and reserved container/button space. Verification passed 16 client-rendered layouts at GUI scales 1–4, including smaller windows, alongside 39 unit tests and the 21 existing required GameTests.

## Existing saves

Back up the world and config before testing an upgrade. Registry IDs remain `cplots:region_protector`, `cplots:rent_acceptor` and `cplots:mine_generator`.

Settings remain under `config/cplots`. Team ownership and player data now belong to each world. Before the first launch of an existing world, copy the old `config/cplots/RegionTeams.json` and `PlayerData.json` to `<world>/data/cplots/`, preserving their filenames. Keep the other JSON settings in `config/cplots`. No automatic world conversion is performed.

New plot templates include their dimension in their path. Existing dimensionless templates under `<world>/generated/cplots/structures/plots/` remain readable in the Overworld. Epoch-based CPlots rent remains readable. Obsolete CalemiCrime nanoTime rent is not recovered; no grace period is granted. Legacy team position records without a dimension default to the Overworld.

## Verification and limits

The 1.0.7 release passes 39 unit tests, 21 required GameTests, and 11 isolated integration/restart GameTests against CEconomy 1.0.4. See [current results and logs](docs/SPECTATOR_MENU_FIX_1.0.7.md). Earlier permanent-save validation passed 22 GameTests with mapped-item registrations and a fresh-server restart, with BlockMigrator absent; earlier geometry validation also passed with and without Corpse. The previous client launch loaded block/menu/renderer resources.

Regression coverage includes mine palette and shell persistence, generation without consuming the palette, invalid palette safety, distant mine offsets, dimension-scoped global protection, region NBT, rent clock migration, immediate ownership release, wallet/bank payment accounting, real block menu validity, plot boundary inventories, packet bounds checks, and offline team ownership/member/ally changes.

Manual multiplayer interaction, menu appearance, FTB team changes, Corpse ageing, and optional Create/backpack/vehicle/gun integrations still need in-game testing. Legacy gun event classes are registered only when compatible with NeoForge. CEconomy's own fixes and test results belong to its separate project; this release uses its verified 1.0.4 artifact. A runtime without FTB could not be tested because the CEconomy dependency requires it. Live Sheets access was not exercised.

## Main fixes

- NeoForge payload networking, menu registration, registry arguments, data components and block entity serialization.
- Server-side packet permission, distance, region-size and rule-index validation.
- Region protection scoped to dimensions, persisted independently of loaded chunks and removed only on confirmed block removal; bucket and incoming player damage protection added.
- Epoch-based rent timers, immediate ownership/index updates, and checked wallet plus bank payments.
- Persisted mine settings, weighted palettes, bounded loaded-chunk generation, once-per-second fill checks and indexed mine effects.
- Plot templates scoped to dimensions, exclusive boundary restoration and loaded-chunk/build-height checks.
- Reconciled FTB membership and ownership, including offline ownership transfers and ally permission changes.
- Atomic UTF-8 world data writes; malformed files are preserved and reported rather than silently replaced.

Original systems by Calemi: https://github.com/Calemi/CalemiCrime-1.18

Legacy mine geometry, precedence and copied-NBT evidence are documented in [LEGACY_SAVE_COMPATIBILITY.md](porting/LEGACY_SAVE_COMPATIBILITY.md).

Permanent data ownership and remaining validation blockers: [PERMANENT_PERSISTENCE_VALIDATION.md](porting/PERMANENT_PERSISTENCE_VALIDATION.md).

## Optional plot definitions from Google Sheets

See [setup, state preservation and cache recovery](docs/PLOT_SHEETS.md). Remote loading defaults off and all source/credential settings are blank. The definition-only operator/console command is /cplots plots reload. Sheets authentication is bundled independently of CEconomy; existing economy integration remains.

