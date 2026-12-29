"""Makes site/assets from the app's own renders. Run from the repository root:

    python site/tools/make-assets.py <folder with node_modules>

The folder needs: npm i three@0.128.0 @phosphor-icons/core @fontsource-variable/google-sans-flex
The screenshots come from the render tests (./gradlew :app:testGithubDebugUnitTest). Needs pillow, fonttools, brotli.
"""
import shutil, sys
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "site/assets"
NPM = Path(sys.argv[1]) / "node_modules"
HOME, SCREENS = ROOT / "app/build/home-renders", ROOT / "app/build/screens"

SHOTS = {
    "home": HOME / "model-buds_2_pro-light.png", "equalizer": SCREENS / "eq.png", "rules": SCREENS / "rules.png",
    "gestures": SCREENS / "gest-hit-dark.png", "wear": SCREENS / "wear.png", "find": SCREENS / "find-2.png",
    "hearing": SCREENS / "hearing-3.png", "settings": SCREENS / "settings.png", "soundcore": HOME / "model-soundcore_liberty_4_nc-dark.png", "filters": SCREENS / "moves.png",
}
for name, file in SHOTS.items():
    im = Image.open(file).convert("RGB")
    im = im.crop((0, 0, im.width, min(im.height, 1830)))
    im.resize((640, round(im.height * 640 / im.width)), Image.LANCZOS).save(OUT / f"screens/{name}.webp", quality=84, method=6)

pair = Image.open(ROOT / "tools/icon/earbuds.png").convert("RGBA")
pair.save(OUT / "pair.webp", quality=88, method=6)
flat = Image.open(ROOT / "app/src/main/res/drawable-nodpi/icon_flat.webp").convert("RGBA").crop((120, 120, 600, 600))
flat.resize((192, 192), Image.LANCZOS).save(OUT / "icon-flat.webp", quality=90, method=6)
real = Image.open(ROOT / "app/src/main/res/drawable-nodpi/icon_earbuds.webp").convert("RGBA").crop((120, 120, 600, 600))
real.resize((192, 192), Image.LANCZOS).save(OUT / "icon-3d.webp", quality=90, method=6)
icon = Image.open(ROOT / "icon.png").convert("RGBA")
icon.resize((64, 64), Image.LANCZOS).save(OUT / "favicon.png")
Image.open(ROOT / "fastlane/metadata/android/en-US/images/icon.png").resize((180, 180), Image.LANCZOS).save(OUT / "apple-touch-icon.png")

shutil.copy(NPM / "three/build/three.min.js", OUT / "vendor/three.min.js")
shutil.copy(NPM / "three/LICENSE", OUT / "vendor/three-LICENSE.txt")
for icon in ["play-fill", "pause-fill", "skip-forward-fill", "github-logo-fill", "arrow-right-bold", "music-notes-fill", "microphone-fill", "waveform-bold",
             "ear-fill", "ear-slash-fill", "prohibit-bold", "hand-tap-fill", "caret-down-bold", "chat-text-fill"]:
    shutil.copy(NPM / f"@phosphor-icons/core/assets/{icon.rsplit('-', 1)[1]}/{icon}.svg", OUT / f"icons/{icon}.svg")
shutil.copy(NPM / "@phosphor-icons/core/LICENSE", OUT / "icons/LICENSE.txt")

from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
from fontTools import subset
base = NPM / "@fontsource-variable/google-sans-flex"
font = TTFont(base / "files/google-sans-flex-latin-full-normal.woff2")
print({a.axisTag: (a.minValue, a.defaultValue, a.maxValue) for a in font["fvar"].axes})
options = subset.Options(); options.layout_features = ["kern", "liga", "calt", "tnum", "ccmp", "mark"]
s = subset.Subsetter(options); s.populate(unicodes=[*range(0x20, 0x7F), 0xA0, 0xA9, 0xB0, 0xD7, 0x2019, 0x201C, 0x201D, 0x2026, 0xFC, 0xFC, 0xF6]); s.subset(font)
keep = {"wght": (400, 800), "ROND": (0, 100)}
font = instancer.instantiateVariableFont(font, {a.axisTag: keep.get(a.axisTag, a.defaultValue) if a.axisTag != "opsz" else 24 for a in font["fvar"].axes})
font.flavor = "woff2"; font.save(OUT / "fonts/google-sans-flex.woff2")
shutil.copy(base / "LICENSE", OUT / "fonts/OFL.txt")

# The widgets as the app shows them in the widget picker, the notification, the 3D models' code (shared with the app's sprite tool; Vercel only sees this folder), and the link preview.
shutil.copy(ROOT / "app/src/main/res/drawable-nodpi/widget_preview.webp", OUT / "screens/widget.webp")
# The notification comes without the margin Android puts around it. Closed and open share one width, so the page can grow one into the other.
for name, file in {"note": "note", "note-slim": "note-slim", "note-dark": "note-dark", "note-slim-dark": "note-slim-dark"}.items():
    im = Image.open(SCREENS / f"{file}.png").convert("RGB")
    card = Image.new("RGB", (im.width + 48, im.height + 40), im.getpixel((im.width // 2, 2))); card.paste(im, (24, 20))
    card.save(OUT / f"screens/{name}.webp", quality=90, method=6)
shutil.copy(ROOT / "tools/render-buds/models.js", ROOT / "site/models.js")
if not (OUT / "og.png").exists():
    card = Image.new("RGB", (1200, 630), "#006972"); art = Image.open(ROOT / "app/src/main/res/drawable-nodpi/icon_earbuds.webp").convert("RGBA").resize((1000, 1000), Image.LANCZOS)
    card.paste(art, (100, -185), art); card.save(OUT / "og.png", optimize=True)
