# CPlots 1.0.12 review improvements

## Changes

- Multi-block placement checks examine every unique snapshot position and its actual tentative block type. Any protected position, residential Trading Post restriction, or exceeded placement limit cancels the complete event. NeoForge restores the original blocks and item stack. The existing Create deployer policy is preserved independently at each position.
- Hot rent ticks, type-count queries, and tenant lookups share an expiry pass within each server tick and epoch second. Changed lease records invalidate that check; team deletion forces immediate expiry. Explicit expiry calls, payments, and administrative operations retain immediate checks. Each expiry pass uses a set of existing team IDs instead of searching all teams for each lease.
- Placement limits use normalized AABB volume with checked `long` multiplication and exact integer rounding. Scaled limits no longer become negative for signed legacy geometry or overflow an `int`; an unrepresentable limit saturates at `Long.MAX_VALUE`.
- Block counts read fresh loaded chunk sections. Palette tests skip absent block types, uniform sections use arithmetic, whole mixed sections use palette counts, and partial sections inspect only the plot intersection. A block/plot pair is counted once per placement; counting stops when its limit is exceeded. No persistent cache can become stale after external edits.
- Counting never loads chunks. A placement requiring an unavailable chunk is rejected with an explanation. Work is capped at 8,192 intersecting 16x16x16 sections; this accommodates every valid 256-axis editor region, including unaligned bounds. Excessive legacy bounds or overflowing volume reject the limited placement without modifying saved geometry.
- Operator save/load requests now report success or an actionable failure through vanilla chat, including the Rent Acceptor's load button. Reasons include missing templates, mismatched snapshot dimensions, unavailable chunks, invalid bounds/type, control blocks inside a snapshot, failed validation/write/placement, and an unlinked acceptor. Automatic resets remain quiet. Snapshot-volume preflight also avoids multiplication overflow.

## Regression coverage

Six added unit tests cover signed geometry, volumes beyond integer range, checked overflow, empty-region safety, exact scaled-limit rounding, and saturated/fixed limits. The existing registration harness includes the new team-deletion expiry dependency.

`runReviewImprovements` runs one sequential scenario in `run-review-improvements`, using actual Minecraft item placement and NeoForge rollback for beds and doors. It also checks secondary block types and combined limits, signed legacy placement limits, fresh uniform/mixed/partial section counts, early exits, unavailable-chunk safety, work bounds, repeated tenant lookups, same-tick lease changes/team deletion, and the real operator packet handlers' messages and restored blocks. Its classes and template are excluded from release JARs.

Run from the project with Java 21 and cached dependencies:

```powershell
./gradlew.bat test --offline
./gradlew.bat runReviewImprovements --offline
./porting/test-review-fixes.ps1
./gradlew.bat build --offline
```

The shared workspace release script writes the checked JAR to `../LATEST BUILT JARS/cplots-1.0.12.jar`, with intermediates under `.staging/cplots/`. GameTest verification requires an `All N required tests passed` log marker; a successful Gradle exit alone does not prove Minecraft ran tests.

## Verified results (2026-10-17)

- **54 unit tests passed**, including all six new placement-limit tests.
- **33 required Minecraft GameTests passed**: the 21-test base suite, the new placement/counting/expiry/feedback scenario, and 11 menu, review-fix, ledger, ownership, team-save, and definition-cache integration/restart tests.
- The 1.0.12 build passed. Archive inspection verified its version, the new placement counter, and exclusion of development tests/fixtures.
- Logs: `porting/review-improvements-release.log`, `porting/review-improvements-integration-suite.log`, `porting/review-fixes-*.log`, `porting/plot-loading-gametest.log`, and `porting/plot-cache-restart-gametest.log`. Unit details are in `build/reports/tests/test/index.html`.

## Remaining environment-dependent validation

Live private Sheets access still requires a configured server service account and spreadsheet. Remote parsing/authentication behavior and cache recovery are covered by fixtures. Real multiplayer GUI interaction and optional Create/backpack/vehicle/gun integrations require the corresponding clients and modpack; these are not claimed as tested by the synthetic server suite.
