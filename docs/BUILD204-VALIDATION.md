> Historical record for the build described below. For current development and release information, see [DEVELOPMENT.md](DEVELOPMENT.md) and [revision216-fa.md](revision216-fa.md).

# Build 204 validation

- 57 JVM tests passed (including proxy fallback, persisted ping and failed ping retention).
- 14 Android emulator regression checks passed: import navigation, saved ping, removed sort control, separate country chip, mode selector, nested Back, exit dialog, automatic background job and subscription refresh preservation.
- Debug lint and signed release build passed.
- Release certificate SHA256: 72c98023fb62b4a7e94588d0964f4188cfe4156d2485b0fe7f697babf79d37b8 (matches build 203).
- Emulator architecture: x86_64. It does not validate the ARM native VPN data path. No working user server credentials or physical ARM device were available in this session.
- Notification dismissal policy and background job execution remain controlled by the Android OS.
- Production Windows download card was preserved byte-for-byte. No Windows repository or separate Windows worker was modified.

Android Worker follow-up: 37 range/HEAD/full-file tests cover Assets responses that honor or ignore Range. A complete production APK download is verified against the signed local artifact after deployment.
