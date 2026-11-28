# CPlots 1.0.15

## Changes

- Snapshot validation now checks each saved entity's ID and serialization eligibility, including nested passenger lists. Missing, malformed, unavailable or unsaveable types reject the snapshot before inventory cleanup, entity removal or tenancy release. Both disk/resource data and effective cached templates are checked. A repaired snapshot can be loaded normally. World placement still invokes normal mod callbacks; validation cannot guarantee arbitrary custom entity factories/loaders or process interruption will succeed.
- Plot selection shares `RegionHelper.precedes`: higher priority wins, then the lexicographically smallest persistent dimension/coordinate key. This uses the same tie-breaker already used by economy ownership. Type, spawn and placement-limit lookups no longer depend on `HashMap` iteration order. Each lookup retains its existing eligibility requirements: rule-indexed lookups require an active base rule, while economy ownership requires a typed, ledger-linked region. Equal-priority permission conflicts still resolve to `PREVENT`, including effective tenant overrides. Operators can set different priorities when they need a particular overlapping plot to win.
- Rent quotes use exact integer arithmetic with upward rounding for partial rent. Dividing the full price into quotient and remainder avoids multiplication overflow through `Long.MAX_VALUE` prices and the maximum supported integer-second duration. Full payment charges the exact configured price; zero-cost terms and already-full/over-cap rent retain their existing behavior. Client displays and server payment validation use the same calculation.

## Regression checks

```powershell
./porting/test-fourth-review.ps1
./gradlew.bat build --offline --console=plain
```

Four price unit tests cover both reported precision errors, full/free/over-cap quotes, small fractional charges, maximum long prices and 10,000 deterministic comparisons with an independent `BigInteger` oracle.

`runFourthReview` runs three native Minecraft scenarios in an isolated development world:

- Unknown, malformed, missing and unsaveable entity IDs; an unknown nested passenger; rejection through the vanilla template cache; preservation of inventory, living entities and tenancy state; and a successful repaired snapshot with one restored entity.
- Equal-priority overlap selection across insertion orders and native ledger-backed profile reloads; shared economy/type/placement selection; higher-priority precedence; retained `PREVENT` conflicts; the selected plot's scaled placement limit and residential trading-post restriction.
- Native rent-acceptor quotes and real wallet payment: a wallet short by one unit is rejected without a debit or tenancy, the exact price succeeds, and a near-integer partial quote rounds upward correctly.

The script then runs the existing unit, base, focused, integration and restart suites. `-SkipFocused` reuses an already successful fourth-review log when continuing the remaining suite immediately after a focused run. Test classes and templates are excluded from release JARs.

## Verified results (2026-10-17)

- **62 unit tests passed**, including the four new price tests and their 10,000 oracle comparisons; no unit failures or errors.
- **41 required Minecraft GameTests passed**, including the three new scenarios and all 38 existing base, focused, integration and restart tests.
- `build --offline --console=plain` passed and published `../LATEST BUILT JARS/cplots-1.0.15.jar` (6,056,226 bytes).
- Archive checks verified version 1.0.15, the changed implementation classes, exclusion of development tests/templates, and matching staged/published hashes.
- SHA-256: `BC4FC3F6CD0D0FC0544A09289BC7D011181C54EEA2D3ED74428395172A47DBF5`.
- Logs: `porting/fourth-review-unit.log`, `porting/fourth-review-focused.log`, `porting/fourth-review-suite.log`, `porting/fourth-review-build.log`, and the existing suite logs. Unit report: `build/reports/tests/test/index.html`.
