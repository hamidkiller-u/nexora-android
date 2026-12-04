# Nexora Android

نسخه بازسازی‌شده اندروید با سورس قابل ویرایش، رابط فارسی تیره و طلایی، و صفحه معرفی و دانلود فارسی/انگلیسی.

**وضعیت: پیش‌انتشار 2.0.0؛ آماده انتشار عمومی نیست.** رابط و تست‌های منطق قابل ساخت هستند. موتور ARM از APK ارائه‌شده بازیابی شده و اتصال واقعی روی گوشی ARM هنوز باید تأیید شود. موتور روی ترجمه ARM شبیه‌ساز x86 کرش می‌کند؛ برنامه اکنون این محیط را پیش از بارگذاری موتور تشخیص می‌دهد.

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
- HTTPS subscriptions with redirect restrictions, timeouts, a 4 MiB limit, usage/expiry headers, and preservation of existing servers on fetch failure.
- Clipboard, local text/JSON files, incoming share intents, QR import and QR/link export.
- Atomic local persistence, server search, favorites, rename/edit/delete, subscription management.
- TCP response testing and selecting the quickest observed response; clearly distinguished from VPN connectivity.
- Android foreground VPN service, stop notification, cancellation, core monitoring, IPv6 capture, per-app exclusions.
- DNS selection, direct domain routing, Iranian IP/.ir direct routes, optional advertisement domain blocking.
- Connected status requires HTTPS verification through the local SOCKS proxy, rather than only a running core.
- Quick Settings tile and Android’s own always-on/block-without-VPN settings.

## Website

`site/` is a responsive standalone Persian/English product and download page. Language is selectable and retained locally. `?lang=en` and `?lang=fa` are supported. It introduces Android and Windows in the hero, includes a direct Android download, a sign-in-required GitHub download alternative, and a disabled Windows placeholder; no Windows binary is bundled.

Prepare a deployable directory including the signed Android APK:

```powershell
./scripts/prepare-site.ps1 -ApkPath 'app/build/outputs/apk/release/app-release.apk' -Destination '../Nexora-Website'
```

Serve that directory on any static web host. The download works at `downloads/Nexora-Android-2.0.0-preview.apk`. Publishing this private repository does **not** publish the website. Private GitHub release assets require GitHub authentication. The display phone is an illustrative rendering, with clearly labeled sample data, rather than a claim about a live connection.

## Source ownership and native dependency

Application/UI/parser/service sources were reconstructed as a maintainable Android project; the supplied Windows backup was read as a feature reference and was not modified. The native `libgojni.so` binaries and geodata came from the user-provided APK. Their Go implementation was **not recovered as source**. See [native dependency notes](docs/NATIVE-CORE.md) before distribution or engine upgrades.

See [validation](docs/VALIDATION.md), [feature parity](docs/FEATURE-PARITY.md), and [signing](docs/SIGNING.md). No license is assigned to the user’s application code by this reconstruction.
