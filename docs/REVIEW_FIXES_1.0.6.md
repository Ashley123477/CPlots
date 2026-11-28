# CPlots 1.0.6 review fixes

This release retains the existing 1.0.5 team-save work and the persistent plot, maintenance and ownership-provenance implementation. The pre-change source/configuration snapshot is `porting/pre-five-review-fixes-20261007.zip`.

## Changes

- Definitions, operator packets and persisted ledger validation share one finite, positive duration limit: at most `Integer.MAX_VALUE` seconds. Fractional seconds round up. Existing saved terms above the former 8,760-hour ledger limit now load without changing paid deadlines, tenant identities or above-cap additions. Truly malformed/out-of-range ledger records still fail closed with the original file preserved; they are not deleted or refunded implicitly.
- Rental types resolve to configured spelling case-insensitively. Limits and ownership counts include legacy/imported spelling variants across dimensions. `residential` therefore uses the configured `Residential` limit rather than the unknown-type fallback.
- Client remaining rent, refill quotes and reset countdowns retain the synchronized server logical clock. Update tags refresh that clock on the server; client refresh calls cannot replace it with a local epoch clock. Maintenance adjustment and the paused clock are retained. Displays advance with the existing once-per-second server synchronization.
- Combat logout resolves the effective PvP rule using the departing player, including tenant overrides and equal-priority `PREVENT` conflicts. Player damage still requires explicit effective `ALLOW` at both player positions.
- Mine repairs preflight the complete offset, size and shell geometry before committing. Rejected corrections preserve the malformed original; accepted corrections clear the disabled state and serialize the corrected geometry. Both geometry-related operator packet commands use the atomic correction path.

Offline countdown, global maintenance, administrative additions above the refill cap and dimension-specific protection remain intact. Initially vacant plots retain existing owners. Real tenancy termination releases security once; later tenants inherit balances and trading-post stock. CPlots has no CalemiCrime runtime dependency.

## Coordinated dependency

CPlots requires **CEconomy 1.0.4 or newer** and compiles/tests against the current fixes artifact, `libs/ceconomy-1.0.4.jar`:

`A4F067114DB33CAA165FAAD9F6BEA6390E14499E68A9FED020F6A526147F9DD3`

The artifact was copied from CEconomy's current release output and hash-compared. It preserves the external security API and fixes native bank removal and cleared-owner serialization. CPlots' earlier trading-post serialization mixin is removed. Ownership release, repeat rental and native restart tests pass without it. Use matching updated CEconomy versions on client and server; its current fixes include networking changes.

## Verification

Verified on 2026-10-07 against CEconomy 1.0.4: **37 unit tests, 21 required GameTests, and 10 isolated integration/restart GameTests passed**. The offline release build also passed. The separate-JVM pairs cover review fixes, ledger behavior, ownership provenance, team saves and definition-cache recovery.

Release: `build/libs/cplots-1.0.6.jar` (6,029,841 bytes).

SHA-256: `6EF3CB21CFA0DAC2C50C510F340327A4BF759E7B0F7AAFD871446FED2A3BBB8B`.

The packaged metadata reports CPlots 1.0.6 and CEconomy `[1.0.4,)`. Archive inspection confirms the Google authentication bundle is present, test classes/fixtures and the removed trading-post workaround are absent, and CEconomy/CalemiCrime implementations are not bundled.

Run with Java 21 and the dependency cache available:

```powershell
./gradlew.bat test --offline
./porting/test-review-fixes.ps1
./gradlew.bat build --offline
```

The focused unit tests cover duration boundaries, fractional seconds, cached definitions, serialized long paid terms, canonical limits and legacy ownership counts. Dedicated `runReviewFixes` and `runReviewFixesRestart` GameTests exercise real operator handlers, synchronized update-tag timing, paused maintenance, effective logout rules, both PvP endpoints, rejected/accepted mine corrections, actual ledger startup validation, above-cap rent and a separate-JVM native disk reload.

Existing required GameTests and ledger, ownership, team-save and definition-cache preparation/restart pairs are also run. Ownership fixtures cover initial owners, real termination, one-time release, later local ownership, subsequent tenants and preserved money/stock. Only synthetic development test worlds/configurations are used. The definition fixture now commits its rule override through `markUpdated` and specifies its occupied duration explicitly, so asynchronous ledger synchronization and previous reload attempts cannot invalidate the fixture.

Logs: `porting/review-fixes-unit-tests.log`, `porting/review-fixes-required-tests.log`, `porting/review-fixes-integration.log`, `porting/review-fixes-restart.log`, `porting/review-fixes-{ledger,ledger-restart,owners,owners-restart,teams,teams-restart}.log`, `porting/plot-loading-gametest.log`, `porting/plot-cache-restart-gametest.log`, and `porting/review-fixes-release-build.log`.

## Scope and limits

No deployment, original-world changes, installed-pack changes or playerdata edits were performed. Synthetic tests do not depend on whole-world migration readiness. Manual multiplayer GUI appearance, real FTB promotion/demotion events, live private Sheets authentication and optional gun/vehicle/backpack/Create integrations remain unverified. Client timing is covered through the actual update-tag/NBT path, without launching a multiplayer GUI session. Existing test-world remote Sheets requests can report HTTP 401; local fixtures and preserved-cache restart tests remain independent of that service.
