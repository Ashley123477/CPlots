# Rent Acceptor status layout — CPlots 1.0.7

The reset countdown, rental limit and warning previously used fixed Y offsets separated by only 5–10 pixels. The party warning overlapped the limit/countdown and had no wrapping.

The screen now measures and wraps each section, draws countdown → limit → warning with two pixels between text lines, and reserves the complete header before centering the container. Text wraps to the available logical window width, capped at 320 pixels with side margins. The header stays six pixels above the container. Container slots, buttons, hover rectangles and background share the same computed origin. Load Plot is positioned below the container and any resident-team tab, with a nine-pixel gap. Extremely tall headers can scale to the available vertical space; all 16 tested client layouts retained full-size text.

Payment/cancellation/reset packets, rental permissions, Load Plot's administrator/countdown visibility conditions and the three-second warning lifetime are unchanged. This change retains the existing team-save, provenance, review and spectator-menu fixes in the workspace. No world or gameplay data migration is involved.

## Verification

- 39 JUnit tests passed, including layout bounds for small/large logical viewports, wrapped-row counts, optional countdown/button and resident tab, and header/container/footer separation.
- All 21 existing required GameTests passed; the build completed successfully.
- 16 opt-in Minecraft client-rendered previews passed with the actual game font, production status renderer/layout, container texture and button renderer. Physical windows: 640×480, 854×480, 960×720, 1280×960, 1280×720, 426×300 and 320×240; GUI scales 1–4. Each window/scale was checked with and without a countdown. The smallest windows additionally used a long wrapped warning and a resident-team footer alongside Load Plot.
- Screenshots were visually inspected at 320×240, with/without countdown and long wrapping, and at GUI scale 4. They show separate rows and no container/button collisions. The preview does not open a world or send gameplay packets; full multiplayer interaction was not rerun for this display-only change.

Commands:

```powershell
./gradlew.bat test --offline
./gradlew.bat runClient -PrentLayoutValidation --offline
./gradlew.bat build runGameTestServer --offline
```

The opt-in client uses the isolated `run-rent-layout-tests` directory, writes `rent-layout-validation.json` and `screenshots/rent-status-*.png`, and exits automatically. Its harness is excluded from release JARs. Logs: `porting/rent-status-layout-unit.log`, `porting/rent-status-layout-client.log` and `porting/rent-status-layout-release.log`. The pre-change screen/build configuration snapshot is `porting/pre-rent-status-layout-20261007/`.

Release: `build/libs/cplots-1.0.7.jar` (6,030,019 bytes). SHA-256: `939CACE4AE200EB7D8FBE4A3DA6CB8B29A2C5C22C5B29D78DA7D5B5C65D8CC87`. The archive contains the new layout/renderer and excludes development test classes/fixtures and CEconomy implementation classes. CEconomy 1.0.4 or newer remains required.

No deployment, original-world changes, live client/server edits or full-world migration were performed.
