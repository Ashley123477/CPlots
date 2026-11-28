# CPlots 1.0.18

## Changes

- Region Protector and Mine Generator editors reject blank, malformed, fractional and overflowing integer input instead of converting it to zero. Rejected submissions preserve all text, show a wrapped error, highlight/focus the offending field and send no geometry/priority packet. Enter and keypad Enter submit; editing clears the error. Explicit zero/negative offsets and signed priorities remain supported.
- The complete form is checked against the server's geometry contract before sending: size axes 1–256, horizontal world bounds, dimension build heights, priority -1000000–1000000 and the separate 1000000-block mine volume cap. Protector geometry retains its larger allowed volume. The existing server packet checks remain authoritative and the packet format/protocol is unchanged.
- The mine shell toggle validates the geometry before sending or changing local shell state. It cannot silently apply zero offsets or change the toggle while rejecting the form.
- Both editors preserve pending text and validation feedback across screen reinitialization, window resizing and GUI-scale changes. Mine updates refresh untouched fields while preserving pending edits, including after resizing and subsequent ticks. Numeric normalization happens only after a successful local submission.

The protector still uses its existing separate geometry and priority packets. Local validation completes before either packet is sent; this does not add a server acknowledgement or a network transaction across packets. Existing saved geometry is not rewritten merely by opening or resizing the editor. Use matching 1.0.18 client/server builds for the current release.

## Regression checks

```powershell
./porting/test-seventh-review.ps1
./gradlew.bat build --offline --console=plain
```

The script runs all unit tests, the native base GameTests (including two new geometry scenarios), and an isolated client launch. `-SkipServer` and `-SkipClient` reuse immediately preceding successful results. Development tests and templates are excluded from release archives.

- Six added unit tests cover malformed/overflowing values across all fields, positive bounded size axes, signed priority bounds, explicit zero/negative offsets, horizontal world limits, coordinate overflow and the separate mine volume cap.
- Two added native GameTests check real dimension-height boundaries, editor/server validation agreement, full packet codec round trips into both actual server handlers and rejection of a bypassed invalid mine shell/geometry request without mutation. The existing 21 base GameTests cover protection, persistence, payments, native menus, mine work and packet rejection.
- The actual editor widgets passed 98 client cases. These include every numeric field, invalid Enter submissions and shell toggles, full text/error preservation across resize/ticks, GUI scales 1–3, exact valid packet contents, incoming server-value changes while typing and correction after errors. The client uses detached block entities and captures outgoing packets through overridden send methods; it opens no world or connection. Separate native server tests cover handler behavior.
- Both error screenshots were visually checked: `run-geometry-options-tests/screenshots/protector-geometry-invalid.png` at 854×480 and `run-geometry-options-tests/screenshots/mine-geometry-invalid.png` at 640×480, GUI scale 2.

Logs: `porting/seventh-review-unit.log`, `porting/seventh-review-server.log`, `porting/seventh-review-client.log`, `porting/seventh-review-build.log`. Client report: `run-geometry-options-tests/geometry-options-validation.txt`. Unit report: `build/reports/tests/test/index.html`.

## Verified results (2026-10-17)

- **77 unit tests passed**, with no failures, errors or skipped tests.
- **23 required Minecraft GameTests passed**, including two new geometry scenarios and the existing 21 base tests.
- **98 native editor cases passed**, including resizing, GUI-scale changes and rendered error checks.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.18.jar` (6,073,182 bytes).
- Archive verification confirmed version 1.0.18, all four changed/new implementation classes, exclusion of development tests/templates and matching staged/published SHA-256 hashes.
- SHA-256: `5D5617F3E8C0C75F1F130814654185443F9793A7F0547998F09E9E4023AE10F2`.
