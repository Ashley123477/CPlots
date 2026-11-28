# CPlots 1.0.28

## Behavior

- Rent payments prepare one complete lease record and use its atomic ledger replacement as the commit point. Before that write succeeds, a currency callback, validation or write failure restores the prior wallet component, bank balance and ledger record. Loaded rent state, tenant provenance, security and rental counts are published after commit. Renewals retain the existing tenancy ID. The packet handler does not perform a second independent rent write after payment.
- Derived team-position files and client/security notifications are updated after the canonical commit. A failure there does not falsely report an unpaid rental or charge twice; derived state is retried once per second. Currency callback failures before commit are refunded too. Successful atomic JSON replacement no longer attempts cleanup on the already-moved temporary path.
- Spectators are rejected before custom rent commands are processed, and the payment API independently rejects them. Both renewals/cancellations and new rentals are covered. Normal survival/officer rent actions retain their permissions.
- Native living-entity block-destruction hooks now consult plot breaking rules. Zombie door breaking checks both door halves, including when only the other half is protected. The running goal rechecks current rules and clears its break animation on denial, preventing a rule change during the 240-tick goal from bypassing protection. The shared event also covers native Wither/dragon destruction hooks. Allowed/unprotected behavior remains available; this does not introduce a general sheep or dispenser ownership policy.
- Local team rename commands and FTB party property-change events synchronize current names by UUID into occupied leases, including unloaded dimensions. Loaded block/client/security labels refresh immediately without changing expiry, membership or tenancy ID. Direct tenant assignment initializes its security profile immediately too, keeping subsequent definition reloads stable. Reconciliation at startup and once per second repairs legacy stale labels. Canonical team-file write failure restores the previous team name; a lease-label write failure retains the canonical team name and retries label persistence.
- Payment rollback handles synchronous failures before commit. Wallet/player data, bank chunk data and the plot JSON ledger remain separate Minecraft storage files; this is not a general power-loss transaction spanning all files or arbitrary third-party callback side effects.

Protocol remains 3. Ledger and snapshot formats remain unchanged; no world conversion is required. Version 1.0.28 adds no new gameplay timer. Development tests/templates and optional fixture mods remain excluded from releases.

## Regression coverage

Eight new native cases and a separate-JVM restart case cover:

- Real blocked ledger writes for initial payments and wallet-plus-bank renewals; exact refunds, unchanged native rent/security state, deadlines, provenance, rental counts and durable records; successful retries and bank callback exceptions.
- Failure of the derived team-position write after the canonical lease commits, with automatic recovery and no second charge.
- Direct and packet spectator payment/cancellation denial, vacant plots, and normal survival renewal/officer cancellation controls.
- Protected lower/upper door halves, native eligibility hooks, forced running goals, protection changing immediately before destruction, and allowed controls; native Wither/dragon destruction events and global rules.
- Fallback rename commands, FTB property events without a login, native client updates, unloaded-dimension labels without chunk loading, unchanged tenancy terms, successful-payment persistence and startup reconciliation of a saved legacy label.

`check`/`build` now verify 75 required native regression executions across eleven sequential server launches, alongside unit tests. Shared-world restart runs explicitly wait for their preparation JVM; the preparation report is verified before restart overwrites it. `porting/test-sixteenth-review.ps1` adds the earlier integration, optional-mod, restart and all client validation suites. The previous fifteenth-review runner delegates to the current runner so its default gate expectations remain usable.

## Verified results

Verified on 20 October 2026 with Java 21, Minecraft 1.21.1 and NeoForge 21.1.262:

- 83 unit tests passed, with zero failures, errors or skips.
- The complete runner passed 189 native regression executions, including the 75-execution automatic gate, earlier integration suites, copied-world snapshots, modded fluids, NPC fixtures, runs with/without Corpse, and fresh-process restarts.
- Client validation passed 29 rent-option cases, 100 geometry-option cases and 16 rent-layout scenarios. Separate client launches passed boundary-setting save and reload checks.
- The extended reload suite caught a cached security-profile initialization mismatch. Immediate tenant assignment now initializes that profile, with an explicit serialized-owner/name assertion in the new suite. The entire validation runner passed again after the correction.
- The final offline `build` passed and reran all 75 mandatory native executions across eleven server launches before publication.
- The release archive audit passed: version, production classes, mixin registration, bundled authentication dependency, absence of development test classes/templates/fixture mods, and byte-identical staged/published archives.

Evidence: `build/review/sixteenth-extended-suite.log`, `build/review/sixteenth-results.json`, `build/review/sixteenth-check.log`, `build/review/sixteenth-build.log` and `build/review/sixteenth-archive-audit.log`. The definition-loading/cache and copied-region checks also write their existing `porting/*-gametest.log` and `porting/region-bootstrap-regression.log` reports.

Published artifact: `../LATEST BUILT JARS/cplots-1.0.28.jar` (6,123,045 bytes).

SHA-256: `8AA16136420616844E5C0261A9774EE9B1C2262385483F563A65C955DC98C2D6`.
