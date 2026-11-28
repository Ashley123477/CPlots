# CPlots 1.0.20

## Changes

- After successful snapshot placement, the original captured non-player entities are discarded instead of killed. Replacing an equipped mob no longer creates death loot or XP alongside its restored replacement. The captured list excludes newly restored entities and players; entities outside the plot are unaffected.
- Old inventory entities are cleared before discard because vanilla container vehicles also drop contents during removal. Pending vehicle loot tables are cleared first to avoid generating their contents during cleanup. This affects only the old entities after successful placement; the restored snapshot keeps its saved inventories and pending loot tables. Existing snapshot validation and failed-placement behavior remain in place.
- Item-frame map markers and stack references are detached explicitly, preserving vanilla's map bookkeeping without invoking entity death handling or dropping the map.
- Fresh definition initialization publishes an empty session snapshot before trying local definitions or the validated last-valid cache. If neither is usable, the new session has no active definitions, rather than retaining a previous world's in-memory map. The revision advances and the new store's active map matches the public map. Existing malformed sources/cache remain on disk for repair.
- Startup still recovers a valid current cache and loads valid local definitions. Explicit reload failures retain their active snapshot, revision and cache through the existing separate reload path. Saved acceptor terms, file keys, teams and paid deadlines are not cleared when definition startup fails. A vacant acceptor whose definition is unavailable rejects new rental payments; occupied leases retain their saved terms.

The network protocol remains 3 and the native save format is unchanged. No world conversion is required. Snapshot operations retain their existing synchronous placement and mod callbacks; this does not add a rollback transaction for arbitrary placement failures.

## Regression checks

```powershell
./porting/test-ninth-review.ps1
./gradlew.bat build --offline --console=plain
```

The script runs all unit tests, three new native scenarios, the base GameTests, snapshot validation/retry/entity tests, configuration reload tests, integration/restart tests and definition/cache restart tests. `-SkipFocused` reuses immediately preceding successful focused results. Explicit Minecraft success markers are checked alongside process exit codes. Development test classes/templates are excluded from release archives.

- Three consecutive resets of an equipped zombie, a filled chest minecart, an unopened loot-table minecart and a saved loose item preserve exactly the snapshot contents. Every original entity is immediately removed, including transient XP; there are no extra loose diamonds, container contents, other loot or XP. An entity outside the plot remains alive. The unopened replacement retains its pending loot table.
- An additional reset removes an unsaved item frame and its native saved-map marker without creating a loose map item.
- In both local and remote modes, simulated consecutive sessions first load a valid definition, then change the available rent types and provide malformed local/cache files. Fresh startup leaves the active map empty, advances its revision and preserves the exact malformed source bytes. An occupied paid lease survives native ledger reapplication; a vacant retired-key acceptor rejects payment without mutation.
- Valid cache fallback, valid local loading and remote-mode cache recovery replace stale in-memory definitions. A failed explicit reload preserves its active map identity, revision and cache; a repaired reload publishes successfully. Test config files and temporary gamerules are restored afterward.

Logs: `porting/ninth-review-focused.log`, `porting/ninth-review-suite.log`, `porting/ninth-review-run*.log`, `porting/ninth-review-test.log`, `porting/plot-loading-gametest.log`, `porting/plot-cache-restart-gametest.log` and `porting/ninth-review-build.log`. Unit report: `build/reports/tests/test/index.html`.

## Verified results (2026-10-17)

- **81 unit tests passed**, with no failures, errors or skipped tests.
- **39 required Minecraft GameTests passed**: three new scenarios, 23 base tests, nine snapshot/reload tests, two integration/restart tests and two definition/cache restart tests. The final map-cleanup addition was followed by successful focused, base and entity-snapshot reruns.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.20.jar` (6,075,250 bytes).
- Archive verification confirmed version 1.0.20, unchanged protocol 3, both changed implementation classes and the packaged discard/container/map cleanup calls, exclusion of development tests/templates and matching staged/published hashes.
- SHA-256: `299592987D49D3FBF312F561DA4DD329ED531C271B393B9DB904F3557EF7B63A`.
