# Third-party source and notices

Nexora application code: GPL-3.0 (LICENSE). Dependencies retain their original notices.

- sing-box Android AAR: com.github.singbox-android:libbox:1.14.7 (JitPack), SHA256 to be recorded with final artifacts. Java wrapper source: native/libbox-wrapper, source commit 68db78c94f24664628cbb71b8ab2cc0ababfe31d; GPL-3.0. Upstream engine source: native/sing-box-source/sing-box-1.14.7. The prebuilt engine is not claimed to have been reproducibly built here; build metadata is in docs/libbox-buildinfo.txt.
- DNSTT: native/dnstt, CC0 upstream plus separately licensed Go dependencies preserved in vendor. Android executable built using Go 1.27.4, GOOS=linux, CGO_ENABLED=0, ARM64/ARMv7. A small Nexora parent-process lifecycle monitor is added.
- Rule sets: native/rules contains uncompressed sing-box rule source derived from the supplied geoip.dat/geosite.dat; scripts/export-rules.py reproduces assets using sing-box 1.14.7.
- Xray/go-tun2socks: binaries recovered from the user-provided APK. See NATIVE-CORE.md and native-provenance.json. Existing notices are preserved in docs/third-party. The original JNI wrapper source is unavailable; the application source publication does not solve that provenance limitation.
- ZXing 3.5.3: Apache-2.0, Maven dependency.

No signing secrets, API credentials, real user configurations or private server keys belong in this repository.
