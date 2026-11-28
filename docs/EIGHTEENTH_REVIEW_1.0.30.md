# CPlots 1.0.30

## TaCZ protection

TaCZ's native glass-destruction callback listens to its own `AmmoHitBlockEvent` rather than Minecraft's player block-break event. CPlots now registers a cancellable event bridge only when mod ID `tacz` is installed. Protected impacts are rejected before TaCZ's normal glass callback, and the bullet is discarded so preserved glass cannot become a pass-through barrier. The impact block's breaking rules use the actual shooter's tenant overrides and the existing priority/global resolution. Unowned bullets use base rules. Glass/panes/tinted variants are covered by the native TaCZ callback; allowed and non-OP creative destruction remain available.

Bell and target-block impacts consult block-use rules. Incendiary ammo checks placement permission at the actual adjacent fire cell. TaCZ's pre-damage event applies entity-damage rules and existing both-endpoint PvP policy. Its explosion event filters protected entities before damage/knockback, alongside the existing block-explosion filter. A conditional explosion-finalization guard prevents direct fire placement in protected air. Both TaCZ mixins are gated by installed mod ID, and CPlots has no linked TaCZ class signatures or required TaCZ dependency.

The integration was checked against the user's installed NeoForge TaCZ `1.1.8-hotfix-r7` jar using native bullet impact, event, explosion and fire-finalization methods. No source or binary changes are made to TaCZ. Normal projectile damage/explosion behavior remains available where plot rules allow it. Protocol and persistent formats remain unchanged.

## Dependencies and fallback behavior

CEconomy remains the only required gameplay mod in CPlots metadata. Minecraft and NeoForge remain platform requirements. TaCZ, FTB Teams and Corpse are optional integrations. Curios was removed from CPlots' implementation dependency configuration; development-only runtime additions are isolated behind the normal versus minimal test profiles. Older CEconomy versions may themselves declare additional requirements; the minimal deployment regression uses CEconomy 1.0.23, which supports their absence.

The minimal native fixture omits TaCZ, FTB Teams, FTB Library, Architectury, Curios and Corpse. It verifies startup, fallback team commands, ownership/rename, wallet rent and security, plus the four creative/packet/menu regressions. A second TaCZ fixture adds only the TaCZ jar and its bundled libraries to CPlots and CEconomy, leaving the other integrations absent.

## Regressions and build gate

Two new default native cases enforce the declared dependency set and conditional TaCZ mixin gate. Six TaCZ cases cover protected and allowed glass variants, unowned/creative shots, tenant overrides and priority/global rules, exact incendiary destinations, protected/allowed bells and targets, entity/PvP rules, native explosion destruction/entity damage and direct explosion fire. A separate minimal-installation case checks fallback teams and paid rent, alongside the earlier creative regressions.

`check` and `build` now run 81 native executions across thirteen sequential server launches plus unit tests. `porting/test-eighteenth-review.ps1` runs the earlier full integration/client suite and both TaCZ profiles, the minimal server and a minimal client layout check. Optional fixtures remain local test inputs and are excluded from release jars.

## Verified results

Verified on 21 October 2026 with Java 21, Minecraft 1.21.1 and NeoForge 21.1.262:

- All 83 unit tests passed, with zero failures, errors or skips.
- The complete runner passed 216 native regression executions: the 81-execution default gate, earlier integration/mod-fixture/restart suites, six actual TaCZ cases with the normal development mod set, five minimal CEconomy-only cases, and six TaCZ cases with the other integrations absent. The repeated TaCZ cases include the explicit discarded-bullet assertion for protected glass.
- Client validation passed 29 rent-option cases, 100 geometry-option cases, 16 normal rent-layout scenarios and 16 minimal-installation rent-layout scenarios: 161 total. Separate launches passed boundary-setting save and reload checks.
- The CEconomy-only server and client launched without TaCZ, FTB Teams, FTB Library, Architectury, Curios or Corpse. The minimal server completed fallback team creation/rename, wallet rent and security tests, plus the earlier creative/packet/menu/PvP cases.
- The final offline build reran 81 required native executions across thirteen launches before publishing.
- The release archive audit passed version/class/mixin checks, verified CEconomy is the only required gameplay dependency and integrations are optional, excluded development fixtures and bundled TaCZ code, and confirmed staged/published byte equality.

Evidence: `build/review/eighteenth-extended-suite.log`, `build/review/eighteenth-results.json`, `build/review/eighteenth-check.log`, `build/review/eighteenth-tacz.log`, `build/review/eighteenth-minimal-integrations.log`, `build/review/eighteenth-tacz-minimal-integrations.log`, `build/review/eighteenth-client-minimal-rent-layout.log`, `build/review/eighteenth-build.log` and `build/review/eighteenth-archive-audit.log`. The exact optional fixture hashes are in `build/review/eighteenth-optional-fixtures.txt`.

Published artifact: `../LATEST BUILT JARS/cplots-1.0.30.jar` (6,129,015 bytes). Install on client and server.

SHA-256: `37B4C98F3F44BABDDBB17A125267BCDF73A4F71A65D7AB143B96797BBC413E13`.
