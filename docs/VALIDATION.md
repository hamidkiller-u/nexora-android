> Historical record for the build described below. For current development and release information, see [DEVELOPMENT.md](DEVELOPMENT.md) and [revision216-fa.md](revision216-fa.md).

# Android 2.2 / build 203 — current verification

See `UI-REFRESH-fa.md` for the current changes, tests, teaser and remaining limits. Website/GitHub publication was not performed.

52 unit tests; 21 distinct UI checks; Android VPN permission step; signed build202→203 install upgrade passed. Lint: 0 errors, 27 warnings. Physical ARM VPN and live update delivery remain unverified.

---

Historical validation follows; its public-feed and website statements do not describe build 203.

# Build 202 validation — 2026-12-05

- Signed release, 48 Java unit tests passed (parsing, Reality/Fragment, TUIC settings and DNS bootstrap, DNSTT validation/TCP DNS/UDP blocking, transfers, quality and imports).
- 14 emulator revision checks passed: bilingual navigation/themes, offline transfer rules and TUIC/DNSTT import. An unrelated Pixel Launcher ANR obscured one screenshot under host load; this was not reported as a Nexora connection success.
- Release duplicate gomobile classes fixed by a deterministic AAR transform; sing-box runs in a private bound Android process with a compatible Java bridge. The process-isolated native lifecycle test passed.
- Actual native libbox start, SOCKS listener, stop and restart passed on Android x86_64 using a temporary test ABI build. Release ABI filters remain ARM64 and ARMv7.
- DNSTT also passed an 8192-byte payload round trip from inside the actual app sandbox using the packaged nativeLibraryDir executable, followed by stop verification.
- Actual DNSTT encrypted UDP transport passed three independent streams (32, 8192, 131072 bytes) on Windows and Android x86_64 with a local test server and exact payload comparison. Android standalone-client execution is verified; complete Android ARM VPN/TUN traffic remains unverified.
- TUIC configuration with local rule sets passes sing-box 1.14.7 CLI validation.
- Website: Persian and English at 1440, 768, 390 and 320px, no horizontal overflow or JS errors. Mobile Persian design visually inspected.
- Worker download tests passed: full body, ranges crossing part boundaries, suffix/open ranges, invalid ranges, HEAD and conditional ETag.
- DNSTT upstream dns/noise/client Go test packages passed. Dependencies are vendored with their upstream notices.
- The public feed returned HTTP 200 with 160196 bytes from this host using Nexora/2.1. Emulator external DNS could not resolve radarhub.top; successful end-to-end subscription fetching on that emulator is not claimed.
- This remains a prerelease: provider connectivity, real ARM TUN, IPv6/DNS under traffic and physical Android↔Windows QR transfer are not claimed as tested.

---

# Android 2.1 validation — 2026-12-05

- Current unit suite: 44 tests, zero failures/errors. Includes independent Windows Transfer v1 vector, bounded decompression, raw credential/name preservation, offline subscriptions, group identity, update URL validation, quality ranking, TUIC parsing/configuration, and Xray TLS fragmentation routing.
- RevisionRunner: 12 isolated emulator checks passed. Covers original palette, English/Persian, fixed physical navigation positions, light surface, offline additive transfer, duplicates, settings opt-in and transfer/selection never changing VPN state.
- Debug builds, test APK and Android Lint: passed after the revision. Release build/signature verified with the existing 2.0 signing key.
- Original dark/gold home, import sheet, settings, theme selector and transfer previews inspected. Camera scanning and physical ARM connection are still unverified.
- QR Sync has codec and emulator evidence, not a claim of a completed physical Android↔Windows camera round trip. See QR-SYNC-ANDROID-fa.md for joint acceptance checks.
- No native OpenVPN/WireGuard/SSH engine is claimed. External-client handoff must be tested with those client apps installed.
- Malware blocking is not activated by received preferences; the compatible list/adapter is absent. TLS ClientHello fragmentation is now optional for supported Xray profile types, with configuration unit coverage; real server behavior remains unverified. TUIC config validates against sing-box 1.14.7's Windows CLI; physical ARM traffic is unverified.
- Notifications use a high-importance Android channel; heads-up display, battery restrictions and notification permissions remain under Android/user control. Physical phone verification remains required.

The original preview validation and its limitations follow for history.

# Validation — 2026-12-04

## Android build and static checks

- `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest`, `lintDebug`: passed.
- `assembleRelease`, including `lintVitalRelease`: passed with a separate newly generated release keystore.
- 22 parser/configuration tests: passed, none skipped.
- Android Lint: no errors; warnings remain for custom programmatic view constructors, drawing allocations, fixed QR orientation, Persian hardcoded text/layout, and backup configuration guidance. These are not a zero-warning claim.
- Release APK signature checked with Android SDK `apksigner`.

The host’s Google Maven endpoint returned 404 for a lint dependency; validation used a temporary Aliyun Google Maven mirror and a local copy of the IntelliJ lint dependency. These local paths and mirror scripts are not committed into the project. The standard project repositories remain Google Maven/Maven Central.

## Emulator checks

Environment: Android API 37 x86_64 emulator, ARM native translation available.

- Fresh install contains no fabricated server or subscription: passed.
- Navigation through home, server list and settings: opened and screenshots visually inspected.
- Imported configuration is persisted to the application’s atomic JSON store: passed.
- Unsupported x86 engine is reported as an error without loading the known-crashing ARM translation: passed after guard added.

An earlier end-to-end attempt with a loopback VLESS server crashed inside the emulator’s ARM translation (`SIGILL`, `libndk_translation.so`). No successful native VPN connection is claimed. The final guard prevents that specific unsupported execution path. `SmokeRunner` retains a non-UI mode for future execution against a proper ARM device and the documented local fixture.

## Website checks

- Persian and English at viewport widths 1440, 768, 390 and 320 pixels: passed, no horizontal page overflow.
- Language toggle, stored choice, explicit `?lang=fa/en` precedence: passed.
- No JavaScript runtime errors observed.
- Android buttons target the same relative APK path; deployment bundle includes the signed APK at that path.
- Android and Windows appear in the hero in both languages; Windows links to its coming-soon download card.
- Feature illustrations do not overlap their descriptions in either direction at the tested widths. Windows download remains disabled.
- Android also offers a private GitHub release link that explicitly requires sign-in.
- Desktop Persian and mobile English full-page previews visually inspected.

## Still required before a public stable release

- Successful physical ARM VPN connection, independent app/browser traffic through TUN, DNS/UDP, IPv6 handling, cancellation and reconnection, service death, and Android block-without-VPN behavior.
- Provider-specific HTTPS subscription tests and real usage/expiry headers.
- Camera QR scanning and different phone sizes/font scaling.
- Protocol-specific connections (Reality, WS/gRPC/XHTTP/Hysteria2), including failure cases.
- Final review/replacement of the recovered native dependency, source availability and complete third-party notices.
- Real Windows binary and hosting of the website. The repository and prerelease are private; the site is supplied as a deployment bundle, not a public live domain.

This release is a maintainable application reconstruction and design preview, not a finished audited VPN product.
