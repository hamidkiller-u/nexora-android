<div dir="rtl">

# نکسورا برای اندروید

کانفیگ‌ها، اشتراک‌ها و اتصال‌هایت در یک برنامه؛ با رابط فارسی و انگلیسی، تم‌های دلخواه و موتورهای داخلی. **نسخهٔ ۲٫۵٫۳ — بیلد ۲۱۳** برای اندروید ۷ و بالاتر، ARM64 و ARMv7.

[دانلود از سایت](https://hamidgogoli.ir/#android-download) · [دانلود APK از گیت‌هاب](https://github.com/hamidkiller-u/nexora-android/releases/download/v2.5.3-build213/Nexora-Android-2.5.3.apk) · [تماشای قابلیت‌های واقعی](https://hamidgogoli.ir/#teaser) · [English](#english)

![صفحه‌های واقعی نکسورا با داده‌های نمایشی](docs/assets/android-interface-build213.jpg)

## قابلیت‌ها

- **ورود کانفیگ و اشتراک:** لینک، کلیپ‌بورد، QR و فایل؛ سند WireGuard و OpenVPN، لینک چندپروتکلی و فرمت‌های پشتیبانی‌شدهٔ Xray و sing-box. پیش‌نمایش و تأیید قبل از افزودن، همراه با حفظ اطلاعات قبلی.
- **مدیریت سرورها:** گروه‌بندی، جستجو، علاقه‌مندی‌ها، پرچم کشور و ترجمهٔ قابل‌خاموش‌کردن نام‌ها. انتخاب سرور، اتصال جاری را قطع نمی‌کند.
- **پینگ و انتخاب سرور:** تست تکی یا گروهی از مسیر کانفیگ و تلاش برای اتصال به سرورهای پاسخ‌گو بر اساس نتیجه؛ کیفیت به شبکه و سرور وابسته است.
- **ویرایش کامل کانفیگ:** آدرس، پورت، شناسه، رمز و تنظیمات اتصال. ویرایش اتصال را قطع نمی‌کند؛ تغییرات در اتصال بعدی اعمال می‌شوند.
- **اتصال و موتورهای داخلی:** WireGuard، OpenVPN، SSH، TUIC و AnyTLS از موتور داخلی sing-box؛ VLESS، VMess، Shadowsocks، Trojan، Reality و Hysteria2 از Xray؛ موتور DNSTT نیز همراه برنامه است. نصب کلاینت جداگانه لازم نیست؛ تنظیمات و سرور سازگار لازم است.
- **انتخاب برنامه‌ها و DNS:** خارج‌کردن برنامه‌های انتخابی از VPN، DNS دلخواه، دامنه‌های مستقیم و تنظیمات مسیریابی. حالت فقط پروکسی برای استفاده از پورت‌های محلی نیز وجود دارد.
- **QR Sync:** انتقال انتخابی کانفیگ، گروه یا لینک اصلی اشتراک با QR، لینک و فایل میان نسخه‌های سازگار؛ بدون نیاز به شبکهٔ مشترک.
- **اطلاعات اشتراک:** نمایش مصرف، حجم کل و انقضا در صورت ارسال ارائه‌دهنده؛ حفظ داده‌های ذخیره‌شده هنگام خطای دریافت.
- **ویجت و اعلان اتصال:** اتصال و قطع از صفحهٔ اصلی گوشی یا اعلان، آمار ترافیک و وضعیت اتصال.
- **ظاهر و زبان:** ۱۱ تم، حالت روشن، تیره و سیستم، تنظیم رنگ و چیدمان سرورها، فارسی و انگلیسی.
- **آپدیت داخل برنامه:** تأیید SHA-256، امضای بسته و بسته‌های تغییرات برای نسخه‌های سازگار؛ در صورت ناسازگاری، فایل کامل دریافت می‌شود. نصب همچنان به تأیید اندروید نیاز دارد.

## دانلود و شروع

| گوشی | فایل |
|---|---|
| Android 7+، ARM64 یا ARMv7 | [APK کامل ۲٫۵٫۳](https://github.com/hamidkiller-u/nexora-android/releases/download/v2.5.3-build213/Nexora-Android-2.5.3.apk) |

۱. APK را نصب کن. ۲. کانفیگ یا ساب معتبر خودت را وارد کن. ۳. سرور را انتخاب کن، اتصال را بزن و مجوز VPN اندروید را تأیید کن.

نکسورا کلاینت است؛ کیفیت یا دسترسی سرورهای ارائه‌دهنده را تضمین نمی‌کند. برای نصب دستی فقط APK لازم است. ARM64 و ARMv7 هر دو در همین فایل هستند.

## تغییرات این نسخه

ورود درست پروکسی HTTPS، جداسازی لینک‌های فایل چندپروتکلی، نام جایگزین SSH و WireGuard، ورود سند WireGuard با حروف کوچک و JSON دارای endpoints، DNS روی TCP برای پروتکل‌های فقط TCP، اصلاح قطع‌و‌وصل سرویس و ویجت، اطلاعات اشتراک، ترجمهٔ کشورها و پیام‌های خطا، و هماهنگی دیالوگ‌ها با تم.

[تغییرات کامل](CHANGELOG.md) · [وضعیت پروتکل‌ها](docs/PROTOCOLS.md) · [گزارش بررسی](docs/revision213-fa.md) · [گزارش مشکل](https://github.com/hamidkiller-u/nexora-android/issues/new)

## حدود تست

۱۰۵ تست واحد، ۲۲۶ بررسی رابط، ۵۷ بررسی ساب و فایل و ۱۱۶ بررسی TUN روی شبیه‌ساز موفق‌اند. کانفیگ تولیدشده برای VLESS، VMess، Shadowsocks، Trojan، Reality و Hysteria2 در Xray ویندوز داده عبور داده است؛ اجرای موتور Xray داخل اندروید روی ARM و روی گوشی واقعی هنوز تأیید نشده. SOCKS4 فقط در ورود بررسی شده است. این وضعیت به معنی تأیید همهٔ کانفیگ‌ها و ترنسپورت‌ها نیست.

## تیزر قابلیت‌ها

[![نمای واقعی نکسورا، داده‌های نمایشی](docs/assets/android-teaser-poster.jpg)](https://hamidgogoli.ir/#teaser)

تیزر از تصویرهای واقعی رابط اندروید با کانفیگ‌های نمایشی ساخته شده؛ اتصال، سرعت یا پینگ ساختگی در آن نمایش داده نمی‌شود.

</div>

---

<a id="english"></a>
<div dir="ltr">

# Nexora for Android

Manage configurations, subscriptions and connections with **2.5.3 / build213**, for Android 7+, ARM64 and ARMv7. Persian and English interfaces, built-in engines and eleven themes.

[Download APK](https://github.com/hamidkiller-u/nexora-android/releases/download/v2.5.3-build213/Nexora-Android-2.5.3.apk) · [Website](https://hamidgogoli.ir/?lang=en#android-download) · [Watch real features](https://hamidgogoli.ir/?lang=en#teaser)

## Features

- Import links, subscriptions, clipboard text, QR and files, including WireGuard/OpenVPN documents and supported Xray/sing-box formats. Preview and confirm imports; retain existing profiles.
- Organise groups, search, favourites and country labels. Selecting a saved server does not interrupt the current connection.
- Run individual or batch latency checks through the profile; try reachable servers according to results.
- Edit credentials, address, port and transport settings while connected. Changes apply on the next connection.
- Built-in sing-box for WireGuard, OpenVPN, SSH, TUIC and AnyTLS; Xray for VLESS, VMess, Shadowsocks, Trojan, Reality and Hysteria2; bundled DNSTT. Compatible server configuration is required.
- Exclude selected apps from VPN, configure DNS and direct routes, or use local ports in proxy-only mode.
- Transfer selected profiles, groups or original subscription URLs with QR Sync, links and files between compatible clients, across different networks.
- Show provider quota and expiry when available. Failed refreshes retain saved data.
- Connect/disconnect using the widget or notification; view traffic counters and connection status.
- Eleven themes, light/dark/system appearance, colour and layout choices, Persian and English.
- In-app updates verify hashes and signing certificates; compatible builds can use exact changes packages. Android installation confirmation may be required.

## Release changes and validation

HTTPS proxy classification, mixed file splitting, SSH/WireGuard fallback names, lower-case WireGuard documents, endpoint-only sing-box JSON, TCP DNS for TCP-only protocols, reconnect lifecycle, subscription metadata, translated country names and theme-aware dialogs have been improved.

105 unit tests, 226 UI checks, 57 file/subscription checks and 116 Android TUN checks passed. App-generated VLESS, VMess, Shadowsocks, Trojan, Reality and Hysteria2 configurations transferred real data through Windows Xray. **Android ARM Xray and a physical phone remain unverified.** SOCKS4 has import coverage only. Local controlled-server results do not cover every provider or transport.

The teaser uses actual Android interface captures with labelled demo configurations. It shows no fabricated connection, latency or speed results.

[Protocol status](docs/PROTOCOLS.md) · [Changelog](CHANGELOG.md) · [Source](https://github.com/hamidkiller-u/nexora-android/archive/refs/tags/v2.5.3-build213.zip)

</div>
