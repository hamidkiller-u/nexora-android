# وضعیت پروتکل‌ها — build213

Import and execution are separate checks. The tests below use controlled local peers.

| Protocol | File / subscription | Real traffic verification |
|---|---|---|
| VLESS | Passed, including TLS / Reality | Windows Xray, plain/TLS and Reality Vision; 128 KiB each |
| VMess | Passed, including TLS | Windows Xray, plain and TLS; 128 KiB each |
| Shadowsocks | Passed | Windows Xray AES-128-GCM; 128 KiB |
| Trojan | Passed | Windows Xray TLS with verification enabled; 128 KiB |
| Hysteria2 | Passed | App-generated Xray config on Windows; Android TUN only via explicit sing-box test JSON |
| TUIC / AnyTLS / Hysteria | Passed | Android TUN, TLS verification, counters, notification and widget reconnect |
| WireGuard / OpenVPN | Native files and URL subscriptions passed | Android TUN, 128 KiB payload, notification/widget reconnect |
| SSH | Passed | Android TUN, real payload and reconnect passed after TCP DNS fix |
| HTTP / HTTPS / SOCKS5 | Passed | Android TUN, real payload and reconnect |
| DNSTT | Parser/file tests passed | Bundled x86 Android DNS tunnel, encrypted payload and clean shutdown |
| SOCKS4 | Import checks passed | Real traffic remains unverified |

Xray inside Android on ARM and physical phone execution remain unverified. The x86 emulator does not run the bundled ARM Xray engine. TLS tests use explicit trust for the fixture certificate; verification is not disabled in product code. Other transports, plugins, provider-specific documents and all possible server options are not implied by these results.

[گزارش فارسی و جزئیات](revision213-fa.md)
