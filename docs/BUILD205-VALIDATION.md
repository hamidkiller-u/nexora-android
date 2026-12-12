> Historical record for the build described below. For current development and release information, see [DEVELOPMENT.md](DEVELOPMENT.md) and [revision216-fa.md](revision216-fa.md).

# Android 2.3.1 / build 205 validation

- Signed release, debug build, unit tests and lint completed locally.
- Both languages: settings, connection, routing, DNS, ports, subscriptions, appearance, personalization, updates, management and disconnect confirmation checked on an isolated x86 emulator.
- Regression runner passed with font scales 1.0 and 1.3. Text-height checks and screenshot review completed.
- Restored profile label translations and functional appearance controls. Original names and exported links remain intact.
- Best-server commands from a simulated connected state reach the service. Engine lease is released on unsupported architecture. This does not prove native reconnection.
- Actual ARM VPN / proxy internet connectivity and live server switching were **not tested**. ARM engines cannot execute on this x86 emulator.
- Signing certificate SHA-256: `72c98023fb62b4a7e94588d0964f4188cfe4156d2485b0fe7f697babf79d37b8` (same as builds 203 and 204).
- APK SHA-256: `c41cc3b9fed7822fb33663beea943b524698721397fbef0ad04fbd2184180a8c`.

## Website publication

The shared `nexora` Worker includes Windows. Never deploy the standalone Android website over it. Release assets use the separate `nexora-android-downloads` Worker. Shared-site changes must start from a fresh production bundle, retain assets, preserve Windows modules and markup, and check for concurrent deployment. The old `scripts/update-android-site.py` is a historical, version-specific helper; do not run it for current releases.
