> Historical record for the build described below. For current development and release information, see [DEVELOPMENT.md](DEVELOPMENT.md) and [revision216-fa.md](revision216-fa.md).

# Android2.4.2 build208 — LOCAL TEST ONLY

Historical local-test record: the user subsequently authorized publication. See BUILD208-VALIDATION.md for the release status.

No source commit, push, release publication or production-site deployment is authorized for this revision. Public update metadata remains on207.

Recycled native list rows and background filtering replace full view rebuilding. Cards preserve the complete translated title and provider symbols, with a separate right-side flag. Selection stays on the server page. The structured draft editor preserves unknown options, list position, group, favorite and selection; saving does not mutate the active engine profile or disconnect. Saved connection changes apply on next connection. Both connection modes now capture device traffic with Android VPN/TUN; proxy mode also advertises HTTP proxy.

82 JVM tests, signed release/lint and15 synthetic Android UI checks pass. Actual ARM traffic remains unverified. Self-update uses verified PackageInstaller sessions and requests USER_ACTION_NOT_REQUIRED on API31+. Android37's Play Protect requested a scan during the debug209 fixture test; declining retained installed208 and the cache, with callback status3. Unattended success and automatic relaunch are NOT verified. Never claim that scan/confirmation prompts have been eliminated. The209 fixture is debug-only and is not a release.
