> Historical record for the build described below. For current development and release information, see [DEVELOPMENT.md](DEVELOPMENT.md) and [revision216-fa.md](revision216-fa.md).

# Android 2.4.0 / build 206 validation

## Import and storage

- 71 JVM tests pass, including 5,000 link imports, stable order-independent batch identity, duplicate filtering, mixed JSON/link transfers, DNS validation and hostile/truncated delta packages.
- Emulator persisted 2,000 profiles as one batch and imported 200 individually named transfer sources as one group. Repeat import added zero duplicates.
- Existing loose profiles and legacy single-profile `import-` groups migrate into config groups. Tests preserve selected profile, favourite and saved ping. Actual subscriptions retain their URLs and separate groups.
- Large lists initially render 60 entries, support show-more, debounce search and throttle ping redraws. Country recognition compiles its lookup once and caches results.

## Settings and interface

- 38 emulator checks at normal font size; 42 at font scale 1.3 (the latter also checks idle/connecting/connected/error widget rendering). Persian and English settings: general, connection, routing, DNS, ports, blocking, subscriptions, background, appearance, personalization and updates.
- Screenshots inspected for import fields, server cards, settings and widget. Redundant quality-test settings and optional connection alerts removed. Update screen omits source URL and announces “New version available”.
- A foreground VPN still uses the Android-required silent service status. The app no longer requests notification permission or posts separate error/disconnect notifications.
- Widget displays connection failure/disconnected state and has connect/disconnect controls. Launcher lock-screen placement is device-dependent; Android's VPN key/lock indicator is system-owned.

## Connection verification limits

- Native Xray/sing-box executables accepted nine generated schema fixtures: VLESS TCP/TLS/Reality, VMess, Trojan, Shadowsocks, Hysteria 2, DNSTT and TUIC, including DNS, ports, filtering and bypass settings.
- Best-server search clears stale rankings and no longer stops after the first three entries in speed mode. Failed profiles cannot outrank verified ones. VPN/proxy startup waits for the local listener and does not leave failed verification in a permanent ready state.
- Attempted the Android native proxy test against a synthetic local VLESS server. Android x86 ARM translation failed with SIGILL on a Go ARM instruction. The architecture guard was restored. **Real ARM TUN traffic, remote provider connectivity, live best-server reconnection and all protocol combinations are not verified.** Desktop schema validation is not proof of Android connectivity.

## Release, updates and installation

- Signed release build and lint pass (0 errors; existing warnings remain). SHA-256 certificate matches builds 203–205: `72c98023fb62b4a7e94588d0964f4188cfe4156d2485b0fe7f697babf79d37b8`.
- APK: 88,511,571 bytes. SHA-256: `51c561f494cd361596e8a620e7ae38df07e8c5ac7c4c10373dabfd3fe03af5c0`.
- Real build205→206 patch: 409,787 bytes (99.5% smaller). The Android Java patch reader reconstructed the signed release byte for byte. Patch SHA-256: `21372a906bcc86b9460ab99c5451cd4066a2273f3bae7425225daf5c3120d6fe`.
- Build205 does not understand delta metadata: the first upgrade downloads the complete APK. Build206 and later prefer an exact-base patch when supplied; wrong base, corrupt download or reconstruction failure falls back to the full APK. Package/version/signing checks precede Android's user-confirmed installer. No silent or unsigned code hot-swaps.
- Future releases must publish a patch and `deltas` metadata for the installed version. Small UI changes generally avoid redownloading unchanged native libraries and geo assets.
- Signing/packaging validation cannot promise removal of Google Play Protect or vendor antivirus warnings. No Google review, Play listing, false-positive appeal or paid registration was performed.

## Deployment

- Shared Cloudflare site also serves Windows. Production patches preserve Windows modules, markup and asset bindings and refuse to overwrite a changed baseline. APK/source/delta assets use the separate Android download Worker.
