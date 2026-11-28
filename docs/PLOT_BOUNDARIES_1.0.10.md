# CPlots 1.0.10: F3+B plot boundaries

Built 2026-10-07 for Minecraft 1.21.1, NeoForge 21.1.255 and Java 21. Builds on 1.0.9, preserving startup geometry, persistent protection/economy fixes, rent GUI layout, spectator restrictions and production debug-log cleanup.

## Rendering and client data

`RegionProtectorRender` now subscribes to `RenderLevelStageEvent.AFTER_BLOCK_ENTITIES`. Boundaries are drawn once in world coordinates with the camera translation, using the existing depth-tested `RenderType.lines()` and current render buffers. The Region Protector no longer has a block-entity renderer, so its chunk's compiled render list, section visibility and protector bounding box do not select the overlay.

Inspection of the pinned NeoForge/Minecraft sources found:

- `SectionCompiler` adds `shouldRenderOffScreen()` block entities to the global renderer collection after compilation. That flag was already true, and it does not eliminate all culling.
- `LevelRenderer` applies `ClientHooks.isBlockEntityRendererVisible()` to both section and global block entities. That hook calls the **renderer** extension's `getRenderBoundingBox(blockEntity)`, which defaults to the protector block. The similarly named method on `RegionProtectorBlockEntity` is not the extension invoked here.
- The old `shouldRender()` returned true, so its `getViewDistance()` value of 64 was not an effective boundary-distance policy.
- `RegionHelper.allProfiles` is server-owned. There is no complete remote-client region/ledger synchronization. An integrated server's shared static index must not be used as a client source.

The overlay has a separate client-level cache populated by protector `onLoad()` and removed by `setRemoved()` (including chunk unload). It keeps live block-entity/profile references, so received NBT geometry, rules/type edits and rent state are read at render time. Replacement removal is identity-checked so removal of an old instance cannot delete its replacement. Level unload, disconnect and client-level identity changes clear the cache; rendering also checks exact level identity. Server block entities never enter this cache, and its lifecycle bridge contains no Minecraft client-only classes.

Visibility uses the full world-space region AABB against the camera frustum. Distance uses the closest point on that AABB, including Y, in blocks (`chunks * 16`); a camera inside the region has distance zero. It does not use the protector position. Large regions therefore remain eligible when a nearby region boundary is visible and the loaded protector is outside the camera view or beyond the boundary distance. Distance limits select whole region boxes, rather than clipping individual line segments to a sphere.

Existing white/green/blue colors, red PVP precedence and 0.4 rented shading are preserved. Untyped regions remain hidden from ordinary players and visible to creative/spectator players. Global regions are excluded. The spectator's separate 1-block protector marker retains its color and now uses its own frustum/distance checks. F3+B and the client preference must both be enabled.

## Config

Open **Mods → CPlots → Config**:

- **Show plot boundaries with F3+B** defaults to ON.
- **Boundary distance** defaults to **Match render distance**. The slider also accepts 1–32 chunks, capped at the client's effective render distance. Changing render distance updates that cap immediately.

Settings apply immediately and save on screen close, including Done/Escape, to `config/cplots-client.toml`. In that file, `boundaryDistance = 0` means Match render distance. These are client preferences, without a restart requirement or server setting/sync. The config factory is registered on the physical client only.

## Verification

- Offline release `build` passed **46 unit tests**, with zero failures/errors, including the existing 40 tests. Log: `porting/boundary-release-build.log`.
- New tests use the real Minecraft `Frustum`, AABB and region geometry. They cover 72 camera yaw angles for a large region, a visible region with a protector behind the camera and beyond the chosen distance, bounds edits, exact distance cutoffs, vertical distance, render-distance matching/capping, F3+B/preference gates, player visibility and global exclusion.
- Cache tests cover edits via live references, removal, replacement, unload, dimension changes, delayed old-level unload and reconnect/disconnect clearing.
- Read-only performance input: `porting/region-startup-fixture/PlotLedger.json`, the copied city's 700-region set. One global region is excluded. A warm 10,000-frame sweep over the remaining 699 AABBs and 72 camera rotations measured **5.141 microseconds per frame** for distance/frustum selection on this machine. This benchmark uses prebuilt bounds and measures CPU selection, not profile allocation, line submission, GPU time or in-world FPS. Output is in `build/test-results/test/TEST-com.ashley.cplots.client.PlotBoundaryTest.xml`.
- Two isolated development client launches exercised the actual Mods config factory and rendered the GUI. Default ON/Match values were verified; UI interaction changed values to OFF/3 chunks immediately; close wrote the client TOML; a fresh launch verified OFF/3 and restored defaults afterward. Logs: `porting/boundary-config-client-save.log` and `porting/boundary-config-client-reload.log`. Screenshots: `run-boundary-config-tests/screenshots/config-defaults.png`, `config-edited.png`, `config-reloaded.png`. The isolated client's saves directory is empty.
- Release archive comparison against 1.0.9 changes only the intended renderer/lifecycle/config/client registration classes and mod metadata. `CPlotsConfig$Common` changes with enclosing source line positions. All other existing entries are byte-identical. No entries are removed, and no validation classes or test fixtures are packaged. Audit: `porting/boundary-release-archive-audit.json`.
- Production console-print audit remains clear outside development-only validation classes. No startup geometry, ledger, economy, networking or debug-log behavior was replaced.

Reproduce the new checks:

```powershell
$env:GRADLE_USER_HOME='C:\Users\Ashley\.gradle'
./gradlew.bat build --offline
# The first GUI test expects defaults in its isolated directory.
./gradlew.bat runClient -PboundaryConfigValidation --offline
./gradlew.bat runClient -PboundaryConfigValidation -PboundaryConfigReload --offline
```

## Limitations and scope

**Camera culling and unavailable client data are different.** Received protectors in loaded client chunks render independently of camera/section selection. If the protector chunk was never received or has unloaded, that region's current data is unavailable to this client and its boundary cannot be rendered. A large region overlapping the camera's neighborhood does not itself cause the distant protector's chunk/profile to arrive. This release does not retain stale unload snapshots, introduce a complete server-to-client region protocol, force chunks to load, or read server-world data from the renderer.

World-based manual camera rotation, multiplayer edits/removal, portal transitions, and GPU/FPS measurements in the copied city were not performed. Those need an authorized in-world session; the automated frustum/cache tests and world-free GUI launches are the verification performed here. No world was opened or modified, no synced reference or Forge 1.20.1 files were modified, and nothing was deployed. Prior world-based GameTests were not rerun for this release.

Release: `build/libs/cplots-1.0.10.jar` (6,039,563 bytes).

SHA-256: `93BC25D64C4690BB325D4C155F20BD57632902A59072CAB4124069080FCB0716`.
