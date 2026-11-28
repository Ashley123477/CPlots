# CPlots 1.0.9 rent-registration logging

Built on 2026-10-07 for Minecraft 1.21.1 / NeoForge 21.1.255 / Java 21, retaining the current 1.0.8 implementation.

`RegionTeam.addRentAcceptorPosition()` no longer prints before checking existing records. The once-per-second block entity registration remains in place. Added records and changed types use parameterized `CPlots.LOGGER.debug` messages including position and dimension. An unchanged record returns without logging or saving, including case-only type differences.

The production console-print audit also removed direct prints from team creation, rent security setup, the team cleanup tick, rent-limit polling, the mine outer-layer menu label, the unused team-conversion placeholder and the rent wrapper's null guard. The wrapper still throws its existing exception. Development-only client validation output remains excluded from the release JAR. Registration, cleanup, dimension matching, rental counts and JSON persistence logic are preserved.

## Verification

- Offline Gradle `build`: successful; 40 unit tests, zero failures/errors.
- `RentRegistrationTest` compiles the actual `RegionTeam`, `RegionTeamsFile`, `FileHelper` and `AtomicJsonFile` sources in an isolated harness. Minecraft, FTB and logger adapters use stubs; JSON persistence uses actual Gson and atomic file writes in a JUnit temporary directory.
- 1,200 unchanged calls after initial registration, a case-only type change and 2,400 calls after JSON reload preserve file bytes and a sentinel modification time. These calls emit no registration diagnostics.
- Identical coordinates in Overworld and Nether create two records; changing one type keeps two records and updates case-insensitive counts. Added and changed records survive JSON reload. Only the two additions and one type change produce debug messages.
- Production source audit finds no remaining `System.out`, `System.err` or `printStackTrace` calls outside development validation classes.
- Entry-content comparison against `cplots-1.0.8.jar` changes only the seven edited production classes, the nested `RegionTeam$RentAcceptorPos` class (enclosing source line positions) and `META-INF/neoforge.mods.toml`. All other entries are byte-identical; no entries were added or removed. No test classes are packaged.

No Minecraft server/client or GameTests were launched for this release. No worlds, synced reference, deployment directories or the Forge 1.20.1 workspace were modified.

Artifact: `build/libs/cplots-1.0.9.jar`

SHA-256: `6B6B527BCC3821234CAB321012B7AB68FCAB418D24FFA72FC0BE0B6D7EC3F9CD`
