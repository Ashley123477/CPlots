# CPlots 1.0.24

## Changes

- Fluid dispenser actions are checked before invoking the registered behavior. The guard recognizes all `BucketItem` and `DispensibleContainerItem` implementations, plus items exposing NeoForge's fluid-handler capability; it has no fluid ID or tag whitelist. Cross-border actions obey `Server.containPlotFluids`. Pickup checks breaking and use permissions; placement checks placement and use permissions, plus breaking permission when replacing a non-fluid block. Capability-only containers can implement either direction, so they conservatively require both breaking and placement permission. Denied actions keep the original stack and world state. Ordinary non-fluid dispensing is unaffected. CPlots does not assign an owner to redstone machinery, so these checks use base region rules.
- Piston preflight checks the extending/retracting head, every resolved movement source/destination and blocks that would be destroyed. Slime/honey payloads are included through the native structure resolver. Normal retraction does not check an unrelated block two cells away. Sticky retraction uses a read-only resolver preview of the pending head removal, because NeoForge fires the pre-event before vanilla removes that head. Cancelling a move does not temporarily alter world blocks. Base breaking/placement rules apply to actorless machinery.
- Player-owned explosions remove protected non-living targets from their affected-entity list, covering item frames, dropped items and vehicles. Effective entity-damage rules, tenant overrides and the existing creative-operator exemption apply. Living damage/PvP still use their existing guards; unowned explosion entity behavior remains unchanged.
- Snapshot validation checks entity `HandItems`/`ArmorItems`, displayed and worn item fields, and normal serialized stacks in modded slots/nested data. Empty equipment slots are supported. Unknown items/components, legacy/unconverted counts and malformed equipment lists refuse capture/reset before cleanup. Equipment slot names are interpreted on saved entity data, avoiding assumptions about unrelated mod block fields. Rejected loads preserve snapshot bytes, cached template identity, existing equipment/entities and tenancy.
- Snapshot restoration positions block-attached entities using their saved attachment cells and relative translation. It no longer feeds a painting's rendered center back into an API that interprets that position as its attachment cell. Variants, facing, UUID replacement and mounted-entity restoration retain their existing behavior.

Protocol 3, native snapshot format and the default enabled fluid-containment config remain unchanged. Existing spills require cleanup. The dispatcher guard covers registered dispenser behaviors acting on the usual front cell; a mod with a separate machine or custom placement location needs its own integration.

## Regression checks

```powershell
./porting/test-thirteenth-review.ps1
./gradlew.bat build --offline --console=plain
```

The script verifies native Minecraft success markers alongside exit codes. It runs unit tests, the eight new native cases with and without fixture mods, prior all-fluid/bucket/TNT/readiness/type cases, 23 base tests, native save/restart fixtures, mounted-entity snapshot/restart tests, malformed-snapshot/retry and entity-cleanup cases, projectile protection, operator feedback, and rent/economy integration with restart. Shared-world runs execute sequentially. Development tests/templates and optional fixture mods are excluded from the release JAR.

- The dispenser matrix checks every registered placeable fluid's bucket: boundary denial, placement/breaking/use denial, allowed placement/pickup, and internal plot operation. It also verifies ordinary non-fluid item dispensing remains available.
- With fixture mods, this covers **31 fluids** (two vanilla, 18 Mekanism and 11 Crime Additions). Mekanism's existing behaviors run normally. Crime Additions 1.0.7 omits dispenser registrations for its 11 buckets; the test temporarily installs vanilla's generic container behavior for those buckets and removes it afterward. This exercises their actual fluid/container implementations through the guard without adding registrations to production.
- A Mekanism fluid tank supplies a non-bucket fluid-capability fixture. Custom registered fill/empty behaviors cannot run, mutate the world or consume the stack when denied, and run normally when allowed.
- Live ordinary/sticky pistons preserve prohibited destinations/sources and resume after real protector rule changes. Event preflight also checks fragile destruction, sticky pulls, normal retraction and attached slime payload destinations. Long-running fixtures use real ledger-backed protector blocks.
- TNT retains protected item frames and displayed diamonds while allowed and creative-operator explosions still affect them.
- Unknown hand/armor/display items, unresolved item components, legacy counts and malformed lists refuse reset while retaining original equipped entities, the occupied tenancy, exact file bytes and the cached template. Repaired native data restores the original diamond and helmet.
- Five painting variants (1×1, 2×1, 1×2, 2×2 and 4×4) in all four horizontal directions survive two complete save/load resets each, retain their exact attachment cell/variant/facing and survive native hanging-entity support checks.

Logs are under `porting/thirteenth-review-*.log`. Unit report: `build/reports/tests/test/index.html`.

## Verified results (2026-10-17)

- **83 unit tests passed**, with zero failures, errors or skips.
- **66 required native GameTest executions passed across 14 successful server launches**, including normal/modded focused runs and fresh-JVM restarts. Explicit Minecraft success markers and successful Gradle exits were verified for every launch.
- The final modded dispenser matrix passed for all 31 placeable fluid buckets, alongside capability-container fill/empty tests. Five painting variants in four directions passed 40 complete reset operations and native support checks.
- The offline release build passed and published `../LATEST BUILT JARS/cplots-1.0.24.jar` (6,095,417 bytes).
- Archive verification confirmed version 1.0.24, unchanged protocol 3, all new protection helpers/mixins, no development tests/templates/fixture mods, and matching staged/published bytes. Compiled dispenser inspection confirmed fluid-capability detection and no water/lava whitelist.
- SHA-256: `49BFA20BA3C555C2652EF54AFC1043D1E4423A1BB6A0873A763B6EEACBF87731`.

Final logs: `porting/thirteenth-review-suite.log`, `porting/thirteenth-review-focused.log`, `porting/thirteenth-review-run*.log`, `porting/thirteenth-review-build.log` and `porting/thirteenth-review-archive-audit.log`. Earlier focused failures exposed the pre-head-removal resolver behavior and test fixtures retaining stale profiles through native `onLoad`; both were corrected before the complete successful suite. No screen layout or network schema changed, so client rendering tests were not rerun.
