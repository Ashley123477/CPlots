# Original CalemiCrime plot saves: compatibility audit

Validated 2026-10-05. CPlots 1.0.1, Minecraft 1.21.1, NeoForge 21.1.255. Installed packs and original worlds were not modified or launched. Only local development test worlds and evidence copies were written.

## Coordinate evidence

Source: `porting/original/CalemiCrime-1.18-main/src/main/java/com/tm/calemicrime/blockentity/BlockEntityMineGenerator.java`, methods `getRegion`, `setRegion`, `fillRegion`, `selectRandomBlock`, `load` and `saveAdditional`. The original CalemiCore 1.18.2 Location bytecode independently confirms integer `locX` -> X, `locY` -> Y, `locZ` -> Z, without transformations.

`getRegion` computes start = block position + region offset, end = start + region size. `load` assigns RegionEdge to regionSize; `saveAdditional` writes regionSize to RegionEdge. All refill loops use min <= coordinate < max. Shell faces are at min and max - 1. The selection method `setRegion` adds one to selected inclusive maximum coordinates before calculating the saved dimensions. That adjustment is already present in the save: adding one during loading would expand the mine incorrectly.

Saved offsets are signed relative displacements. They are neither absolute corners nor magnitudes. Negative integer coordinates stay exact, with no truncation, sign flip, axis swap or subtraction of offset from size.

| Legacy field | Canonical CPlots field | Meaning |
| --- | --- | --- |
| RegionOffset.locX | RegionOffsetX | Relative X displacement |
| RegionOffset.locY | RegionOffsetY | Relative Y displacement |
| RegionOffset.locZ | RegionOffsetZ | Relative Z displacement |
| RegionEdge.locX | RegionSizeX | Number of blocks along X |
| RegionEdge.locY | RegionSizeY | Number of blocks along Y |
| RegionEdge.locZ | RegionSizeZ | Number of blocks along Z |
| HasOuterLayer | OuterLayer | Whether slot 0 supplies the boundary shell |
| Time | Time | Remaining countdown in ticks; unchanged |

For each scalar axis, a present modern key wins, including zero. Only a missing key falls back to its matching legacy axis. If both are absent, offsets default to 0 and dimensions to 16. OuterLayer takes precedence by presence, including false; otherwise HasOuterLayer is used. A zero dimension remains zero and generation rejects it. No legacy keys are written by the canonical save.

BlockMigrator 1.0.32 uses the same per-axis presence contract. It retains legacy tags as evidence while adding missing modern fields. CPlots reads those modern fields, then saves only its canonical geometry/shell keys. There is no +1 conversion to apply a second time. BlockMigrator validates malformed input and aborts before changing the chunk; this audit's coordinate contract covers valid original integer geometry and byte booleans.

## Actual copied NBT

Eight existing evidence chunks were copied from `../CalemiCrime 1.21.1/plot-retirement-evidence/chunks` into `porting/legacy-fixtures/chunks`. Their uncompressed NBT remains unchanged. All eight SHA-256 values match the evidence manifest; results are in `legacy-fixtures/hash-validation.json`. Fixtures are not shipped in the release jar. Development regression classes are also excluded from the jar.

These raw chunks contain 5 original mine generators, 11 region protectors and 4 rent acceptors. The broader 34-record mine geometry census is copied from BlockMigrator's audited original data into `legacy-fixtures/all-34-geometries.json`; it is checked separately from the binary fixtures.

Examples, in X/Y/Z order:

| Generator position | Offset | Dimensions | Start inclusive | End exclusive | Shell |
| --- | --- | --- | --- | --- | --- |
| (-299,70,-343) | (1,4,1) | (23,14,23) | (-298,74,-342) | (-275,88,-319) | Enabled |
| (-193,79,-199) | (-9,3,0) | (8,1,1) | (-202,82,-199) | (-194,83,-198) | Disabled |
| (-193,79,-200) | (-9,2,0) | (8,1,3) | (-202,81,-200) | (-194,82,-197) | Disabled |

The third record distinguishes all three axes. Additional generation tests derive a 5x3x7 region with offset (-9,-3,-7) from the original wood palette, covering negative offsets on every axis and both shell states.

## Inventory and generation

The production patch only changes mine geometry/shell loading. It leaves Items, slot indexing and palette selection untouched. Original and current selection use stack counts as weights, exclude slot 0 from the interior when the shell is enabled, and do not consume palette stacks. The shell uses slot 0 regardless of its count.

Original 1.18.2 item stacks use Count, whereas 1.21.1 uses count and data components. This is a separate upstream item migration: tests use Mojang's item-stack DFU, matching BlockMigrator's inventory conversion. CPlots does not run that conversion again. A renamed raw block entity is not by itself sufficient to upgrade item stacks or resolve removed mod item IDs.

The copied wood inventory's two actual slots retain their original items and counts through loading and saving. Seeded generation additionally checks a 3:61 weighted palette, every generated position in both shell modes, unchanged inventory counts, and an untouched block at the exclusive X boundary. The BlockMigrator typed exports preserve count/slot tags for every entry and produce identical live CPlots bounds/shell values.

The shell example includes five unregistered Thermal items in this development runtime: tin_ore, sulfur_ore, niter_ore, apatite_ore and lead_ore. Their runtime ItemStacks cannot be validated here, and the test does not silently substitute them. Every registered vanilla entry in that example is checked. Full migrated-pack validation must provide the intended target registrations/mappings before testing those five items and the complete ore distribution.

## Region protectors and rent acceptors

Region protectors already use RegionOffset/RegionEdge locX/Y/Z compounds with the same offset/dimension meaning. Current Location serialization is compatible. All 11 raw copied protectors preserve geometry, Priority, Global, regionType, RegionRuleSet.Rule0..Rule5 and LastSaveTime on reload/save. No mine-style scalar conversion is needed for protectors.

Rent acceptors do not store an independent geometry or shell: they link to an adjacent protector. The 4 copied rent entities preserve RegionRuleSet, DirtyDate, ResidentTeamName, RentType, CostToFillRentTime, IsPlotReset, AutoPlotReset, PlotResetTime and FileKey. Original integer MaxRentTime is accepted through numeric conversion to the modern float. Saved SystemTime and LastRentRefreshTime determine elapsed rent duration; the existing ClockVersion=1 conversion changes the time base to epoch seconds while preserving that duration. UUID encoding for ResidentTeam is unchanged. All four raw examples are vacant and have no ResidentTeam UUID, so occupied copied-world ownership needs the separate full-world validation; the existing regression suite tests synthetic resident ownership/release and clock persistence.

## Results

- Build successful: `build/libs/cplots-1.0.1.jar`.
- 19 CPlots GameTests pass with Corpse present and with Corpse absent.
- 34 audited original geometries checked in live CPlots entities.
- 5 binary original mine entities checked for exact bounds, shell, countdown and canonical round trip.
- Modern zero/false precedence, mixed per-axis schemas, and repeated loading of retained legacy evidence pass.
- 2 actual BlockMigrator typed converted examples agree with direct legacy loading, including after canonical reload.
- 11 copied protector and 4 copied rent entities pass the schema checks described above.
- Logs: `legacy-compat-validation.log` and `legacy-compat-no-corpse.log`.

Expected test-runtime errors for missing Thermal registrations and the separate existing CEconomy trade baseline are recorded in those logs; neither is counted as a complete-pack compatibility success.

Superseded inventory/runtime limitations are updated in [PERMANENT_PERSISTENCE_VALIDATION.md](PERMANENT_PERSISTENCE_VALIDATION.md). The earlier partial fixture results above remain historical evidence, not a full mapping certificate.

