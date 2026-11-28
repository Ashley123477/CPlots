# CPlots 1.0.23

## Changes

- Explosions filter their affected block list through the effective block-breaking rule. Player-owned TNT uses the responsible player's tenant overrides and existing creative-operator exemption; unowned explosions use the region's base rule. Denied chests retain their blocks and contents. Existing entity-damage protection remains separate.
- Bucket pickup checks breaking permission and bucket emptying checks placement permission, in addition to the existing use checks. Waterlogging checks the actual container block, while ordinary pouring checks the adjacent destination. Replacing a non-fluid block also checks breaking permission. Denial leaves the fluid and bucket intact.
- Snapshot save and load require every covered chunk's entity data to finish loading and its sections to be accessible. Loading block data alone is insufficient. Unready operations leave snapshots, cached templates, entities and tenancy intact. Automatic reset uses the existing five-second transient retry interval instead of permanent suspension.
- Rent-type configuration and definition-store validation reject case-insensitive duplicate names, including conflicting limits such as `Residential:3` and `residential:1`. Failed combined reloads preserve all active maps, the definition revision and last-valid cache. Legacy single-type spellings still resolve case-insensitively.
- Rent screens sample a connected bank once every 20 client ticks. Rendering reads that sample without traversing the currency network. Wallets skip bank scans; removing a wallet refreshes the bank immediately, and disconnected banks are sampled at the same bounded interval.
- All fluids using Minecraft/NeoForge's flowing-fluid system, including modded fluids, are contained within bounded residential/commercial plot borders by default, including downward movement, flow into plots and flow between neighboring plots. The guard is installed on the shared `FlowingFluid` implementation, without fluid IDs or water/lava tag restrictions, and covers NeoForge `BaseFlowingFluid` subclasses. Registered adjacent fluid interactions, such as water turning lava into obsidian, obey the same boundaries. Normal flow and reactions within a plot or in unclaimed space remain enabled. Vacancy does not disable containment. Overlaps use the existing deterministic priority/key ordering. Global regions and `NONE` regions do not create fluid borders.

Set `Server.containPlotFluids=false` in the common CPlots config to restore normal cross-border flow and reactions. Existing spills are not automatically removed. This protects native flowing fluids and the NeoForge fluid-interaction registry; another mod that writes fluid blocks directly without those paths must supply its own integration. Fluid-related fire propagation is outside this change.

Protocol 3 and the native snapshot schema are unchanged. Install the new build on client and server.

## Regression checks

```powershell
./porting/test-twelfth-review.ps1
./gradlew.bat build --offline --console=plain
```

The script checks explicit Minecraft success markers alongside exit codes. It runs unit tests, seven focused native scenarios, the 23 base tests, native snapshot/mine restart fixtures, mounted-entity snapshot/restart tests, malformed snapshot and retry tests, entity cleanup tests, configuration reloads, projectile protection, operator feedback and rent/economy integration with a fresh-JVM reload. The legacy mine restart loads its optional fixture mods so its saved modded item IDs can resolve. Development tests, fixture mods and test templates are excluded from the release archive.

The fluid test discovers every registered placeable source fluid and exercises native sideways/downward movement, incoming flow, neighboring plots, normal internal/wilderness flow and the config switch. The script also runs it with Crime Additions and Mekanism enabled. A separate case checks boundary water/lava reactions. Bucket tests exercise allowed/denied placement and collection, waterlogged targets, creative operators and tenant overrides. Native TNT tests preserve denied chest contents while permitting allowed/operator/tenant explosions. Snapshot tests simulate hidden sections and pending native entity I/O, verify exact saved bytes/cache identity/timestamps and tenancy preservation, then restore readiness and retry. Type reload tests retain active configuration and cached bytes after duplicate rejection. Unit tests verify cache scan frequency, wallet transitions, clock rollback and bank disappearance/reappearance.

Distant legacy snapshot fixtures now explicitly load and track their entity chunks before performing snapshot operations. The weighted legacy mine fixture uses a clear, separate region so neighboring GameTest control blocks cannot cause intentional mine skips and invalidate its expected random sequence.

## Verified results (2026-10-17)

- **83 unit tests passed**, with no failures, errors or skipped tests.
- **55 required Minecraft GameTests passed across 15 successful launches**, including seven focused scenarios, 23 base cases, legacy and mounted-entity restarts, existing snapshot/retry/cleanup tests, configuration reloads, projectile protection, operator feedback and rent/economy integration/restart.
- The final offline build passed and published `../LATEST BUILT JARS/cplots-1.0.23.jar` (6,089,182 bytes). Archive verification confirmed version 1.0.23, protocol 3, all new helpers/mixins, matching staged/published bytes and exclusion of development tests, templates and fixture mods.
- Compiled screen inspection confirmed one bank lookup in the sampled supplier and no bank lookup in rendering. No screen layout changed; the regression checks cover sampling behavior without a new client rendering run.
- SHA-256: `8B48A41A8333027F785D8E80F1A62C4664F9CA75C5D3591595BD81283545BF02`.

Logs: `porting/twelfth-review-focused.log`, `porting/twelfth-review-run*.log`, `porting/twelfth-review-suite.log`, `porting/twelfth-review-build.log`, `porting/twelfth-review-native-audit.log` and `porting/twelfth-review-archive-audit.log`. Unit report: `build/reports/tests/test/index.html`. The suite was resumed with `-SkipFocused -SkipBase` after enabling the optional legacy restart fixture dependencies; the final audit checks every successful launch explicitly.

## All-fluid coverage follow-up

The original production guard already covered modded fluids through the shared flow implementation; no whitelist or water/lava-specific test is present in the guard. The regression matrix now discovers all registered placeable fluids, and the suite includes an additional launch with the optional Crime Additions/Mekanism fixtures.

`./gradlew.bat test runTwelfthReview -PfullMineFixtures --offline --console=plain` passed all seven required native tests and all 83 unit tests. The fluid matrix passed for **31 source fluids**: two vanilla fluids, 18 Mekanism fluids and 11 Crime Additions fluids, covering both their source and generated flowing states through actual native spread. Tested examples include sulfuric/hydrofluoric/hydrochloric acid, brine, lithium, steam, nutritional paste, molten obsidian/redstone, opium, latex, sewage, light/heavy oil, refined fuel, money ink and venom. Fluids that have no placeable world block are excluded from the flow matrix because they cannot spill as world fluids. Log: `porting/all-fluids-focused.log`.

The offline release build passed. The published 1.0.23 JAR retains the SHA-256 above: the follow-up changes regression coverage and documentation, with no production behavior change required. Verification: `porting/all-fluids-build.log` and `porting/all-fluids-audit.log`.
