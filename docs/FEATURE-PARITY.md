# Feature review against the supplied Windows backup

The backup at `D:\backup project\Nexora` is a C#/WPF application, with decompiler-style generated names in some files. It is a reference, not an Android project. Its files were not modified.

| Area | Android reconstruction |
|---|---|
| Subscriptions, configuration imports, search and groups | Implemented; subscription network paths require provider testing |
| VLESS, VMess, Trojan, Shadowsocks | Parsing/configuration regression tests pass; ARM connection testing pending |
| Hysteria 2 | Link/configuration support; ARM connection testing pending |
| Reality, WS, gRPC, XHTTP | Configuration generation tested; protocol-specific device testing pending |
| Server selection | HTTPS proxy measurements and explicit best-server action; throughput optional, up to three speed candidates |
| Traffic and connection time | Native traffic counters and service elapsed time; real traffic readings pending device verification |
| Per-application bypass | Android launcher apps, using VpnService exclusions |
| Domain and Iran direct routes | Android Xray routing; not Windows firewall/DNS manipulation |
| Ads filter | Optional geosite advertisement blocking; not a promise to remove in-stream YouTube ads |
| Kill switch | Link to Android always-on VPN and block-without-VPN controls; Windows firewall code not reused |
| Windows TUN/system proxy controls | Replaced with Android VpnService; LAN proxy sharing not exposed |
| QR | Dedicated scan frame; Transfer v1 send/receive, offline imports, QR image/files; physical round trip pending |
| Appearance | Original dark/gold default retained; ten optional palettes, light/dark/system, custom accent/shape/spacing/preset |
| App traffic history and graphs | Not ported |
| Boot autoconnection | Not implemented; Android always-on may be configured by the user |
| Automatic APK updater | HTTPS update/minimum-version policy; browser download, Android-controlled installation |
| Windows binary | Not included; website labels it as coming soon |

This is an initial maintainable Android release, not a claim of complete Windows feature parity.
