# CPlots 1.0.29

## Behavior

Creative mode once again supplies the in-world override without requiring operator permission. The shared permission helper covers ordinary plot breaking, placement, block use, entity damage/interaction, CPlots control blocks and their configuration packets, and inherited CEconomy tenant security. Creative players can open trading-post configuration and tenant bank menus without OP. Survival visitors still need the appropriate tenant role; public trading remains available.

The override does not skip packet proximity, geometry, value or command-name validation. Spectators cannot configure CPlots blocks or mutate rent. Explicit command-source permission checks and both-endpoint PvP rules retain their existing behavior. Protocol remains 3; save formats and dependencies are unchanged.

Four new native regressions cover non-OP creative block/rule access and survival/spectator controls; region/rent/mine configuration packets and malformed/distant rejections; tenant bank/post security, public versus editable trade menus, position-bearing menu payload reconstruction, CPlots menus and an actual creative trading click; and PvP endpoint controls. Earlier farmland and ledger security tests now assert the restored creative behavior.

The default build gate runs 79 required native executions across twelve sequential server launches, plus unit tests. `porting/test-seventeenth-review.ps1` adds all earlier integration, mod-fixture, restart and client validations, including another creative regression run without Corpse. Older review runners delegate to the current runner. `-PceconomyIntegrationJar=<path>` permits testing a newer CEconomy jar while retaining 1.0.4 as the default supported minimum.

## Reported server crash

The supplied 21 October 2026 report names CrimeServerEssentials 0.7.5's `AuditEconomyTradeMixin`, whose `crimeserveressentials$sell` injection finds zero target calls in CEconomy 1.0.23. The trading click triggers class transformation and crashes the dedicated server. The report does not identify a CPlots permission denial or menu packet as its cause. The user assigned that compatibility fix to the CrimeServerEssentials chat; its correction is separate from this CPlots release.

## Verified results

Verified on 21 October 2026 using Java 21, Minecraft 1.21.1 and NeoForge 21.1.262:

- All 83 unit tests passed with both CEconomy 1.0.4 and 1.0.23, with zero failures, errors or skips.
- The complete minimum-dependency runner passed 197 native regression executions, including the 79-execution automatic gate, all earlier integration and fresh-process restart suites, copied-world fixtures, optional NPC/fluid fixtures and runs without Corpse.
- Client validation passed 29 rent-option cases, 100 geometry-option cases and 16 rent-layout scenarios, plus separate boundary-setting save and reload launches.
- An additional complete gameplay gate passed all 79 native executions with an isolated CEconomy 1.0.23 jar, including the actual non-OP creative trading click and reconstruction of its editable menu payload. This validates CPlots compatibility; CrimeServerEssentials was not added to that run.
- The final offline release build returned to the supported minimum dependency, reran all 79 required native executions across twelve server launches, and published only after successful verification.
- The release archive audit passed version/production-class/mixin/dependency checks, development-class/template/fixture exclusions, and staged/published byte equality.

Evidence: `build/review/seventeenth-extended-suite.log`, `build/review/seventeenth-results.json`, `build/review/seventeenth-check.log`, `build/review/seventeenth-ceconomy-1.0.23.log`, `build/review/seventeenth-ceconomy-unit-results.json`, `build/review/seventeenth-build.log` and `build/review/seventeenth-archive-audit.log`. The newer dependency's SHA-256 is recorded in `build/review/seventeenth-ceconomy-fixture.txt`.

Published artifact: `../LATEST BUILT JARS/cplots-1.0.29.jar` (6,123,014 bytes). Install the updated jar on client and server.

SHA-256: `2EBD9570671D3CB07B56F4A16BE4CC5B94D78B23D5653D25031AC7165774BD8F`.
