# Nexora introduction teaser

26 seconds, 1080×1920, 24 fps, H.264/AAC MP4. Persian titles and the original dark/gold palette. The instrumental music was composed and synthesized for this project; it contains no third-party song recording. Nexora grants CC0 reuse of the original score. The brand artwork remains supplied project artwork.

Rebuild from the repository root (Node, Playwright/Chromium, Python/numpy and ffmpeg needed):

```
cd scripts/teaser && npm install && npx playwright install chromium
cd ../..
node scripts/teaser/render.cjs
python scripts/teaser/compose.py
python scripts/teaser/encode.py
```

The result is `outputs/Nexora-intro.mp4`. Frames/audio are intermediate files under work/teaser. The teaser describes supported controls, labels Windows as coming soon and does not show a fabricated successful VPN connection.
