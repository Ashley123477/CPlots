# Optional Google Sheets plot definitions

The Sheets loader is owned by CPlots and bundles its own relocated Google authentication library. It never calls CEconomy trade loading, CalemiCrime or CrimeAdditions. The existing CEconomy wallet, bank and security integration remains unchanged.

## Defaults and local loading

In `config/cplots-common.toml`, every setting under `["Plot Definitions"]` defaults to false or an empty string:

```toml
["Plot Definitions"]
plotSheetEnabled = false
plotSheetLoadOnStartup = false
plotSheetApi = false
plotSheetId = ""
plotSheetTab = ""
plotSheetCsvUrl = ""
plotSheetCredentialsFile = ""
```

With remote loading disabled, startup reads `config/cplots/Plots.json`; `/cplots plots reload` asynchronously reloads that file. The existing JSON object keys are the plot names. Local files are not replaced by downloads. A last-valid snapshot is maintained separately in `config/cplots/Plots.last-valid.json`.

Each new server/world session starts with an empty in-memory definition snapshot before loading valid local/cache data. If both startup sources fail, definitions from a previous world in the same application session cannot carry over. Existing malformed files and saved acceptor terms remain intact; missing-definition vacant acceptors reject new rentals. Explicit reload failures within an active session continue to preserve the active snapshot and last-valid cache.

The new command needs permission level 3 and accepts an operator or the server console (enter `cplots plots reload` in the console). It acknowledges immediately, performs download/authentication/parsing/cache writes on a dedicated I/O thread, and publishes an immutable snapshot on the server thread. Concurrent requests are refused until the current request finishes. The older `/cplots reload` still performs its broader legacy reload; use the new command for definitions alone.

## Private Google Sheets: service account

1. Enable the Google Sheets API in your Google Cloud project. Create a service account and download its JSON key.
2. Share the spreadsheet with the JSON file's `client_email`, with Viewer access.
3. Keep the credentials JSON outside modpacks, source control and shared client folders; restrict filesystem access to the server administrator and server process.
4. Set `plotSheetEnabled = true`, `plotSheetApi = true`, your `plotSheetId` (the identifier in the spreadsheet URL), `plotSheetTab` (the tab's exact title), and `plotSheetCredentialsFile` (the server's JSON file path). Use forward slashes in Windows TOML paths, for example `C:/server-private/cplots-service-account.json`.
5. Enable `plotSheetLoadOnStartup` only if you want an automatic asynchronous fetch when the server starts. Otherwise run the reload command when ready.

Only service-account JSON is accepted, with the `spreadsheets.readonly` scope. CPlots uses the same authentication approach as CEconomy: Google's supported authentication library, `ServiceAccountCredentials.fromStream`, scoped credentials and `refreshIfExpired`. Tokens are cached and automatically refreshed on subsequent fetches when expired; a valid token is reused. No periodic download is scheduled. Replacing the credential path loads a new account; restart the server after rotating a JSON key at the same path. A configured JSON file takes precedence over the optional `CPLOTS_GOOGLE_ACCESS_TOKEN` environment variable. An externally supplied token must be renewed externally; automatic refresh applies to service-account credentials.

The loader does not log credentials, keys, tokens, response bodies or exception causes. Operator failures use a fixed redacted message. Do not enable third-party HTTP wire logging around credentials.

## Public CSV

Set `plotSheetEnabled = true` and leave `plotSheetApi = false`. Supply either an HTTPS published CSV URL in `plotSheetCsvUrl`, or a publicly accessible Google spreadsheet ID and tab name. The latter uses Google's public CSV export. Credentials are unused in public mode. An HTML login page is rejected as an invalid document.

## Sheet schema and validation

The first row must contain these case-sensitive headers; column order can vary:

```csv
plotName,rentType,rentTimeHours,rentCost,autoReset,resetTimeSeconds
bilbo_motel_room,Residential,0.5,100,true,10
bilbo_motel_room_max,Residential,24,1000,true,10
```

API loading reads columns A:F with unformatted values; keep all six columns in that range. CSV supports quoted fields, escaped quotes, CRLF and UTF-8 BOM headers. Blank rows are ignored. A header-only sheet intentionally removes all central definitions.

