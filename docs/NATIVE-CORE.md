# Native core provenance and maintenance boundary

Recovered input: `Nexora-1.0.1-universal-fixed.apk`, supplied by the user.

Recovered assets:

- `app/src/main/jniLibs/arm64-v8a/libgojni.so`
- `app/src/main/jniLibs/armeabi-v7a/libgojni.so`
- `app/src/main/assets/geoip.dat`
- `app/src/main/assets/geosite.dat`

The small `go.*` and `tunnel.Tunnel` JNI bridge classes were reconstructed from that binary. The JNI package names must remain `go` and `tunnel`; renaming them breaks native binding. The remainder of the application is newly editable Java Android code, with no generated Compose decompilation dependency.

Embedded Go module metadata identifies Xray core `github.com/xtls/xray-core v1.260327.0` and `github.com/eycorsican/go-tun2socks v1.16.11`, among other dependencies. This is metadata from the binary, not proof of a reproduced build. A complete extracted module list and SHA-256 hashes accompany this file in `native-provenance.json`.

**The native Go wrapper source is unavailable.** Native vulnerabilities, native crashes, and native engine upgrades cannot be fixed solely in these Java sources. For full engine independence, obtain the original wrapper repository or replace the dependency with a maintained engine built from reviewed source plus a maintained Android TUN bridge. Do not present the extracted native blobs as fully recovered source.

The provided binary has ARM variants only. In the available API 37 x86_64 emulator, native ARM translation produced SIGILL in `libndk_translation.so` while loading/running the engine. This does not establish success or failure on a physical ARM device. The application guards x86 environments so it reports an unsupported engine instead of attempting the known failing translation.

The service verifies HTTPS through the local SOCKS endpoint before reporting connected. This verifies the proxy path, and must be supplemented by a separate client app/browser check through Android’s TUN on a physical device. Test TCP/UDP DNS, IPv6 capture, cancellation, process death, and the Android block-without-VPN setting before public distribution.

Review and preserve upstream notices before distribution, including Xray (MPL-2.0), Go mobile runtime (BSD-style), go-tun2socks and its lwIP dependencies. ZXing is an external Maven dependency under Apache-2.0. The provenance manifest is not a substitute for a complete license/source compliance review of the recovered binary.
