# CPlots 1.0.13

## Changes

- Rent types have one shared 100-character contract for plot definitions, configured type names, operator editing and all relevant packets. The editor restores the full value after setting that limit. Invalid configuration is rejected before replacing the active type map; legacy invalid acceptors show an operator warning instead of sending an oversized request. The network protocol is now version 2; client and server must both use 1.0.13.
- Logout warnings run once per second per player and use exactly the same effective-rule policy as logout penalties. This includes priority conflicts, tenant overrides, persistent unloaded regions, the feature toggle, and creative/spectator exemptions. Existing corpse-ageing behavior is unchanged.
- Automatic mine fill scans and regeneration share **8,192 visited cells per server tick across all dimensions**. The scheduler rotates through loaded mines in slices of at most 1,024 cells. Empty or blocked jobs yield their slice; control blocks are preserved and palette items are never consumed. Palette weights are captured at the beginning of a regeneration pass, so inventory edits take effect on the next pass.
- Mine work never loads chunks. A running job pauses before accessing an unavailable chunk and retries after 20 ticks. Failed reset preparation, including an absent shell item, retries after 100 ticks. Geometry/shell edits cancel obsolete work. Timers persist a pending regeneration as `Time=0`; an interrupted pass starts again from the beginning after an unload or server restart, using the saved geometry and palette.
- `resetMine()` returns whether work was accepted. Regions of at most 1,024 cells still complete immediately for existing small administrative/API calls; larger regions are queued. `getFillPercentage()` similarly returns the last completed sample for a large region while requesting a fresh background scan. The automatic ticker always delegates cell processing to the shared scheduler. Large mines therefore take several ticks to scan or regenerate, and regeneration is visibly progressive.
- Fallback team commands reject duplicate names case-insensitively while permitting a case-only rename of the same team. A member departure preserves a nonempty team and transfers ownership as before. The last member's departure deletes the empty team and immediately expires its leases, preserving the existing security-release provenance. FTB name synchronization keeps its own naming policy.

## Regression checks

```powershell
./porting/test-second-review.ps1
./gradlew.bat build --offline
```

The packet tests exercise real byte-buffer encoders/decoders at 50, 51, 64 and 100 characters, including Unicode, and reject over-limit input. The isolated registration harness also exercises local team collision checks, ownership succession, last-member removal, expiry notification, and disk reload without FTB classes.

`runSecondReview` checks effective warning/penalty decisions; explicitly registered fallback commands in the real server dispatcher; lease/security release; failed-shell retry delay and repair; bounded slices; two competing mines sharing one budget; background fill checks; and a partial native save. The separate `runSecondReviewRestart` JVM loads that checkpoint and verifies the pending pass completes without consuming its palette. The fallback command fixture uses the installed FTB libraries required by CEconomy; it does not claim full-mod runtime validation without FTB.

The script also runs the previous focused scenario and existing 21-test base suite, menu, review-fix, ledger, ownership, team-save and definition-cache restart scenarios. All tests use isolated development worlds. Development classes and templates are excluded from release JARs.

## Verified results (2026-10-17)

- **58 unit tests passed**, including the four new packet/definition contract tests and the expanded fallback team harness.
- **35 required Minecraft GameTests passed**: 21 base tests and 14 focused/integration/restart scenarios. The final mine scenario and its separate-JVM restart were rerun after the last lifecycle change.
- `build --offline` passed and published `../LATEST BUILT JARS/cplots-1.0.13.jar`. Archive checks confirmed version 1.0.13, the new rent-type and mine-work classes, and exclusion of development tests and templates. Staged and published JAR hashes matched.
- Logs: `porting/second-review-suite.log`, `porting/second-review-final-*.log`, `porting/review-fixes-*.log`, `porting/plot-loading-gametest.log`, and `porting/plot-cache-restart-gametest.log`. Unit details: `build/reports/tests/test/index.html`.

Live Sheets access and real multiplayer/optional-mod UI testing still require their configured external environments.
