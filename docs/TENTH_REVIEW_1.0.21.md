# CPlots 1.0.21

## Changes

- Entity damage protection now checks every player-owned projectile at impact, including spectral arrows and tridents. This closes the item-frame bypass where non-living targets never reached the living-damage event. Existing rule 3 resolution, tenant overrides and administrator bypass apply through the shared permission helper.
- Player targets continue to use the separate PvP rule at both endpoints. Block impacts, unowned projectiles and mob-owned projectiles retain their existing behavior.
- The shared logout warning/penalty policy requires a running server that has not stopped. Shutdown disconnects therefore preserve player health, items and XP instead of applying combat-log death. The check covers both the initial halt request and the later stopped state. It uses the player's current server directly, with no static shutdown flag to carry over between sessions.
- Normal survival logouts in allowed PvP areas still use the existing death pipeline and defensive-bypass damage type. Creative/spectator, configuration and effective-region-rule exemptions remain in place.

The network protocol remains 3 and the native save format is unchanged. No world conversion is required.

## Regression checks

```powershell
./porting/test-tenth-review.ps1
./gradlew.bat build --offline --console=plain
```

The script runs all unit tests, three new native scenarios, the base GameTests, existing combat-log/geometry tests and the effective-PvP/integration restart suites. It checks explicit Minecraft success markers as well as process exit codes. `-SkipFocused` reuses immediately preceding successful focused results. Development test classes and templates are excluded from release archives.

- Ordinary arrows, spectral arrows and tridents are blocked from damaging both occupied and empty protected item frames, with no item drops.
- Native spectral-arrow damage still removes a frame's item when rule 3 is OFF or ALLOW. Administrator, mob-owned and unowned projectiles remain exempt from this player protection guard. Block impacts remain unaffected. Rule 3 does not override allowed PvP; denied PvP and a shooter outside the allowed PvP area still cancel impacts.
- Three shutdown states (halt requested, stopped, and both) suppress both logout warnings and death. Native save/reload retains full health, seven diamonds and 12 experience levels, without a death packet. Returning to the normal server state restores the ordinary logout penalty and saves the resulting death. Server flags, config and gamerules are restored in `finally` blocks.

Logs: `porting/tenth-review-focused.log`, `porting/tenth-review-suite.log`, `porting/tenth-review-run*.log`, `porting/tenth-review-test.log` and `porting/tenth-review-build.log`. Unit report: `build/reports/tests/test/index.html`.

## Verified results (2026-10-17)

- **81 unit tests passed**, with no failures, errors or skipped tests.
- **33 required Minecraft GameTests passed**: three new scenarios, 23 base tests, three existing logout/geometry tests, two effective-PvP/restart tests and two integration/restart tests.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.21.jar` (6,075,231 bytes).
- Archive verification confirmed version 1.0.21, protocol 3, both implementation classes with their new guards, exclusion of development tests/templates and matching staged/published hashes. No client screen behavior changed, so client rendering tests were not rerun.
- SHA-256: `661EE158CFD56DF839A6A4551E7E69C0BEDAC27C2383C6B9A294475C808B6F95`.
