# CPlots 1.0.19

## Changes

- Configured PvP logout death now bypasses Minecraft's join protection, entity invulnerability, damage cooldown, armor and defensive effects. The `cplots:combat_log` damage type is appended to the vanilla `bypasses_invulnerability`, `bypasses_cooldown`, `bypasses_armor` and `bypasses_effects` tags. The invulnerability tag also prevents a totem from rescuing the player. The existing effective-PvP policy, configuration switch and creative/spectator exemptions still determine whether to apply the penalty.
- The penalty retains the ordinary damage/death pipeline, custom death message, inventory rules, native player saving and mod hooks. It does not force entity removal or manually overwrite player health. Other mods retain their damage/death cancellation hooks.
- Mine request and synchronization packets encode relative offsets as three signed 32-bit integers. Absolute controller positions and bounded sizes retain their packed BlockPos encoding. An accepted offset of 40000000 no longer becomes -27108864; large negative offsets and offsets outside the packed vertical range also retain their values. Invalid large offsets reach server validation intact rather than wrapping to a seemingly valid region.
- Server permission, proximity, world/build-height and volume checks are retained. Applying a distant mine configuration does not load its destination chunks. The existing native save format already stores integer offsets and is unchanged.

**Install matching 1.0.19 builds on client and server.** The network registrar protocol changes from 2 to 3 because the mine packet layout changes. Earlier clients/servers cannot use this protocol. No world-save conversion is required.

## Regression checks

```powershell
./porting/test-eighth-review.ps1
./gradlew.bat build --offline --console=plain
```

The script runs all unit tests, three new isolated native GameTests, the actual geometry-editor client checks, the 23 base GameTests and the second-review/review-fix integration and restart scenarios. `-SkipFocused` and `-SkipClient` reuse immediately preceding successful results. It verifies Minecraft's explicit test-success markers as well as process exit codes. Development test classes and fixtures are excluded from release archives.

- Four added unit tests round-trip both mine request commands and synchronization through their actual codecs. Cases include packed-coordinate boundaries, +/-40000000 offsets, vertical offsets beyond +/-2048, all signed integer extremes, origin/size/shell preservation and complete packet consumption. A valid distant destination stays valid; an invalid 67108864 offset cannot wrap to zero.
- The first new server scenario uses a real survival ServerPlayer with native join protection, entity invulnerability, a same-size maximum-damage cooldown, Resistance V, absorption, armor and an offhand totem. The logout event kills it through the normal death path, emits a death packet and preserves dead health through native NBT save/load. With keepInventory enabled for this fixture, the totem remains unconsumed and armor remains undamaged. The test restores its temporary gamerule and configuration changes.
- The second scenario verifies that creative/spectator players, a disabled penalty and PREVENT/OFF PvP rules remain exempt.
- The third scenario round-trips +/-40000000 offsets into the actual server handlers at controllers on opposite sides of the world, verifies synchronization and native mine NBT reload, checks that destination chunks are not loaded and rejects an invalid offset without mutation. These are isolated development-world fixtures.
- The client launch opens no world. It exercises the actual editor widgets and captures outgoing packets, including two new cases for valid large positive/negative relative offsets. The existing invalid-input, toggle, resize, GUI-scale, incoming-update and correction checks remain. Native server tests separately exercise handler behavior.

Logs: `porting/eighth-review-unit.log`, `porting/eighth-review-focused.log`, `porting/eighth-review-client.log`, `porting/eighth-review-suite.log`, `porting/eighth-review-run*.log`, `porting/eighth-review-test.log` and `porting/eighth-review-build.log`. Unit report: `build/reports/tests/test/index.html`. Client report/screenshots: `run-geometry-options-tests/geometry-options-validation.txt` and `run-geometry-options-tests/screenshots/`.

## Verified results (2026-10-17)

- **81 unit tests passed**, with no failures, errors or skipped tests.
- **30 required Minecraft GameTests passed**: three new scenarios, 23 base scenarios and four existing policy/mine/integration/restart scenarios.
- **100 native editor cases passed**; both current error screenshots were visually checked.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.19.jar` (6,074,760 bytes).
- Archive checks verified mod version 1.0.19, protocol 3 in the packaged registry bytecode, all four damage tags with additive semantics, implementation classes, exclusion of development fixtures and matching staged/published hashes.
- SHA-256: `1E9ECD9078DB74DC22182B3691CA52229C54415419DF867B65B5649C02655E9F`.
