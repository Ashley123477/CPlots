# Permanent CPlots persistence validation

CPlots 1.0.2, 5 October 2026. The permanent implementation belongs to CPlots. Neither production code nor the validation runtime depends on BlockMigrator. Installed packs and original worlds were not changed or launched.

## Contract ownership

Checked against `../BlockMigrator 1.21.1/reports/mine-generator-contract/CONTRACT.md` (BlockMigrator 1.0.32).

- RegionOffset.locX/Y/Z falls back into RegionOffsetX/Y/Z individually.
- RegionEdge.locX/Y/Z falls back into RegionSizeX/Y/Z individually. These are dimension counts, copied without +1 or axis permutation.
- A present modern scalar wins even when zero; a present OuterLayer wins even when false. Obsolete invalid legacy values are ignored when valid modern fields already supply the selected fields.
- Missing values use documented defaults (offset 0, dimension 16 per axis, shell false). Malformed selected integers, negative dimensions or non-boolean shell bytes disable generation, log the error and preserve their original NBT. They are not replaced with guessed geometry on save.
- Valid saves contain canonical scalar geometry, OuterLayer and unchanged Time. Valid native inventory stacks retain their IDs, data components, slots and counts. Conversion/mapping of legacy item formats remains upstream.

## Inventory mapping gate

Converted-fixture runtime tests were resumed only after BlockMigrator published `RUNTIME-VALIDATION.md`, `runtime-manifest.json` and fully mapped `*-runtime-after.nbt` fixtures. The previous partial `shell-after.nbt` was not used to certify complete inventory loading.

The exact CEconomy 1.0.2, CrimeAdditions 1.0.7 and Mekanism 1.21.1-10.7.19.85 jar hashes now match the published manifest (`fixture-runtime-hashes.json`). The previous CPlots development CEconomy jar had the same version label but a different hash; it was retained as `previous-ceconomy-1.0.2.jar` and the local development dependency was aligned to the validated jar. No installed dependency was replaced.

Both mapped fixtures resolve every item in the target registry. All 18 shell entries (205 weighted units, including 48 shell units) and both wood entries retain their full native Items lists through three load/save/reload cycles. Geometry, OuterLayer and Time also remain exact. The five replacements are:

| Source | Target | Slot | Count |
| --- | --- | --- | --- |
| thermal:tin_ore | mekanism:tin_ore | 16 | 1 |
| thermal:sulfur_ore | crimeadditions:sulfur_ore | 17 | 1 |
| thermal:niter_ore | crimeadditions:niter_ore | 24 | 1 |
| thermal:apatite_ore | crimeadditions:apatite_ore | 25 | 1 |
| thermal:lead_ore | mekanism:lead_ore | 26 | 1 |

These substitutions are BlockMigrator's compiled mappings. CPlots neither substitutes IDs nor repeats item DFU. The test-side DFU reproduction from the earlier geometry audit was removed too; runtime tests now consume the published native fixtures.

Unresolved IDs/components, invalid slots, ambiguous duplicate slots or unconverted legacy item entries are retained as opaque inventory NBT. They are reported, preserved on subsequent saves and protected from slot edits. Mine generation and countdown pause while unresolved entries remain, preventing a partial palette from changing generation weights. A later load with corrected mappings/registrations can decode the preserved native entries. Removing BlockMigrator does not remove this safeguard.

## Isolated ownership, protection and templates

Development checks use `run-persistence-tests` and copied evidence under `porting/legacy-fixtures`. No original region files or installed pack files are written. Copied chunks still match the recorded source hashes.

The copied-source census contains 518 rent records, all vacant. Occupied coverage is therefore explicitly constructed inside the isolated copy: a copied vacant legacy rent record is assigned an existing copied team's real UUID/name. It is not presented as an occupied original-world fixture.

The test checks owner security UUID, resident team UUID, world-scoped team JSON save/reload, owned-plot index, adjacent protector/rent links, outsider denial and the resident owner's rule override. These remain correct through two native entity/team reload cycles. Eleven copied protector and four copied vacant rent schema checks remain in the suite.

CPlots also saves a native dimension-scoped reset snapshot, clears its structure-manager cache, reads the on-disk template and restores the expected block after the rent is vacated. A separate server process then reads native mine, occupied-plot, team and snapshot checkpoints written by the first process. It independently verifies the fields, ownership/security links, protection and native reset restoration with BlockMigrator absent.

An obsolete reset check that inspected chunks at the exclusive endpoint was removed; only chunks containing the snapshot region are required. Before using a reset template, CPlots checks palette blocks, block-entity registrations and native inventory decoding. If anything is unresolved/unconverted, it refuses the reset before clearing inventories or changing blocks, logs the reason and preserves the original template file. Both canonical and legacy Overworld filenames receive this check.

## Validation results

- 22 GameTests pass with the full mapped-item registrations, without BlockMigrator.
- All 22 also pass with Corpse absent.
- A separate fresh-server restart test passes without BlockMigrator.
- The independent geometry census still checks all 34 original mine geometries, including non-cubic sizes and negative offsets; modern zero/false precedence remains covered.
- Missing/unconverted item preservation and malformed-geometry refusal pass explicit save/reload tests.
- Release jar: `build/libs/cplots-1.0.2.jar`; it contains no test classes, copied fixture data or BlockMigrator code.
- Logs: `permanent-save-validation.log`, `permanent-save-no-corpse.log`, `permanent-restart-validation.log`.

Reproduce with Java 21, after supplying the two documented fixture-only jars in `libs/fixture-validation`:

```powershell
./gradlew.bat build runGameTestServer -PfullMineFixtures
./gradlew.bat runGameTestServer -PfullMineFixtures -PrestartValidation
./gradlew.bat runGameTestServer -PfullMineFixtures -PwithoutCorpse
```

The fixture-only jars are opt-in development runtime dependencies. They are not bundled into CPlots or installed into a pack. Normal production requirements remain in the mod metadata.

## Remaining blockers and limits

Complete live inventory validation currently covers the two published mapped examples, not all 34 mines. The other mine inventories still need BlockMigrator target-registry mapping validation. Passing all 34 geometry records is not an inventory-mapping certificate.

The original copied reset template `x-123y83z-511.nbt` references framedblocks:framed_pressure_plate, playingcards:bar_stool and simplylight:illuminant_panel, none registered in this minimal runtime. Its reset is correctly refused and both its file bytes and the live target block remain unchanged. Full original-template restoration still needs BlockMigrator's complete template mapping plus the intended target registrations; the native CPlots snapshot test does not certify that legacy template.

There was no occupied original-source rent fixture to validate. The isolated occupied construction proves the schema/team-link behavior but cannot certify occupied data from a different world copy. Supply such a copy if it exists.

This is not a whole-city, multiplayer-client or all-mod retirement certification. CEconomy's existing trade-baseline errors remain a separate dependency issue. CalemiCrime registration removal and any pending security conversion must remain gated by the other projects' copied-world checks. No retirement/removal was performed here.
