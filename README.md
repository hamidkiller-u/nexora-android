# Nexora Android

نسخه بازسازی‌شده اندروید با سورس قابل ویرایش، رابط فارسی تیره و طلایی، و صفحه معرفی و دانلود فارسی/انگلیسی.

**وضعیت: پیش‌انتشار 2.3.0، ساخت 204؛ نسخه پایدار تأییدشده روی گوشی ARM نیست.** رابط و تست‌های منطق قابل ساخت هستند. موتور ARM از APK ارائه‌شده بازیابی شده و اتصال واقعی روی گوشی ARM هنوز باید تأیید شود. موتور روی ترجمه ARM شبیه‌ساز x86 کرش می‌کند؛ برنامه اکنون این محیط را پیش از بارگذاری موتور تشخیص می‌دهد.

## Android 2.2 interface revision

- Larger text and navigation; system Back returns from settings categories to settings, and from settings/servers to home.
- Gold full-background adaptive launcher icon, retaining the existing brand artwork in the app.
- Actual color previews for all themes, visible selected states and four server layouts.
- Country/flag presentation preserves Persian provider labels and never rewrites original configuration data. Toggle off to show exact original names.
- Fast endpoint TCP ping uses 12 parallel workers and a 1.2-second connect timeout; DNS resolution is subject to the Android resolver. This is reachability/latency, not authentication or a verified VPN connection. UDP-only profiles display an explicit unsupported result; use full quality tests for them.
- Searchable app picker with real installed-app icons. Domain input accepts URLs and internationalized domain names.
- In-app update downloads verify package ID, advertised version and the installed signing certificate before opening Android's installer. The user authorizes installation; there is no silent install. Policy comparisons use BuildConfig.VERSION_CODE.
- Removed About copy and free-configuration source. Adult filtering has a short user-facing description.
- Build 204 publishes the signed Android APK, source archive, website teaser and update metadata together.
- The 30-second vertical teaser uses recorded app screens, sample profiles and the existing FATALITY recording by Kordhell. It does not show an authenticated live VPN session.

## Build

Requirements: JDK 17, Android SDK platform 34, build-tools 34.0.0 or compatible installed tools. Android 7/API 24 minimum, target API 35.

```sh
./gradlew assembleDebug testDebugUnitTest lintDebug
```

On Windows use `gradlew.bat`. Set `ANDROID_HOME`, or create an untracked `local.properties` containing `sdk.dir=...`.

For a signed release, keep the private signing backup **outside this repository**, then:

```powershell
./scripts/build-release.ps1 -SigningDirectory 'path/to/private-signing-backup'
```

The script reads passwords into process environment variables and clears them afterward. Never commit the private backup, a token, or user configurations. The new key **cannot** update an installed 1.0.1 signed by the original key. Export configurations before uninstalling the old application.

## Android features

- Native Java Android UI, Persian RTL, vector brand mark, stateful connection control.
- VLESS/Reality, VMess, Trojan, Shadowsocks, Hysteria 2 link parsing; WebSocket, gRPC, XHTTP and HTTP Upgrade configuration generation. Protocol connectivity remains subject to ARM device testing.
- TUIC profiles use sing-box 1.14.7 through the Android libbox AAR; other imported V2Ray profiles continue to use the recovered Xray core. The sing-box Android wrapper is GPL-3.0; review the bundled notice and source-distribution obligations before publishing an APK.
- Built-in free configuration sources and their entry points have been removed. User-supplied subscriptions remain supported.
- HTTPS subscriptions with redirect restrictions, timeouts, a 4 MiB limit, usage/expiry headers, and preservation of existing servers on fetch failure.
- Clipboard, local text/JSON files, incoming share intents, QR import and QR/link export.
- Atomic local persistence, server search, favorites, rename/edit/delete, subscription management.
- HTTPS response testing through the native proxy: median of three attempts, variation and failed requests. Optional bounded download throughput (up to 1 MiB); maximum three speed-test candidates. These are momentary estimates, not guarantees.
- Android foreground VPN service, stop notification, cancellation, core monitoring, IPv6 capture, per-app exclusions.
- DNS selection, direct domain routing, Iranian IP/.ir direct routes, optional advertisement domain blocking.
- Optional Xray TLS ClientHello fragmentation for compatible TLS/REALITY VLESS, VMess and Trojan profiles. This is an experimental transport setting, may reduce speed, and does not guarantee DPI bypass; Hysteria 2 and imported custom JSON are not modified.
- Tunnel ready and HTTPS-verified connectivity are distinct states. A failed verification endpoint does not tear down a manually started tunnel; automatic best-server connection still requires verification.
- Quick Settings tile and Android’s own always-on/block-without-VPN settings.

## Android 2.1 revision

- First-launch Persian/English selection, with fixed bottom navigation: Home right, Servers middle, Settings left.
- Original dark/gold palette remains the default. Ten optional Windows-inspired palettes, light/dark/system modes, custom accent, button shapes and size, spacing, roundness, preset and animations.
- Settings grouped for Android; battery and notification controls open the official Android settings for the user to approve.
- QR Sync supports Nexora Transfer v1, exact original links, offline previews, selective additive imports, QR images and .nexora files. See [Android handoff](docs/QR-SYNC-ANDROID-fa.md).
- OpenVPN, WireGuard and SSH profile import/management and external-client handoff only. Their native engines are **not bundled**. V2Ray-family profiles use the existing recovered engine.
- HTTPS version policy can announce an update and require a minimum version. It fails open on network errors, never installs silently, and currently requires no forced update (`minimumVersionCode: 0`).

