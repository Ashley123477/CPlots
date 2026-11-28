# CPlots 1.0.26

## Behavior

- Protected block-use checks distinguish Shift/secondary-use input from a forced crouching pose. A low ceiling no longer permits opening a protected chest while holding a block. The placement-only exception explicitly denies block interaction, including forced block-use and sneak-bypassing item behavior. Normal Shift placement into an allowed adjacent cell remains available and still passes placement protection.
- Hopper pulls, pushes and pickups enforce protected inventory boundaries before mutation. Native container and NeoForge item-handler paths are covered, including hopper minecarts, inventory entities and both halves of vanilla double chests. Transfers within the same selected bounded region remain available even when its base use rule is PREVENT; this allows tenant automation without assigning an owner to machinery. Across boundaries, a PREVENT use rule at either endpoint blocks the transfer. With no bounded region, effective rules including global rules apply. Regions use the existing priority/coordinate order. Generic mod machines that perform their own transfers independently of vanilla hopper/NeoForge hopper hooks need separate integration.
- Farmland trampling checks effective breaking permission at the soil and any occupied cell immediately above it, preserving protected crops too. Player tenant overrides and the creative-operator exemption use the existing rule resolver. Mobs use base breaking rules; normal vanilla trample eligibility and fall damage remain in place.
- Harmful effect application checks the responsible player's permissions per affected target. Player targets require PvP ALLOW at both endpoints; other living entities use entity-damage rules. Splash and lingering clouds both apply the policy, including instant effects. The guard reads current rules at application time, so cloud effects follow subsequent rule changes. Beneficial/neutral effects, self effects and effects without a player source retain their existing behavior. Effects are classified by the effect definition's `HARMFUL` category; arbitrary modded damage outside these effect paths still needs its own attribution/integration.

Non-fluid dispenser behavior is unchanged by request. No sheep/dispenser ownership system was added. Existing all-fluid dispenser protection, public trading-post use, CustomNPC interaction exemptions, protocol 3 and saved formats remain unchanged.

## Regression coverage

Run `./porting/test-fourteenth-review.ps1`, then `./gradlew.bat build --offline --console=plain`. Native success markers are required alongside Gradle exits. Development classes/templates and optional fixture mods are excluded from the release.

The eleven new native cases cover low-ceiling chest denial and allowed chest access, forced block-use denial and genuine Shift placement, hopper pull/push capability and native paths, source/destination protection, allowed internal/cross-border transfers, hopper minecarts and item pickup, double-chest stock, player/mob trampling, separately protected crops, creative visitor versus creative operator, per-victim mixed-effect splash, harmful instant effects that bypass DamageSource, lingering-cloud rule changes, both PvP endpoints, entity-damage protection, self/unowned effects, and unchanged native dispenser shearing.

The suite also exercises the previous all-fluid dispenser matrix with fixture mods, public trade/NPC interactions with and without CustomNPCs, base tests, player projectiles, and tenant/economy persistence with a separate-JVM restart. The optional NPC fixture retains the startup-only workaround documented in the 1.0.25 report; NPC entity/interaction classes are unchanged.

## Verified results (2026-10-18)

- 83 unit tests passed, with zero failures, errors or skips.
- 53 required native regression executions passed across eight successful server launches. Each Gradle exit and explicit Minecraft success marker was checked; consolidated evidence is in `porting/fourteenth-review-results.log`.
- All eleven focused cases passed, including the four original bypass scenarios, allowed controls and intentionally unchanged dispenser shearing. The initial operator fixture was corrected to set permission level 2 explicitly because GameTestServer defaults to level 0.
- The modded fluid matrix still passes for all 31 registered fluid buckets and the existing capability-container cases. Public trading and all nine native CustomNPC entity types remain usable through both interaction paths, with damage/stock/settings protections intact.
- The offline release build passed and published `../LATEST BUILT JARS/cplots-1.0.26.jar`, 6,106,710 bytes.
- Archive audit verified metadata version, both new rule helpers, all six new mixins and their registrations, no development tests/templates/archived probes/fixture mods, no stale compiled probe classes, and matching staged/published bytes. Protocol remains 3.
- SHA-256: `752810D4FD9D7208A547A2C01B3D2728049978BB92E6981BDA2788369FB64D90`.

Logs: `porting/fourteenth-review-focused.log`, `porting/fourteenth-review-suite.log`, individual `porting/fourteenth-review-run*.log`, `porting/fourteenth-review-build.log` and `porting/fourteenth-review-archive-audit.log`. No screen layout, packet schema or snapshot format changed.
