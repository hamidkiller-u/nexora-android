"use strict";
const translations = {
  en: {
    teaserTitle: "Meet Nexora",
    teaserBody: "A professional VPN client for Android. Your configurations and routes, under your control.",
    sourceDownload: "Download application source and GPL resources ↙",
    controlTitle: "More control. For different networks.",
    controlIntro: "Choose the right tools for each connection.",
    dpiText: "Optional TLS fragmentation for compatible Xray profiles. An option for restricted networks; results depend on the network and server.",
    dnsttText: "Bring a tunnel domain, public key and DNS resolver. Encrypted TCP tunneling requires a DNSTT server forwarding to SOCKS5. No general UDP relay.",
    splitTitle: "Your traffic. Your rules.",
    splitText: "Split tunneling for apps and domains, direct Iranian routes and your preferred DNS, applied to the selected engine.",
    freeTitle: "A free configuration source",
    freeText: "Import the community Free Nodes Radar feed from Add connection or subscription settings. Server quality and availability are not guaranteed.",
    freeLink: "Visit the source ↗",
    navFeatures: "Features",
    navHow: "Getting started",
    navDownload: "Download",
    eyebrow: "PROFESSIONAL VPN CLIENT / ANDROID",
    heroOne: "Your connection.",
    heroTwo: "Your way.",
    heroDescription:
      "A professional VPN client powered by Xray and sing-box. From Reality and TUIC to DNS tunneling, manage your configurations, routes and connections in one place. Windows is coming soon.",
    downloadAndroid: "Download for Android",
    windowsHero: "Windows · Coming soon",
    githubDownload: "Get it on GitHub (sign-in required)",
    releaseNote: "Preview 2.1 · Android 7+ · ARM",
    heroProof:
      "Your servers. Your choice.\nOne simple home for every connection.",
    tagControl: "Control in one tap",
    phoneMode: "VPN mode",
    phoneSub: "My subscription",
    phoneServers: "24 servers · Just now",
    phoneDays: "22 days left",
    phoneConnect: "Tap to connect",
    phonePrivate: "A private connection, one tap away",
    phoneActive: "Selected server",
    tagSimple: "Just you and your connection",
    tagSimpleSub: "Considered. Clear. Simple.",
    previewCaption: "Interface preview · Illustrative data",
    protocolLabel: "One home for your configurations",
    featureOverline: "SMALL DETAILS. A BETTER EXPERIENCE.",
    featureTitle: "Everything you need.\nRight where you expect it.",
    featureIntro:
      "From your first configuration to your next server. Make the everyday feel effortless.",
    f1Title: "Every connection, together",
    f1Body:
      "Keep subscriptions, individual links, and JSON configurations in one organized list. Rename, search, and star your favorite servers.",
    f2Title: "Import it your way",
    f2Body:
      "Start with a QR code, your clipboard, a file, or a subscription link. Share configurations with a link or QR code, too.",
    f3Title: "Choose with a little more clarity",
    f3Body:
      "Measure HTTPS response through the configuration itself. Compare latency, failed requests and download throughput separately, then choose a verified connection.",
    f4Title: "Decide what goes where",
    f4Body:
      "Choose direct routes for specific apps and domains, select your DNS, and optionally route Iranian destinations directly.",
    f5Title: "More control over privacy",
    f5Body:
      "Configurations stay on your device. Manage always-on VPN and blocking connections without VPN through Android’s own settings.",
    privacyLink: "A few things before you start ↙",
    howOverline: "START HERE",
    howTitle: "Three steps to your next connection.",
    s1Title: "Make yourself at home",
    s1Body:
      "Download the Android APK and allow your browser or file manager to install the application.",
    s2Title: "Bring your configuration",
    s2Body:
      "Get a valid subscription or configuration from your provider, then import it with your clipboard, a QR code, or a file.",
    s3Title: "Connect your way",
    s3Body:
      "Choose a server, tap the connection button, and approve Android’s VPN permission request.",
    downloadOverline: "READY FOR YOUR NEXT CONNECTION",
    downloadTitle: "Take Nexora with you.",
    downloadIntro: "Android for now. A Windows version is in the works.",
    preview: "Preview release",
    androidDetails:
      "Version 2.1.0 · Android 7 or newer\nARM64 & ARMv7 · APK package",
    directDownload: "Download APK directly",
    androidPreviewNote:
      "Prerelease; final connection testing on an ARM phone is still required.",
    comingSoon: "Coming soon",
    windowsDetails:
      "The same Nexora, on your desktop.\nThe Windows version is in development.",
    windowsPreparing: "In the works",
    windowsNote: "The download will appear here when the release is ready.",
    faqOverline: "BEFORE YOUR FIRST CONNECTION",
    faqTitle: "A few quick answers.",
    q1: "Does Nexora include VPN servers?",
    a1: "Nexora is a VPN client. Import your own configuration or the optional free community feed. Those servers are not operated by Nexora; availability and quality are not guaranteed.",
    q2: "Can I update my old installation directly?",
    a2: "This release uses a new signing key. If you have Nexora 1.0.1 installed, export your configurations first. You must remove the old version before installing this one.",
    q3: "What does the latency number actually measure?",
    a3: "Latency is the HTTPS response time through the connection. Download throughput is measured separately with a sample up to one MiB. This is a momentary estimate, not a permanent speed guarantee.",
    q4: "Are other platforms on the way?",
    a4: "The Android download is available on this page for now. A Windows version is being prepared and will be added here when it is ready.",
    syncTitle: "From phone to Windows.\nFrom Windows to phone.",
    syncBody:
      "Transfer subscriptions and configurations you select with a QR code, Nexora link or file, even when your devices use different networks.",
    syncNote:
      "Original subscription URLs stay intact. Offline receiving, preview before adding, and no change to your active connection. No cloud account required.",
    syncTag1: "Selective and bidirectional",
    syncTag2: "QR · Link · File",
    syncTag3: "Built for Nexora",
    footer: "Your connection. Your way.",
  },
};
const persian = {};
document.querySelectorAll("[data-i18n]").forEach((el) => {
  persian[el.dataset.i18n] = el.innerHTML;
});
function setLanguage(language) {
  const english = language === "en";
  document.documentElement.lang = english ? "en" : "fa";
  document.documentElement.dir = english ? "ltr" : "rtl";
  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.dataset.i18n;
    if (english) {
      const value = translations.en[key];
      if (value !== undefined) {
        el.replaceChildren();
        String(value)
          .split("\n")
          .forEach((line, i) => {
            if (i) el.append(document.createElement("br"));
            el.append(document.createTextNode(line));
          });
      }
    } else {
      el.innerHTML = persian[key];
    }
  });
  const button = document.getElementById("language");
  button.querySelector("span").textContent = english ? "فارسی" : "English";
  button.setAttribute(
    "aria-label",
    english ? "تغییر زبان به فارسی" : "Switch to English",
  );
  document.querySelector('meta[name="description"]').content = english
    ? "Nexora professional VPN client for Android: Xray, sing-box, Reality, TUIC and DNSTT. Windows is coming soon."
    : "Nexora، کلاینت حرفه‌ای VPN اندروید با Xray و sing-box، Reality، TUIC و DNSTT. ویندوز به‌زودی.";
  document.title = english
    ? "Nexora — Your connection. Your way."
    : "Nexora — اتصال، به سبک تو";
  try {
    localStorage.setItem("nexora-language", language);
  } catch (_) {}
}
document
  .getElementById("language")
  .addEventListener("click", () =>
    setLanguage(document.documentElement.lang === "fa" ? "en" : "fa"),
  );
const queryLanguage = new URLSearchParams(location.search).get("lang");
let savedLanguage = null;
try {
  savedLanguage = localStorage.getItem("nexora-language");
} catch (_) {}
setLanguage(
  queryLanguage === "en" || queryLanguage === "fa"
    ? queryLanguage
    : savedLanguage === "en"
      ? "en"
      : "fa",
);
document.getElementById("year").textContent = new Date().getFullYear();
