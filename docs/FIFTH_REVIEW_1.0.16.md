# CPlots 1.0.16

## Changes

- Mine Generator palettes expose no sided automation slots and deny automated insertion/extraction, including the unsided container extraction predicate. Vanilla hoppers and hopper minecarts cannot edit weights or take palette blocks. The operator menu retains its existing insertion, pickup and permission checks. Palette persistence and regeneration are unchanged.
- `/cplots reload` stages rent types, block placement limits and plot definitions before publishing any active settings. Local-mode reloads require valid local definitions and a successful atomic cache commit. A failure preserves the active maps, their revision and the last-valid cache; the operator gets an error and the command returns zero. The reload no longer hides invalid local definitions by falling back to an older cache.
- In remote mode, a general reload validates the existing last-valid cache when present; otherwise it validates local definitions. `/cplots plots reload` remains the command for a fresh remote download. Both modes validate definitions against the candidate rent types, preventing a failed removal of a still-used type from exposing its fallback rental limit.
- A successful general reload invalidates obsolete async generations, replaces the definition executor and publishes the related maps together on the server thread. Existing occupied terms, live teams and player data remain intact. Definition revisions refresh vacant/reset acceptors, so this operation no longer writes the Dirty marker or reloads world-owned team objects. Team changes should use team commands or the authoritative FTB integration.
- Rent-type candidates are validated without changing the active map. Block-placement configuration now rejects null entries, unavailable block IDs and negative limits/scaling counts during loading, before publication.
- Loading an existing rent acceptor uses `expireIfNeeded()` rather than forcing a full expiry pass. Loads in an already-checked server tick/epoch second share that result. Pending mutations, a new tick or a changed epoch still trigger expiry, and expired leases still release security.

Publication is coordinated on the server thread with validation and cache I/O completed first. This retains the existing cache writer's atomic-replacement requirement; process crashes and arbitrary mod callbacks remain outside multi-file transaction guarantees. Administrative source files remain on disk when a reload is rejected.

## Regression checks

```powershell
./porting/test-fifth-review.ps1
./gradlew.bat build --offline --console=plain
```

`runFifthReview` runs three native Minecraft scenarios in the isolated `run-fifth-review` directory:

- Actual hopper insertion/extraction attempts and a correctly positioned hopper minecart; 40 ticks of normal hopper activity; unchanged palette weights; and retained operator menu insertion/pickup.
- The real `/cplots reload` command rejects a removed but still-referenced type, invalid type limits, an unavailable placement block, malformed definitions and a blocked cache commit without partial publication. Repair publishes all settings together. Cached remote-mode reload, queued async reload cancellation and a fresh async reload after executor replacement are exercised. Occupied terms and live team/player objects survive.
- Two batches of 1,000 acceptor-load calls count full lease traversals in a checked tick/second, including a later tick. A pending expiry then releases the tenant and records security provenance. Traversal counts verify the optimization without depending on machine timing.

The script also runs the existing unit, base, focused, integration and restart suites. `-SkipFocused` reuses an immediately preceding successful fifth-review log. Development test classes and templates are excluded from release JARs.

## Verified results (2026-10-17)

- **62 unit tests passed**, with no unit failures or errors.
- **44 required Minecraft GameTests passed**, including the three new scenarios and all 41 existing base, focused, integration and restart tests.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.16.jar` (6,057,545 bytes).
- Archive checks verified version 1.0.16, the changed implementation classes, exclusion of development tests/templates, and matching staged/published hashes.
- SHA-256: `29427FE67E5730C19584BF7ED6F3E5B9A92BF3F3099BF621CF4464242AF1CE69`.
- Logs: `porting/fifth-review-compile.log`, `porting/fifth-review-focused.log`, `porting/fifth-review-suite.log`, `porting/fifth-review-build.log`, and the existing suite logs. Unit report: `build/reports/tests/test/index.html`.
