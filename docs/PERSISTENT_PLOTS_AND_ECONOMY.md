# CPlots 1.0.7 persistent plots and CEconomy 1.0.4

Current release checks and the spectator menu fix are documented in [SPECTATOR_MENU_FIX_1.0.7.md](SPECTATOR_MENU_FIX_1.0.7.md); the five preceding review fixes are documented in [REVIEW_FIXES_1.0.6.md](REVIEW_FIXES_1.0.6.md). The earlier validation below records the original persistence implementation.

## World state and upgrade

`<world>/data/cplots/PlotLedger.json` owns region geometry, dimensions, priorities, global flags, base rules, acceptor settings, tenant overrides, tenant UUIDs, expiry deadlines and maintenance state. Writes use the existing atomic world-data writer. `RegionTeams.json` remains the membership store; ownership counts are rebuilt from the ledger and updated on claim, expiry and cancellation. Loaded block entities synchronize with the ledger instead of deciding whether a region exists.

On the first startup without a completed ledger index, CPlots performs a read-only census of native `cplots:region_protector` and `cplots:rent_acceptor` block entities in every available dimension's saved region files. This includes unloaded chunks. No chunks are loaded, rewritten, converted or reset by the census. Existing ledger entries take precedence. Invalid/nonempty truncated data or unsupported compression aborts indexing instead of silently dropping protection. Standard gzip, deflate, uncompressed, LZ4 and external chunk streams are supported. The first census can lengthen startup on large worlds.

This census does not convert `calemicrime:*` registry IDs. Complete any separately managed registry migration before removing BlockMigrator/obsolete CalemiCrime systems. Runtime CPlots uses neither mod. CalemiCrime's obsolete nanoTime clocks are not recovered. Existing CPlots epoch saves remain readable; expired rent is released without a grace period. No live world has been reset or modified as part of this implementation.

Protection persists when block entities unload. Normal block replacement/removal removes the definition through the protector's block lifecycle. Reconciliation checks actual block states only in loaded chunks, so a missing block entity during unloading cannot erase protection. Global definitions are scoped to their dimension.

## Rent and maintenance

Rent uses persistent real-time expiry. It continues during offline time and chunk unloading. Reset delays start at the expiry deadline, rather than the time someone next visits the plot. Physical automatic resets wait for the required chunks to be loaded and the saved template to pass existing safety checks.

Maintenance stores its start and accumulated paused duration. Rent and automatic reset delays freeze across all dimensions, including while the server is offline. New rentals and payments are rejected. Resume does not count the paused interval. Repeated pause/resume calls are idempotent. Administrative time additions are permitted during maintenance and extend the frozen deadline.

Player administration requires creative mode **and** operator level 2 or higher. The trusted server console can run maintenance and rent-addition commands. Client requests additionally require a nearby loaded target of the correct block-entity type. Command names, geometry, rule/type indices, finite positive rent hours, costs, reset times and definition/type keys are checked on the server.

```
/cplots plots maintenance pause
/cplots plots maintenance resume
/cplots plots maintenance status
/cplots plots rent get
/cplots plots rent add <minutes>
/cplots plots rent addat <dimension> <acceptor-x> <acceptor-y> <acceptor-z> <minutes>
```

`rent add` covers every occupied ledger plot, including unloaded plots in other dimensions. `addat` selects an individual acceptor without loading its chunk. Both accept positive integer minutes and preserve additions above the normal payment cap. Normal payments refill only up to that cap; a payment at/above the cap is rejected without shortening rent or withdrawing funds. `rent get` lists the caller's occupied plots across dimensions, including unloaded ones.

## PvP

The highest-priority applicable rule resolves independently at the attacker and victim positions. Both must explicitly resolve to `ALLOW` for player-caused damage. `OFF`, an undefined location, or `PREVENT` at either endpoint denies PvP. Equal-priority conflicting rules favor `PREVENT`. Tenant overrides apply using the current tenant's membership.

This covers melee, incoming damage attributed to a player (including indirect damage), and projectile/player impacts. PvP checks do not cancel projectile impacts on mobs or blocks. The separate entity-hurting rule still applies to player attacks on mobs. To permit PvP generally, configure a dimension-local global `ALLOW` rule with lower priority than specific protected zones.