`plotName` must be nonblank, unique and at most 100 Java UTF-16 code units, matching the editor and packet limit. It matches the existing JSON object key and persisted rent acceptor `FileKey` exactly, including case. Sheet key whitespace is trimmed; local keys must have no leading/trailing whitespace. Names are identifiers, never coordinates or ownership records. Oversized definition candidates are rejected without replacing the active snapshot or last-valid cache. Existing oversized acceptor keys remain intact in NBT and the ledger; the editor preserves their full text and requires explicit repair before submitting options. An empty acceptor reference is allowed to detach it from central definitions.

`rentType` must match a currently configured key in `RentAcceptorTypes.json`, case-insensitively. Accepted names use the configured key's spelling and limit; saved/imported ownership counts also match case-insensitively. `rentTimeHours` preserves fractions in the existing float field; duration must be finite, positive and no more than `Integer.MAX_VALUE` seconds. Fractional seconds round up to a whole second. Definitions, operator packets and persisted ledger terms use the same duration contract. Existing paid expiry deadlines are never clamped to a refill cap. `rentCost` must be an exact nonnegative long integer. `resetTimeSeconds` must be an exact integer from 0 through `Integer.MAX_VALUE`. `autoReset` must be true or false. Missing fields, duplicate plot names or JSON keys, duplicate headers, malformed documents, invalid types and invalid/overflowing numbers reject the entire candidate. No partial rows are published. Limits are 8 MiB per document and 10,000 definitions.

## State and deleted definitions

Definitions are configuration, not world state. A reload never reloads `RegionTeams` or `PlayerData`, evicts residents, restarts active rent, writes reset templates, or changes geometry or inventories.

Occupied acceptors keep all saved terms, including rent type, duration, cost, reset policy and reset delay, throughout occupancy and renewals. Updated definitions apply only when the acceptor is vacant **and already reset**. This also preserves an existing pending reset's policy and timer. A definition reload itself never triggers a reset. Natural expiry and the existing reset cycle continue normally.

Deleting a key removes it from the central snapshot. Existing acceptors retain their saved settings, protection, team links and FileKey, including across chunk loads and server restarts. Occupied acceptors may renew under their saved terms. Once vacant, a missing-key acceptor refuses new rental payments until an operator restores the key (or explicitly changes its FileKey). No team ownership or reset state is cleared by deletion.

## Failure and restart recovery

Every candidate is fully parsed and validated before a new cache is written to a unique sibling temporary file and atomically moved over the previous cache. Only then is it published. Filesystems without atomic replacement support reject the reload; there is deliberately no non-atomic fallback. Download, authentication, validation and cache-write failures retain both active definitions and the previous valid cache. Reload never overwrites `Plots.json`.

When remote loading is enabled, startup uses the validated last-valid cache first, then optionally fetches the configured source in the background. If there is no usable cache, it tries the local file. With remote loading disabled, local JSON is preferred and a valid cache is the fallback. If neither is valid, CPlots reports the issue, retains existing acceptor state and has no new definitions on a fresh process. Invalid files remain intact for repair. A cache is definitions only; world NBT and world-scoped ownership files remain authoritative for occupied plots.

## Verification

```powershell
./gradlew.bat test build
./porting/test-plot-loading.ps1
```

The script uses only `run-plots-loading-tests`, a dedicated development world/config, and an unreachable loopback HTTPS URL for the offline restart. It does not read or write installed packs, Google Sheets or original worlds. Unit tests use generated temporary service-account keys and a mocked Google token endpoint; no live account is contacted.

Coverage includes successful CSV/API/local parsing and cache commit, fractional durations, duplicate/malformed/invalid candidates, cache write failure, authentication failure and redaction, service-account readonly JWT scope, expired-token refresh and valid-token reuse, actual console async reload, saved FileKey, occupied state/inventory/template preservation, retired rental rejection, and a fresh-process offline startup using the last-valid cache and saved occupied NBT.

Validation on 2026-10-05: `test build` passed all 17 unit tests. Both isolated GameTests passed, including a second JVM/server startup against an unreachable source. Logs: `porting/plot-loading-build.log`, `porting/plot-loading-gametest.log` and `porting/plot-cache-restart-gametest.log`. The release JAR contains `META-INF/jarjar/cplots-google-auth-1.50.0.jar`; development test classes and test structures are excluded. Live Google credentials/access and a live private spreadsheet were not exercised.