## Website

`site/` is a responsive standalone Persian/English product and download page. Language is selectable and retained locally. `?lang=en` and `?lang=fa` are supported. It introduces Android and Windows in the hero, includes a direct Android download, a sign-in-required GitHub download alternative, and a disabled Windows placeholder; no Windows binary is bundled.

Prepare a deployable directory including the signed Android APK:

```powershell
./scripts/prepare-site.ps1 -ApkPath 'app/build/outputs/apk/release/app-release.apk' -Destination '../Nexora-Website'
```

Serve that directory on any static web host. The download works at `downloads/Nexora-Android-2.1.0-preview.apk`. The site at `https://hamidgogoli.ir` uses the single `nexora` Cloudflare Worker and serves both platform sections and public Android downloads. The production `nexora` Worker also serves the independently maintained Windows site. Do not deploy this Android snapshot over that shared Worker. Android download handlers and assets must be merged with the current production modules before a coordinated site deployment. Publishing this private repository alone does **not** publish the website. Private GitHub release assets require GitHub authentication. The display phone is an illustrative rendering, with clearly labeled sample data, rather than a claim about a live connection.

## Source ownership and native dependency

Application/UI/parser/service sources were reconstructed as a maintainable Android project; the supplied Windows backup was read as a feature reference and was not modified. The native `libgojni.so` binaries and geodata came from the user-provided APK. Their Go implementation was **not recovered as source**. See [native dependency notes](docs/NATIVE-CORE.md) before distribution or engine upgrades.

See [validation](docs/VALIDATION.md), [feature parity](docs/FEATURE-PARITY.md), and [signing](docs/SIGNING.md). Nexora application code is distributed under GPL-3.0 (see LICENSE). Third-party components retain their own licenses. The recovered native wrapper still lacks corresponding source; do not describe this repository as a fully reproducible native-core distribution.

## Build 202 completion

- Android version stays **2.1.0**, versionCode **202** so the previous 201 installation can update using the same signing key.
- DNSTT: native TCP tunnel, public-key/domain/resolver form, link/QR/subscription import and explicit UDP limitations. See [DNSTT guide](docs/DNSTT-fa.md).
- TUIC uses the same engine dispatcher for quality tests and VPN; custom proxy ports, bootstrap DNS, direct domains, Iranian routes, ads/adult rule sets and DNS strategy are applied.
- Xray TLS fragmentation is the optional anti-DPI tool; no universal bypass guarantee is made.
- Historical build 202 included an optional public feed; build 203 removes it completely from app and instrumentation.
- Android intent handling recognizes TUIC and DNSTT. Android 7 process cleanup is supported.
- DNSTT source and vendored dependencies, upstream sing-box 1.14.7 source and the libbox Java wrapper are included under `native/`. Upstream source is preserved, but the libbox binary has not been reproduced from it. Recovered Xray/tun2socks JNI wrapper source remains unavailable.
- The Worker streams the APK from bounded static parts with HTTP range/HEAD/ETag support. Use `python scripts/prepare-download.py <signed-apk> site/downloads` before deployment. Ordinary static-host bundles can continue using `scripts/prepare-site.ps1` and a complete APK file.

The native engines run in separate Android processes: the VPN/main process owns recovered Xray/tun2socks; a private bound `:singbox` process owns libbox. The Gradle preparation task removes duplicate `go.*` classes from the prebuilt AAR and keeps the application bridge, which selects one native library per process.

## Android 2.3 / build 204

- TUN/VPN captures device traffic; local proxy mode runs SOCKS5 and HTTP without creating a VPN interface. Other apps must explicitly use the proxy in that mode.
- Android HTTPS probes use HTTP CONNECT, independent destinations, bounded timeouts and automatic retries after failure. A listening core alone is never reported as verified internet access.
- Last successful ping and its timestamp survive restart and subscription refresh. Cards sort by ping; tapping a ping chip tests that server without reconnecting the VPN. TCP endpoint latency is not an authenticated tunnel test; UDP-only profiles are explicitly marked.
- Country/flag chips occupy a fixed row, independent of original profile names. Original configuration data is preserved.
- Server lists use selection cards with counts. Settings use bordered rows, fewer top-level categories and fewer appearance controls.
- Back from an empty/cancelled import returns to the chooser; successful imports open Servers. Home Back asks before leaving and keeps an active service running.
- Automatic subscription refresh defaults on and uses a persisted Android JobScheduler job plus on-open checks. Android controls background job timing.
- The foreground notification is ongoing, not auto-cancelled, and re-posted on dismissal while the service is active. Android still controls system notification permissions and visibility.
- Validation: 57 unit tests, 14 emulator regression checks, debug lint and signed release build. The release certificate matches build 203. Real ARM VPN connectivity requires an ARM device and working provider credentials; it was not asserted by the x86 emulator tests.

### Worker download follow-up

Workers Assets can ignore `Range` and return status 200 with a complete static part. The Android download handler now slices that stream explicitly while also accepting proper 206 responses. Both paths pass 37 download checks. This change is confined to the Android repository; standalone redeployment over the shared production site is disabled by the documented workflow.