## CEconomy contract

CPlots compiles against and requires **CEconomy 1.0.4 or newer**. The verified development dependency is `libs/ceconomy-1.0.4.jar`; CEconomy is not bundled. Its SHA-256 is `A4F067114DB33CAA165FAAD9F6BEA6390E14499E68A9FED020F6A526147F9DD3`. This is the current CEconomy fixes artifact, copied and hash-checked against that project's release output.

The `cplots:tenants` external security provider registers during common setup. It evaluates region rules, the current persisted lease, and current team membership for every use/configuration/break check. Region denials are authoritative even for unowned blocks and open menus. A tenant member may use banks/posts; owners and current FTB officers may also configure/break them. Allies, former tenants and departed members do not inherit access. CEconomy's actual break event independently enforces the zero-balance requirement for banks, including after an external `ALLOW`.

`ISecuredBlock.setSecurityOwner` transfers/clears local owner fields, including TradingPost's duplicate UUID. Loaded economy blocks synchronize on transitions, loading, placement and subsequent access; unloaded blocks synchronize when loaded. Decisions already use the current ledger while physical blocks are unloaded. Subsequent tenants inherit the existing money, stock and settings. Active plots owned by the same team share a network domain; released plots use distinct plot domains. Initially vacant plots defer network ownership to CEconomy.

### Ownership and provenance policy (1.0.4)

The retirement-readiness report reproduced an unresolved `adamsong` bank owner being erased in an initially vacant Market_Strip rental by 1.0.3. Nine unresolved-owner economy blocks overlap those rentals, including two cables. The earlier code treated `tenant == null` as a release and covered only banks/posts. That inference is removed. All CEconomy block entities implementing `ISecuredBlock` are now covered, including both cable variants and gates; this does not broaden the bank/post reset-preservation policy.

Vacant records without provenance preserve existing owner UUIDs and names exactly. Saved `reset`, reset timestamps, expiry values, startup indexing, registering, loading and reconciliation do not prove a tenancy ended. They do not invent history, resolve an unknown name, clear local security or grant a vacant-plot override of existing local ownership. Records that are currently occupied receive a new tenancy identifier and adopt the recorded active tenant from that point forward. There is no reconstruction of historical releases or of owner data already erased by a previous build.

Each successful rental creates a fresh `tenancyId`, even for the same team renting again. The world ledger persists that identity, `securityReleased` and the set of ended tenancy identities. Each assigned block stores `cplots:security_provenance` in its native NeoForge persistent data: lease key, assigned tenancy identity, tenant team UUID, and last completed release identity. Existing migration metadata and unrelated persistent data are untouched. No player-name lookup occurs.

Actual expiry, cancellation and successful explicit reset record a release. Previously assigned blocks release even if the region geometry/link is later changed or the acceptor removed. A release also applies when an affected block first loads after having remained unloaded for the entire recorded tenancy. An explicit reset of an initially vacant plot is an intentional release operation. Released blocks become unowned, subject to region rules and CEconomy's own access/bank-break checks. A release is completed once per block and identity; later reconciliation/restarts preserve subsequently acquired local ownership. Player placements after a completed release are marked as outside that ended tenancy. A subsequent rental transfers the applicable blocks to the new tenant team while retaining funds, real stock and settings.

### CEconomy API follow-up

No CEconomy or CalemiCrime source was changed here. Two CEconomy 1.0.3 lifecycle/persistence defects were exposed by the new tests. `BankBlockEntity.isRemoved()` shadows the native removed flag with an unchanged private flag; CPlots checks the current loaded block-entity identity instead. Trading posts have two security profiles, and superclass serialization can write an old `OwnerID`/`OwnerName` after the public ownership API clears the effective profile. That resurrects an expired owner on reload.

CEconomy 1.0.4 now fixes native bank removal and cleared-owner serialization. CPlots 1.0.6 removes the earlier `TradingPostOwnerPersistenceMixin` workaround and requires the corrected dependency. Repeat-rental, ownership-release and native save/restart tests pass against that artifact without the workaround. CPlots retains its current block-entity identity check and uses CEconomy's public security API.

