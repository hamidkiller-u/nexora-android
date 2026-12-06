<div align="center">

[**فارسی**](README_fa.md) · **English**

<img src="docs/assets/android-banner.png" alt="Nexora — Your configurations. Your connection." width="900" />

# Nexora for Android

Your configurations. Your servers. Your connection.

[![Android](https://img.shields.io/badge/Android-7%2B-3DDC84?style=flat-square)](https://nexora.hamidgogoli.ir/#android-download)
[![Release](https://img.shields.io/badge/Release-2.4.1-d7a94d?style=flat-square)](https://github.com/hamidkiller-u/nexora-android/releases/latest)
[![Build](https://github.com/hamidkiller-u/nexora-android/actions/workflows/android.yml/badge.svg)](https://github.com/hamidkiller-u/nexora-android/actions/workflows/android.yml)

[**Download**](#download) · [**Features**](#features) · [**Watch the teaser**](https://nexora.hamidgogoli.ir/?lang=en#teaser) · [**Website**](https://nexora.hamidgogoli.ir/?lang=en)

</div>

Nexora brings configurations, subscriptions and connections together on Android. Choose a server, make the interface yours, and connect through **whole-device TUN / VPN** or a **local SOCKS5 / HTTP proxy**. Available in **English and Persian**, for **ARM64 and ARMv7 phones**.

<div align="center">
<img src="docs/assets/android-interface.jpg" alt="Actual Nexora Android home, server list and theme screens with sample profiles" width="900" />
</div>

## Download

**Version 2.4.1 · Build 207 · Android 7 or newer**

| Your Android device | Package |
| :--- | :--- |
| **ARM64 or ARMv7** | [**Download Android APK**](https://nexora.hamidgogoli.ir/downloads/Nexora-Android-2.4.1.apk) |

The same APK includes both supported ARM architectures. Open the file and confirm installation with Android's package installer.

[All releases](https://github.com/hamidkiller-u/nexora-android/releases) · [Download from the website](https://nexora.hamidgogoli.ir/?lang=en#android-download)

## New in 2.4.1

- Batch endpoint ping runs concurrently and shows progress and a persistent completion summary. All results appear in the server list, including timeouts.
- Best-server selection pings first, tries the lowest latency first, verifies internet through the configuration and advances after failures. Attempts and the search have deadlines and cancellation.
- Translate the actual server title with an on/off setting, keeping flags, numbers and provider names. Separate country badges are removed.
- Build 206 to 207 has an exact signed-APK delta. Verified downloads survive app restarts and cancelled installs. From build 207, a full download needs explicit consent when no compatible delta is usable.

## Features

- **Configurations in one place.** Import subscription URLs, individual links and supported Xray JSON configurations. Choose a server list, search, rename and keep favourites close. Subscriptions refresh automatically.
- **QR, link or file transfer.** Move selected configurations or subscriptions between compatible Nexora clients. Preview incoming items before adding them; no shared network or cloud account is needed.
- **Choose by ping.** Keep the last measured ping, see servers ordered by latency, and tap a server's ping chip to test it individually. Country names and common plan labels translate directly in each title; the original title is available with translation off.
- **Your connection mode.** Use TUN / VPN for device traffic, or a local SOCKS5 / HTTP proxy for apps configured to use it.
- **Decide what goes where.** Exclude selected apps or domains from the VPN, choose DNS settings, and optionally route Iranian destinations directly. Domain filters for advertising and adult content are available.
- **Make it yours.** Multiple themes, accent colours, four server layouts, and Persian and English interfaces.
- **Multiple protocols.** VLESS / Reality, VMess, Trojan, Shadowsocks, Hysteria 2, TUIC and DNSTT. OpenVPN, WireGuard and SSH profiles can be imported and handed to a compatible external client; their engines are not bundled.
- **Checked updates.** Delta packages reconstruct the exact signed APK with a full-download fallback. Android packages are checked for package identity, version and signing certificate before opening the system installer.

## Watch Nexora in action

[![Watch the 30-second Nexora Android teaser](docs/assets/android-teaser-poster.jpg)](https://nexora.hamidgogoli.ir/?lang=en#teaser)

**[Watch on the website →](https://nexora.hamidgogoli.ir/?lang=en#teaser)**

## Get started

1. Download the APK and confirm installation on your Android phone.
2. Import a valid configuration or subscription link from your provider.
3. Select a server, press **Connect**, and approve Android's VPN request when using TUN mode.

To transfer configurations, open **QR Sync**, select the items, then create a QR code, copy a link or save a file. Receive them with a compatible Nexora client and confirm the import.

## A few quick answers

<details>
<summary><b>Does Nexora include a VPN subscription?</b></summary>

Nexora is a client. Bring a valid configuration or subscription from your provider. Availability depends on that provider and your network.

</details>

<details>
<summary><b>What is the difference between TUN and proxy mode?</b></summary>

TUN uses Android's VPN interface for device traffic, subject to your routing rules. Local proxy mode only serves apps explicitly configured to use the SOCKS5 or HTTP proxy.

</details>

<details>
<summary><b>What does the ping number measure?</b></summary>

Quick ping measures TCP endpoint latency without reconnecting your VPN. It is separate from HTTPS quality tests through the connection. UDP-only profiles are not assigned a fabricated TCP latency.

</details>

<details>
<summary><b>Can I transfer configurations between devices?</b></summary>

Yes, with a Nexora client that supports the same transfer format. QR codes, links and files carry selected configurations or subscriptions; this is a transfer, not continuous cloud synchronisation.

</details>

<details>
<summary><b>Can I update an older installation?</b></summary>

Build 207 uses the same signing certificate as builds 203–205. The original 1.0.1 used another key; configurations must be exported before replacing that older installation.

</details>

## Feedback

Found a problem? [Open an issue](https://github.com/hamidkiller-u/nexora-android/issues/new) with your Android version, Nexora version and steps to reproduce it.

<details>
<summary><b>For developers: build, validation and third-party components</b></summary>

- [Build and native component details](docs/DEVELOPMENT.md)
- [Build 207 validation and test coverage](docs/BUILD207-VALIDATION.md)
- [Native engine notes](docs/NATIVE-CORE.md)
- [QR Sync format and Android handoff](docs/QR-SYNC-ANDROID-fa.md)
- [GPL-3.0 licence](LICENSE)

The x86 emulator checks cover UI and application logic; the ARM native VPN path needs separate device validation. Application sources and bundled native components have the provenance documented above. Third-party components retain their original licences.

</details>
