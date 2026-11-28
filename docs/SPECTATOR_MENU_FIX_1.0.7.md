# CPlots 1.0.7 spectator menu fix

This release includes all [five 1.0.6 review fixes](REVIEW_FIXES_1.0.6.md) and the existing 1.0.5 team-save work. The verified CEconomy 1.0.4 dependency/security API and ownership provenance remain unchanged.

## Fix

Minecraft's spectator interaction bypasses CPlots' `handleUse` methods and calls `player.openMenu(blockstate.getMenuProvider(level, blockpos))` without the required block-position payload. Rent Acceptor previously sent a vanilla screen-open packet; the registered client menu factory then rejected its null buffer and disconnected the client. Mine Generator exposed the same unsafe shortcut.

Both block-entity menu providers now return no menu for a spectator. Minecraft safely declines the open and can display its normal spectator-denial message before any screen-open packet is sent. The Rent Acceptor wrapper delegates to the guarded provider. Direct interaction handlers also reject spectators, including Region Protector's configuration screen. Region Protector does not expose a container menu provider. These are the only two registered custom container menu types.

The client buffer check is preserved. No fallback coordinates are introduced. Authorized rental and operator inventory opens still use their real block positions and the existing position-bearing network payloads.

## Regression coverage

`SpectatorMenuGameTests` runs in the dedicated synthetic `run-menu-tests-107` world. It uses actual `ServerPlayerGameMode.useItemOn`, `ServerPlayer.openMenu`, block-state providers and registered menu factories, with an in-memory packet capture listener. It checks:

- Rent Acceptor and Mine Generator provider creation denies spectators, including direct provider opens.
- Vanilla spectator interaction leaves the inventory menu active and sends neither a vanilla nor an advanced screen-open packet.
- Region Protector exposes no container provider; direct configuration interaction is denied for all three blocks.
- The Rent Acceptor wrapper cannot bypass denial.
- Crouching creative operators can open both inventory menus, and an ordinary survival player can open a vacant Rent Acceptor.
- Each authorized open sends exactly one advanced payload with the correct block position; both server menu validity and reconstruction through the registered client factory succeed.

```powershell
./gradlew.bat runSpectatorMenus --offline
./porting/test-review-fixes.ps1
./gradlew.bat build --offline
```

The review-fix harness now includes the spectator regression alongside the existing required tests and integration/restart pairs. Logs are `porting/spectator-menus-gametest.log`, `porting/review-fixes-menus.log`, the existing `porting/review-fixes-*.log` suite logs, the definition/cache restart logs, and `porting/spectator-menu-release-build.log`.

Verified on 2026-10-07: **39 unit tests, 21 required GameTests and 11 isolated integration/restart GameTests passed**, including the spectator test. Unit tests were run fresh with `test --offline --rerun-tasks`; their log is `porting/spectator-menu-unit-tests.log`. The required-suite rerun log is `porting/review-fixes-required.log`. The release build passed.

Release: `build/libs/cplots-1.0.7.jar` (6,030,019 bytes).

SHA-256: `939CACE4AE200EB7D8FBE4A3DA6CB8B29A2C5C22C5B29D78DA7D5B5C65D8CC87`.

Archive checks confirm CPlots 1.0.7 / CEconomy `[1.0.4,)` metadata and exclude test classes/fixtures, bundled CEconomy/CalemiCrime implementation classes and the obsolete trading-post workaround. Packaged bytecode confirms both block-entity providers reject spectators before constructing a menu.

## Scope and limits

No deployment or changes to original worlds, installed packs or playerdata. Tests exercise the real server interaction/opening path and capture its packets; a physical multiplayer client and manual GUI appearance were not exercised. The previous optional-integration and live-Sheets limitations still apply. CPlots remains independent of CalemiCrime and requires CEconomy 1.0.4 or newer.