Plot resets skip existing banks, ender-bank blocks and trading posts during clearing. A placement processor skips both existing and template economy blocks before Minecraft's own inventory-clearing/template-placement code runs. Balances, actual inventories/stock, settings and block-entity identity survive reset. Personal ender-bank balances remain CEconomy's player-owned data; they are not tenant funds.

See CEconomy's `docs/SECURITY_API.md` for its side of the public contract and the follow-up above for the persistence defects found in this revision.

## Validation

Final 1.0.4 checks on 2026-10-06 passed: 27 JUnit tests, all 21 existing required GameTests, ledger integration and separate-JVM restart tests, and ownership integration and separate-JVM restart tests (four sequential comprehensive GameTests total). `build --offline` succeeded. Release: `build/libs/cplots-1.0.4.jar`, 6,020,421 bytes, SHA-256 `D951D36A756B7447952589229CFCAADB84D04D21705261963C4FD2D1B4F138E7`. Archive inspection confirmed mod version 1.0.4, CEconomy requirement `[1.0.3,)`, the scoped trading-post persistence fix, and exclusion of test classes/fixtures and CEconomy implementation classes. Release-build output is `porting/owner-provenance-release-build.log`; final ledger checks are `porting/owner-provenance-ledger-tests.log` and `porting/owner-provenance-ledger-restart-tests.log`.

The prior 1.0.3 validation passed 25 JUnit tests, 21 existing GameTests and ledger integration/restart tests. Its owner-preservation failure was subsequently reproduced in the separate retirement-readiness harness. The 1.0.4 ownership suites specifically cover that previously missing boundary.

Use Java 21 and the local Gradle cache:

```powershell
$env:GRADLE_USER_HOME='C:\Users\Ashley\.gradle'
./gradlew.bat test --offline --rerun
./gradlew.bat runGameTestServer --offline
./gradlew.bat runGameTestServer -PledgerTests --offline
./gradlew.bat runGameTestServer -PledgerRestart --offline
./gradlew.bat runGameTestServer -PownerTests --offline
./gradlew.bat runGameTestServer -PownerRestart --offline
./gradlew.bat build --offline
```

The ledger integration/restart runs use the isolated `run-ledger-tests` world. Run the preparation test before the restart test; the latter verifies state written by the former in a separate JVM. The integration scenario covers actual chunk unloading, read-only indexing from native saved chunk NBT, restart-independent protection/overrides, dimension-local globals, maintenance/payment rejection, over-cap additions, independent PvP priority boundaries, indirect damage, mob/block projectile impacts, expiry/cancellation counts, bank/post preservation, empty-bank breaking, member/ally/former-tenant access, membership changes and ownership transfers.

Unit coverage additionally tests deterministic offline deadlines, pause/resume across serialization, reset-delay freezing, all-dimension occupied additions, overflow preflight and the complete PvP endpoint rule matrix. The copied-plot fixture now runs away from neighboring GameTest structures so its large saved region cannot capture another test's control blocks.

The ownership preparation and restart suites use the separate `run-owner-tests` world. They exercise six synthetic native fixture states: unresolved initial owner, verified initial owner, active tenant, expired tenant, cancelled tenant and explicitly reset tenant. Each contains a bank, trading post, both cable variants and a gate. In-process tests call the real chunk-unload lifecycle and restore through Minecraft's native block-entity NBT loader; the chunk holder remains cached during that bounded test. A separate JVM then verifies the actual on-disk save/load of all six states. Tests assert UUID/name preservation, lease/block provenance, unchanged migration metadata, funds/stock/settings, subsequent-team transfer, unloaded expiry, and prevention of replayed releases wiping later local ownership.

Logs are under `porting/persistent-*-tests.log` and `porting/owner-provenance-*.log`. Source/configuration snapshots are under `porting/pre-persistent-integration-20261006/` and `porting/pre-owner-provenance-20261006/`. Only isolated synthetic test worlds were modified; original worlds, the prepared full-world migration and installed server/client files were not touched.

Manual multiplayer GUI appearance, real FTB officer promotion/demotion events and optional Create/vehicle/gun/backpack integrations still require in-game testing. Automated checks use current membership/ownership transitions and the real CEconomy provider API. Existing test-world Sheets settings may report an unrelated remote HTTP 401; retained definitions/caches and the local integration tests are independent of that remote service.
