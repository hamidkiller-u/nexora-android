"""Patch Android presentation in a fresh shared-site snapshot; preserve Windows modules."""
import argparse,re,shutil
from pathlib import Path
p=argparse.ArgumentParser();p.add_argument('snapshot',type=Path);p.add_argument('output',type=Path);a=p.parse_args()
shutil.copytree(a.snapshot,a.output,dirs_exist_ok=True)
html=(a.snapshot/'index.html').read_text(encoding='utf-8');js=(a.snapshot/'app.js.txt').read_text(encoding='utf-8')
original=html
windows=re.findall(r'<section\b[^>]*\bid="windows".*?</section>|<article\b[^>]*class="platform windows-platform".*?</article>',html,re.S)
assert len(windows)==2,'Expected current Windows section and download card'
match=re.search(r'\s*<section class="teaser-section wrap section" id="teaser">.*?</section>',html,re.S);assert match
teaser=match.group().replace('ANDROID / 2.3','ANDROID / 2.3.1').replace('Nexora-2.3.0-build204-source.zip','Nexora-2.3.1-build205-source.zip')
html=html[:match.start()]+html[match.end():]
pos=re.search(r'<section\b[^>]*\bid="windows"',html).start();html=html[:pos]+teaser+'\n      '+html[pos:]
style='''<style id="android-teaser-layout">
#teaser{display:grid;grid-template-columns:minmax(0,1fr) 248px;align-items:center;gap:clamp(24px,5vw,72px);padding:clamp(24px,4vw,48px);margin-block:32px 72px;border:1px solid #a77b343d;border-radius:28px;background:linear-gradient(135deg,#201b13,#111113);scroll-margin-top:100px}
#teaser>div{max-width:580px}#teaser h2{font-size:clamp(27px,3vw,42px);line-height:1.5;margin-block:10px 16px}#teaser p{line-height:1.9;color:#bdb5a5;margin-bottom:24px}#teaser video{display:block;width:100%;max-width:248px;height:auto;aspect-ratio:9/16;object-fit:contain;justify-self:center;border:1px solid #b88e494d;border-radius:22px;background:#08090b;box-shadow:0 20px 60px #0005}
@media(max-width:640px){#teaser{grid-template-columns:minmax(0,1fr);gap:24px;margin-block:20px 48px}#teaser video{max-width:228px}#teaser>div{width:100%}}
</style>'''
html=html.replace('</head>',style+'\n</head>')
html=html.replace('نسخه آزمایشی ۲.۱ • اندروید ۷ و بالاتر • ARM','نسخهٔ ۲.۳.۱ • اندروید ۷ و بالاتر • ARM')
html=html.replace('<article class="platform android-platform">','<article class="platform android-platform" id="android-download">')
html=html.replace('data-i18n="preview">نسخه آزمایشی','data-i18n="androidRelease">نسخهٔ ۲.۳.۱')
html=html.replace('نسخه ۲.۳.۰ • اندروید','نسخه ۲.۳.۱ • اندروید')
html=html.replace('downloads/Nexora-Android-2.3.0.apk','downloads/Nexora-Android-2.3.1.apk')
html=html.replace('nexora-android/releases/tag/v2.1.0-preview','nexora-android/releases/latest')
html=html.replace('data-i18n="androidPreviewNote"','data-i18n="androidInstallNote"').replace('پیش‌انتشار؛ اتصال روی گوشی ARM نیاز به تست نهایی دارد.','یک فایل برای ARM64 و ARMv7؛ نصب با تأیید اندروید.')
js=js.replace('Preview 2.1 · Android 7+ · ARM','Version 2.3.1 · Android 7+ · ARM').replace('preview: "Preview release"','androidRelease: "Version 2.3.1"').replace('androidPreviewNote:', 'androidInstallNote:').replace('Prerelease; final connection testing on an ARM phone is still required.', 'One APK for ARM64 and ARMv7. Confirm installation with Android.').replace('Version 2.3.0 · Android','Version 2.3.1 · Android')
for block in windows:assert block in html,'Windows markup changed'
# Desktop translations are a separate override block; retain its exact bytes.
for block in re.findall(r'Object.assign\(translations.en,\s*\{.*?\}\);', (a.snapshot/'app.js.txt').read_text(encoding='utf-8'), re.S):assert block in js
(a.output/'index.html').write_text(html,encoding='utf-8');(a.output/'app.js.txt').write_text(js,encoding='utf-8')
print('Android-only presentation patch prepared; Windows blocks unchanged.')
