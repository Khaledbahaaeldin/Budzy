"""Draws the README pictures in docs/images from the app's own artwork and test screenshots.

Run the unit tests first (they draw app/build/screens and app/build/home-renders), then: python tools/readme/make-images.py
Add --still to skip the moving banner, the slow part.
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
ART, OUT = ROOT / "app/src/main/res/drawable-nodpi", ROOT / "docs/images"
DARK, CARD, TEAL, AQUA, PALE = (9, 22, 24), (16, 40, 43), (0, 104, 113), (143, 243, 255), (226, 240, 242)


def font(size, weight=400, width=100):
    f = ImageFont.truetype(str(ROOT / "app/src/main/res/font/roboto_flex.ttf"), size)
    axes = f.get_variation_axes()
    want = {"weight": weight, "width": width, "optical size": min(144, size)}
    names = [(a["name"].decode() if isinstance(a["name"], bytes) else a["name"]).lower() for a in axes]
    f.set_variation_by_axes([want.get(n, a["default"]) for n, a in zip(names, axes)])
    return f


def rounded(image, radius):
    big = Image.new("L", (image.width * 2, image.height * 2))
    ImageDraw.Draw(big).rounded_rectangle((0, 0, big.width - 1, big.height - 1), radius * 2, fill=255)
    out = image.convert("RGBA")
    out.putalpha(big.resize(image.size, Image.LANCZOS))
    return out


def frame(name, side, i):
    sheet = Image.open(ART / f"bud_{name}_{side}.webp").convert("RGBA")
    w = sheet.width // 5
    return sheet.crop((i % 5 * w, i // 5 * w, (i % 5 + 1) * w, (i // 5 + 1) * w))


def banner():
    size, seconds, fps = (1200, 440), 9, 18
    pairs = [("buds_2_pro_violet", "Galaxy Buds2 Pro"), ("buds_4_pro_white", "Galaxy Buds4 Pro"), ("soundcore_p30i_white", "Soundcore P30i")]
    base = Image.new("RGBA", size, DARK)
    g = ImageDraw.Draw(base)
    g.text((64, 92), "Budzy", font=font(124, 850, 130), fill=(240, 250, 251))
    g.text((70, 254), "The open source home for", font=font(32, 450), fill=(172, 200, 204))
    g.text((70, 294), "Galaxy Buds and Soundcore", font=font(32, 700), fill=AQUA)
    label = font(24, 600)
    sheets = {n: [[frame(n, s, i).resize((250, 250), Image.LANCZOS) for i in range(15)] for s in ("left", "right")] for n, _ in pairs}
    frames, total = [], seconds * fps
    for k in range(total):
        t = k / total
        part = t * len(pairs)
        at, u = int(part), part % 1
        name, text = pairs[at]
        # Each pair springs in, sways once and leaves; the shape behind keeps turning and closes its loop.
        enter = 1 - math.exp(-9 * u) * math.cos(16 * u)
        leave = max(0, (u - .93) / .07)
        scale = max(.02, enter * (1 - leave ** 2))
        im = base.copy()
        layer = Image.new("RGBA", (880, 880))
        d = ImageDraw.Draw(layer)
        turn, breath = 2 * math.pi * t * 2 / 8, .075 + .02 * math.sin(2 * math.pi * t * 3)
        ring = lambda r, amp, n, spin: [(440 + r * (1 + amp * math.cos(n * a + n * spin)) * math.cos(a), 440 + r * (1 + amp * math.cos(n * a + n * spin)) * math.sin(a)) for a in (j / 360 * 2 * math.pi for j in range(361))]
        d.polygon(ring(300, breath, 8, turn), fill=TEAL)
        d.line(ring(376, .045, 8, -turn), fill=AQUA, width=10, joint="curve")
        im.alpha_composite(layer.resize((420, 420), Image.LANCZOS), (700, -12))
        yaw = 7 + 6.4 * math.sin(2 * math.pi * u)
        for side, (x, y) in enumerate(((822, 172), (983, 216))):
            i = min(13, int(yaw))
            art = Image.blend(sheets[name][side][i], sheets[name][side][i + 1], 0) if yaw - i < .5 else sheets[name][side][i + 1]
            w = max(2, round(250 * scale))
            bob = 5 * math.sin(2 * math.pi * (u + side * .25))
            im.alpha_composite(art.resize((w, w), Image.BILINEAR), (round(x - w / 2 + 8), round(y - w / 2 + bob)))
        ImageDraw.Draw(im).text((910, 420), text, font=label, fill=(200, 224, 227), anchor="ms")
        frames.append(rounded(im, 44))
    frames[0].save(OUT / "banner.webp", save_all=True, append_images=frames[1:], duration=round(1000 / fps), loop=0, quality=68, method=4)


def phones(names, path, width=300):
    shots = []
    for name in names:
        im = Image.open(ROOT / "app/build" / f"{name}.png").convert("RGB")
        im = im.crop((0, 0, 824, 1830)).resize((width, round(1830 * width / 824)), Image.LANCZOS)
        shell = Image.new("RGBA", (width + 16, im.height + 16))
        shell.alpha_composite(rounded(Image.new("RGB", shell.size, (58, 78, 82)), 38))
        shell.alpha_composite(rounded(im, 31), (8, 8))
        shots.append(shell)
    w, h = shots[0].size
    out = Image.new("RGBA", (len(shots) * (w + 22) - 22, h))
    for i, s in enumerate(shots):
        out.alpha_composite(s, (i * (w + 22), 0))
    out.save(OUT / path, quality=86, method=6)


def outside():
    out = Image.new("RGBA", (1200, 590), CARD)
    text = ImageDraw.Draw(out)
    widget = Image.open(ART / "widget_preview.webp").convert("RGBA")
    widget = widget.resize((520, round(widget.height * 520 / widget.width)), Image.LANCZOS)
    out.alpha_composite(widget, (50, (590 - widget.height) // 2 + 20))
    for name, y in (("note-slim", 88), ("note", 212)):
        n = Image.open(ROOT / "app/build/screens" / f"{name}.png").convert("RGB")
        n = n.resize((488, round(n.height * 488 / n.width)), Image.LANCZOS)
        framed = Image.new("RGB", (520, n.height + 28), n.getpixel((n.width // 2, 2)))
        framed.paste(n, (16, 14))
        n = framed
        out.alpha_composite(rounded(n, 24), (630, y))
    f = font(22, 600)
    text.text((52, 30), "Home screen widget", font=f, fill=PALE)
    text.text((632, 30), "Notification, closed and open", font=f, fill=PALE)
    rounded(out, 44).save(OUT / "outside.webp", quality=88, method=6)


def models():
    """One small pair per model for the support tables."""
    (OUT / "models").mkdir(exist_ok=True)
    for finish in ("buds_4_pro_pink_gold", "buds_4_white", "buds_3_pro_silver", "buds_3_white", "buds_3_fe_gray", "buds_2_pro_violet", "buds_2_olive",
                   "buds_fe_white", "buds_core_white", "buds_on_black", "buds_pro_violet", "buds_live_bronze", "buds_plus_deep_blue", "buds_yellow",
                   "soundcore_p20i_white", "soundcore_p30i_white", "soundcore_liberty_4_nc_white", "soundcore_liberty_5_white"):
        pair = Image.new("RGBA", (400, 270))
        for side, at in (("left", (0, 0)), ("right", (170, 40))):
            pair.alpha_composite(frame(finish, side, 7).resize((230, 230), Image.LANCZOS), at)
        pair.crop(pair.getbbox()).save(OUT / "models" / f"{finish}.webp", quality=84, method=6)


OUT.mkdir(parents=True, exist_ok=True)
if "--still" not in sys.argv:
    banner()
models()
phones(["home-renders/model-buds_2_pro-light", "screens/rules", "screens/gest", "screens/settings"], "screens.webp")
phones(["home-renders/model-buds_4_pro-dark", "screens/eq-custom-dark", "home-renders/model-soundcore_liberty_4_nc-dark", "screens/wear-edit-dark"], "screens-more.webp")
outside()
