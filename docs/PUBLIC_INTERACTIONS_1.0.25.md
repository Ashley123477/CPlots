# CPlots 1.0.25: public trading and CustomNPC interaction

Trading posts permit public USE everywhere, including residential/commercial plots, global regions, ordinary regions and wilderness. Block-use PREVENT no longer cancels the click. The CEconomy external security provider explicitly allows trading-post USE too, covering direct transactions, bulk trades and menu validity even when the shop has a security owner. Owner synchronization still runs. CONFIGURE, BREAK and EXTEND_NETWORK retain their existing rules; the public bulk menu has no stock slots, and its edit permission still requires CONFIGURE. Existing placement restrictions are unchanged.

All subclasses of CustomNPCs' `EntityNPCInterface` bypass CPlots' EntityInteract and EntityInteractSpecific restrictions in either hand. The optional compatibility check works without a hard dependency on CustomNPCs. Ordinary entity interaction and NPC damage/projectile protection keep their existing rules. CustomNPCs' own dialogue, quest and role conditions remain its responsibility.

Protocol 3 and saved data formats are unchanged. Install matching 1.0.25 builds on client and server.

## Validation

`./porting/test-public-interactions.ps1` runs unit tests, the new native interaction matrix with and without CustomNPCs, rent/economy persistence and restart, security-owner provenance and restart, and base native regressions. Explicit Minecraft success markers are checked alongside Gradle exits.

The native trading tests perform actual item transactions and open native bulk menus under each region type, global PREVENT and wilderness. They verify stock decrement, customer receipt, menu validity, no public stock slots, denied edit-menu validity, tenant-owner configuration and continued protection of banks/chests. The tenant integration test now distinguishes public trading from permission to edit stock/settings after leaving the tenant team.

The CustomNPCs fixture covers all nine registered NPC entity types, both hands and both interaction event paths, with ordinary villagers as denial controls and NPC attacks still denied. The optional mod is never packaged. Its original JAR has a GameTest-specific startup bug: GameTestServer.isDedicatedServer() is false, so its save-directory helper tries loading Minecraft's client class on a headless server. `porting/PrepareCustomNpcFixture.java` copies that JAR and makes only that helper choose its dedicated-server branch. NPC classes, interactions, events and controllers remain byte-identical to the original. The source fixture and production dependencies are not modified.

The separate protection review reproduced five further bypasses; see [review evidence](FOURTEENTH_REVIEW_FINDINGS.md). Those diagnostics assert current bad behavior and are archived under `porting/fourteenth-review`, excluded from normal test sources and the release.

## Verified results (2026-10-18)

- 83 unit tests passed with zero failures, errors or skips.
- 33 native regression executions passed across seven launches: public interaction cases with/without CustomNPCs, tenant/economy and restart, security provenance and restart, and 23 base cases.
- An additional native launch passed eight existing protection/snapshot regressions and reproduced all five open bypasses (13 tests in that launch). Total: 41 regression executions plus five diagnostic executions across eight launches.
- Native CustomNPCs matrix: all nine registered NPC types, both hands, both interaction paths; damage denial remained active. Entry-by-entry SHA-256 comparison confirmed the test fixture differs from the original mod only in `CustomNpcs.class` containing the startup save-directory helper.
- The old remote Nether security-provenance fixture initially failed snapshot readiness. Its test setup now waits for tracked entity data through `SnapshotTestChunks`; the production readiness guard is unchanged. Provenance and separate-JVM verification both passed afterward.
- Offline release build passed and published `../LATEST BUILT JARS/cplots-1.0.25.jar`, 6,095,583 bytes. Metadata, compiled exemptions, absence of development tests/templates/fixture mods, removal of stale probe classes and matching staged/published bytes were verified. Protocol remains 3.
- SHA-256: `7E0C15BB3A5A2FE8413FD0CF4D46394B33B7ABB490803D65ADC17D709663F451`.

Consolidated successful evidence: `porting/public-interactions-results.log`. Individual logs are listed there. Build/audit logs: `porting/public-interactions-build.log` and `porting/public-interactions-archive-audit.log`. The earlier suite log retains the initial fixture-readiness failure; the results log points to its successful rerun. No screen layout or packet schema changed.
