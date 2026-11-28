# CPlots 1.0.22

## Changes

- Snapshot capture uses a detached structure instead of mutating the cached template. Complete captured block/item/entity data is validated before writing. The compressed NBT is written to a temporary sibling file and committed through atomic replacement. A validation/write failure retains the previous file, cached template and save timestamp. The cache is invalidated only after the new file is committed.
- Entity capture writes each vehicle/passenger tree once, using native entity NBT and the existing native structure schema. Mounted mobs no longer create empty duplicate top-level records. Players are excluded. Riding groups that cross snapshot bounds are refused with an operator message, preserving the existing snapshot.
- Loading decodes the full entity forest before world cleanup, validates that every passenger was recreated, gives all roots/passengers fresh UUIDs, and positions riders on their vehicles. It handles valid existing Passengers NBT as well as newly saved snapshots. Unknown entity IDs and inventory data remain subject to the existing validation guards.
- Block placement still uses vanilla structure placement and the CEconomy preservation processor. Prepared entities are spawned separately because vanilla structure placement does not restore Passengers NBT. If a spawn hook rejects a member, partial replacement entities are discarded without loot, original entities remain and the tenancy is not completed. Successful replacement retains the prior discard/container/map bookkeeping.

The protocol remains 3 and snapshot files retain the native structure format. No world conversion is required. Snapshot blocks are still placed synchronously with mod callbacks; an entity spawn rejection does not roll back already placed blocks. Invalid snapshots produced by earlier mounted-mob captures remain rejected and should be saved again with this version.

## Regression checks

```powershell
./porting/test-eleventh-review.ps1
./gradlew.bat build --offline --console=plain
```

The script runs all unit tests, three new native scenarios and a fresh-JVM restart scenario, followed by the base GameTests, existing snapshot validation/retry/entity tests, operator feedback tests and integration/restart tests. Explicit Minecraft success markers are checked alongside process exit codes. `-SkipFocused` reuses immediately preceding successful focused results. Development test classes and templates are excluded from release archives.

- A boat with a pig and nested chicken, plus a chest minecart carrying an equipped zombie, survives three repeated resets. Each of the five entities appears exactly once, retains its riding relationship/equipment/inventory, and has a fresh UUID. Old entities are removed without extra loose items or XP. Only the two roots are saved as top-level entity records.
- A fresh JVM reads the saved native snapshot and restores both riding trees with their inventories/equipment.
- A capture containing an unresolved saved inventory item is rejected without changing prior snapshot bytes, cached template identity or save time. A passenger outside the bounds also refuses capture without changing the saved snapshot. The old valid file still loads successfully afterward.
- A valid legacy native structure with Passengers NBT restores its passenger. A native entity-join hook rejecting the chicken makes the operation fail, removes the partially added replacement boat, and leaves the original boat/chicken and occupied tenancy intact. After removing that hook and advancing only the retry gate, an automatic reset succeeds without changing the snapshot/settings. Spawn rejections use the existing bounded transient retry policy.

Logs: `porting/eleventh-review-focused.log`, `porting/eleventh-review-final-focused.log`, `porting/eleventh-review-suite.log`, `porting/eleventh-review-run*.log` and `porting/eleventh-review-build.log`. Unit report: `build/reports/tests/test/index.html`.

## Verified results (2026-10-17)

- **81 unit tests passed**, with no failures, errors or skipped tests.
- **39 required Minecraft GameTests passed**: three new scenarios, one fresh-JVM scenario, 23 base tests, nine existing snapshot/reload tests, one operator feedback test and two integration/restart tests.
- The final transient spawn retry change was followed by successful focused and fresh-JVM reruns. The two shared-world run tasks now enforce ordering even in a combined Gradle invocation; explicit success markers were verified for both JVMs.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.22.jar` (6,080,950 bytes).
- Archive verification confirmed version 1.0.22, unchanged protocol 3, packaged validation/atomic-write/passenger-restoration code, exclusion of development tests/templates and matching staged/published hashes. No client screen behavior changed, so client rendering tests were not rerun.
- SHA-256: `2C8D65FB0FB64C475B4F40B65266D6027FEBA30FC89A6687C0636C4F77624038`.
