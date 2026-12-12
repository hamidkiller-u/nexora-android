> Historical record for the build described below. For current development and release information, see [DEVELOPMENT.md](DEVELOPMENT.md) and [revision216-fa.md](revision216-fa.md).

# Android2.4.2 / build208 publication

Publication authorized by the user after local review on2026-12-06. The exact tested APK is reused without rebuilding: 88,528,643 bytes, SHA256 `80193db2a7d89ebaef8aca7b47e1c399fd0e1863dbc6c492f855504f362fd259`. Signing matches203–207.

82 JVM tests, signed release/lint and15 synthetic Android UI checks passed. Recycled list, retained provider names and right-side flags, structured draft editing without disconnecting, preserved selection/group/list position, and both connection modes using VPN are included. Saves apply on next connection.

The207-to208 delta is425,244 bytes. The206-to208 delta is425,243 bytes. Each uses the exact signed installed APK as base and reconstructs the exact signed208 APK. Previous206 and207 versioned downloads remain immutable. Minimum supported public build remains207; this release does not force an existing207 installation to update.

Limits remain explicit: live ARM proxy/TUN traffic is unverified. Android37 accepted a debug self-update session requesting USER_ACTION_NOT_REQUIRED but Play Protect requested a scan. The unpublished debug fixture was declined, confirming callback status3, preservation of installed208 and preservation of the cached APK. Unattended install success and automatic relaunch are not verified. Android may require confirmation or scanning. The self-update implementation added in208 applies to later updates; an installed207 client still uses its previous installer flow.

The earlier BUILD208-LOCAL document records the initial local validation phase. Publication metadata is prepared separately and activated only after download routes are verified. The current production Windows site and metadata are preserved.
