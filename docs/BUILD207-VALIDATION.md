> Historical record for the build described below. For current development and release information, see [DEVELOPMENT.md](DEVELOPMENT.md) and [revision216-fa.md](revision216-fa.md).

# Android 2.4.1 / build 207

## Best server and ping

- Best-server search first runs a concurrent endpoint ping batch, then attempts native profiles in ascending successful latency order. It verifies internet through each configuration and moves to the next candidate after failure. UDP-only profiles are tried after measured TCP profiles; a fake TCP ping is never reported for them.
- A timed-out candidate advances to the next candidate without invalidating the whole search generation. The independent overall deadline still ends the complete search.
- Rankings use this batch's results. A saved low ping cannot make a newly failed or untested endpoint win. The sequential per-profile quality/speed test is removed from this path.
- Up to 64 socket workers share bounded DNS lookups. DNS waits and TCP connection attempts each have a 1.2-second limit. Cancellation closes sockets and prevents late workers from publishing into a later test.
- Connection attempts have a 25-second watchdog and a 90-second overall attempt budget. The service reports progress and ends with success or an explicit failure rather than leaving the interface spinning.
- Home ping tests the whole list; list ping respects list/search/favourite filters. A single chip tests one profile. The progress box stays visible as a completed summary, and the list shows all success/timeout/UDP results.

## Titles and cards

- Translation acts on the actual title and is optional in General settings. It retains flags, numbers and provider identifiers, translates recognized countries/common labels, and removes decorative symbols. Turning it off restores the complete original title. Raw links and exports remain unchanged.
- Country badges below the title are removed. Cards show title, protocol, compact ping, favourite/edit/options controls, and a green connected state. They follow the Android theme while using the supplied Windows screenshots as a layout reference.
- The obsolete speed/stability criterion and three-attempt setting descriptions are removed.

## Updates

- Release APK: 88,515,903 bytes; SHA-256 `b1194d0fa8bccdaf20bff69b6611d0c67007962b3034d9f3732b786578a5c17f`.
- Exact build206 to build207 patch: 412,671 bytes, approximately 403 KiB and 99.5% smaller than the complete APK.
- Release signing certificate SHA-256 matches builds203–206: `72c98023fb62b4a7e94588d0964f4188cfe4156d2485b0fe7f697babf79d37b8`.
- Policy includes the exact206 patch, its hash/size/base hash, release hash, and minimum build207. Build206 already understands this format and downloads the patch for the original signed206 installation. Earlier clients that do not implement delta updates require one complete APK upgrade.
- Build207 recovers a verified cached APK after restart or deferred installation. Retrying installation downloads zero bytes. Invalid/missing deltas cannot silently trigger a complete APK download; the user must explicitly choose that fallback. The required update dialog is deduplicated and the policy is cached across app restarts.
- Android package/version/signing verification and the system installer still apply. No unsigned code hot-swaps or silent installs are used.

## Validation and limits

- 76 JVM tests, signed release build and Android lint pass. Tests cover ranking, stale/failed pings, concurrency, cancellation, translation, import/storage and corrupt delta packages.
- Emulator regression: 42 checks across large imports, Persian/English settings and widget states; 14 targeted checks for translated cards, full-list ping, visible/completed progress, timeout display, required updates and explicit full-download consent.
- An isolated Android emulator installed the actual signed build206. The Android patch reader reconstructed the exact signed207 APK from that installation, PackageManager accepted its package/version/original certificate, deferred-install recovery found the verified cache, a repeated installation request downloaded zero bytes, and corrupt cached bytes were rejected.
- 72 download Worker checks cover APK/source/delta routing, previous206 assets, ranges, static backends that ignore Range, HEAD, ETag and invalid ranges.
- Real ARM TUN/proxy traffic and live provider best-server failover are not verified in this environment. The x86 emulator explicitly rejects the ARM engine and the best-server service exits with the architecture error. Synthetic connected-card screenshots demonstrate presentation only.
- The Play Protect message described by the user asks to scan a sideloaded app. Matching valid signatures do not suppress Google's scan prompt; no Play review or removal of that prompt is claimed.
- Production changes are limited to Android. Windows application code, site modules, download metadata, markup and translations are preserved and checked against the current production snapshot before publishing.
