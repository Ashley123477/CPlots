# CPlots 1.0.14

## Changes

- Snapshot validation checks positive dimensions, nonempty placement content, available palettes, block positions and palette indices before cleanup. The effective loaded template is checked too, including templates supplied through vanilla's cache. Empty or malformed snapshots leave existing inventories, water and entities intact. Disk/resource snapshots refresh vanilla's cached copy when loaded, so an external repair takes effect.
- Existing non-player entities are selected with a bounded spatial query and removed only after placement succeeds. The query captures existing entities before placement so newly restored snapshot entities survive. Vanilla generates new UUIDs for restored entities.
- Automatic reset attempts have a 100-tick (five-second) retry interval. Failures caused by unavailable chunks retry after that interval without loading chunks. Invalid geometry, snapshots or other permanent failures suspend placement attempts until an input changes; the interval then applies to inexpensive revision checks. Revisions cover snapshot file timestamps, sizes and file identities; legacy snapshot files in the overworld; plot geometry/type; the maximum volume setting; and resource reloads. A successful save clears suspension, and manual loads bypass it. Retry state is transient, so an unloaded/restarted protector makes one new attempt.
- The rent acceptor ticker uses the guarded automatic reset path. A permanent failure produces a warning explaining that the reset is suspended; snapshot validation retains its existing deduplicated diagnostics.
- Spawn protection uses the destination dimension supplied by `PlayerSetSpawnEvent`. Same-dimension checks, administrator exemptions and clearing a spawn remain supported.
- Removed the INFO message emitted for block right-clicks.

World placement remains synchronous and invokes normal mod placement callbacks. The validation guards malformed snapshots and vanilla's placement prerequisites; arbitrary third-party callback exceptions and process interruption remain outside transaction guarantees.

## Regression checks

```powershell
./porting/test-third-review.ps1
./gradlew.bat build --offline --console=plain
```

`runThirdReview` runs three native Minecraft GameTests in an isolated development world. They exercise empty on-disk and cached templates, invalid palette indices and block coordinates, preservation of existing inventory/water/entities on rejection, repaired template loading, entity restoration without duplication, permanent failure suspension, delayed transient retries, geometry repair, manual retry, and cross-dimension/same-dimension/null spawn events.

The script then runs the existing unit and integration/restart suites. Development test classes and templates are excluded from release JARs.

## Verified results (2026-10-17)

- **58 unit tests passed**, with no failures or errors.
- **38 required Minecraft GameTests passed**, including the three new scenarios and all 35 existing base, focused, integration and restart tests.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.14.jar` (6,055,222 bytes).
- Archive checks verified version 1.0.14, the changed implementation classes, exclusion of development tests/templates, and matching staged/published hashes.
- SHA-256: `72BCA5C71DA271A209C362C646232665022B0DA29A647B704BC31830339C6550`.
- Logs: `porting/third-review-suite.log`, `porting/third-review-focused.log`, `porting/third-review-build.log`, and the existing suite logs named in `docs/SECOND_REVIEW_1.0.13.md`. Unit report: `build/reports/tests/test/index.html`.
