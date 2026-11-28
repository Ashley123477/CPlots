# CPlots 1.0.17

## Changes

- The Rent Acceptor operator editor validates the entire options submission before sending a packet. Blank, malformed, negative or overflowing prices/reset delays no longer silently become zero. Invalid, nonfinite and unsupported rent durations are also rejected. The editor displays a specific error, highlights/focuses the field and preserves the entered text, including across resizing. Editing clears the error; Enter and keypad Enter submit. Explicit zero prices and reset delays remain valid.
- Plot definition names, editable references and packets share the existing wire limit of 100 Java UTF-16 code units. Keys of 65–100 units no longer truncate to the editor's old 64-character limit. Names remain case-sensitive, nonblank and trimmed; an empty acceptor reference is allowed. CSV imports retain their existing whitespace normalization. Packet decoding preserves key whitespace so an invalid reference cannot silently alias another definition.
- Local/remote/cache definition candidates with oversized names are rejected before publication or cache replacement. Existing oversized acceptor references remain intact in block NBT and the world ledger. Opening or resizing the editor preserves their full text and shows an error; applying options requires an explicit valid replacement or clearing the reference. Server validation also rejects invalid references before mutating terms. Existing occupied leases and their paid deadlines remain intact, and renewals still use saved terms.

The payload format and protocol version remain unchanged: the wire limit was already 100. Install matching 1.0.17 client/server builds to obtain both editor and authoritative definition validation. Existing invalid definition source files are preserved for operator repair.

## Regression checks

```powershell
./porting/test-sixth-review.ps1
./gradlew.bat build --offline --console=plain
```

The script runs the unit suite, two new native Minecraft GameTests, an isolated client editor check and all previous base, integration and fresh-process restart tests. `-SkipFocused` and `-SkipClient` reuse immediately preceding successful logs/reports for those checks. Test classes and templates are excluded from the release JAR.

- Nine added unit tests cover malformed/overflowing numbers, intentional zero/max values, fractional hours, key boundaries, Unicode, CSV/local definitions, actual packet encoding/decoding and preservation of the published snapshot/cache after rejection.
- `runSixthReview` exercises real server packet handlers with 64-, 65- and 100-unit keys, Unicode, invalid whitespace/length/missing references and invalid numeric terms. It verifies complete block-state preservation after rejection and explicit zero terms. A second scenario verifies oversized legacy NBT and ledger preservation and explicit repair without changing the occupied team or paid deadline.
- `runClient -PrentOptionsValidation` opens the actual operator screen and native EditBoxes without opening a world. It checks 29 cases: malformed/overflowing inputs send no options packet, errors focus the field and preserve text, supported keys round-trip exactly, legacy references remain intact until explicit repair, zero/max values submit and resizing preserves edits/errors. The test captures outgoing packets through an overridden send method; separate server GameTests exercise authoritative handling. Screenshots were visually checked at 854×480 and 640×480 with GUI scale 2.

Client evidence: `run-rent-options-tests/rent-options-validation.txt`, `run-rent-options-tests/screenshots/rent-options-invalid.png` and `run-rent-options-tests/screenshots/rent-options-corrected.png`. Logs: `porting/sixth-review-focused.log`, `porting/sixth-review-client.log`, `porting/sixth-review-suite.log`, `porting/sixth-review-build.log` and the existing suite logs. Unit report: `build/reports/tests/test/index.html`.

## Verified results (2026-10-17)

- **71 unit tests passed**, with zero failures, errors or skipped tests.
- **46 required Minecraft GameTests passed**, including both new scenarios and all 44 existing base, focused, integration and restart tests.
- **29 native client editor cases passed**; both screenshots were visually checked.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.17.jar` (6,064,419 bytes).
- Archive checks verified version 1.0.17, all changed implementation classes, exclusion of development tests/templates and matching staged/published SHA-256 hashes.
- SHA-256: `6FFABB150BFDA6782BF3AC5AF1845D0C5137EDCF6BB56FD37CEB26A340D8FCFC`.
