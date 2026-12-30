"""The posters of Cookie Roll on the project page, from the game's own figures and letters: python3 tools/icons/game.py"""
from pathlib import Path
import re
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

root = Path(__file__).resolve().parents[2]
res = root / "app/src/main/res"
code = (root / "app/src/main/java/app/cookies/browser/game/PixelArt.kt").read_text()
blocks = lambda s: [b.split() for b in re.findall(r'"""\n(.*?)"""', s, re.S)]
art = {n: blocks(body) for n, body in re.findall(r"^    val (\w+) = (?:Bits\.of|listOf)\(\n(.*?)\n    \)", code, re.S | re.M)}
letters = {}
for names, rows in re.findall(r'row\(\s*"([^"]+)",\s*"""\n(.*?)"""', code, re.S):
    lines = [r.split() for r in rows.strip().splitlines()]
    letters |= {n: [r[i] for r in lines] for i, n in enumerate(names.split())}

NIGHT, GLOW, TOP, PINK = (13, 6, 33), (176, 22, 190), (255, 246, 255), (249, 158, 246)


def cookie(turn):
    """The Golden icon's cookie as PixelArt.cookie makes it for the game: 20 squares wide, its light taken off, in two shades."""
    n, fine = 20, 5
    side = n * fine
    whole = round(side / 1.12 / (752 / 1536))
    big = Image.open(next(res.glob("drawable*/glaze_golden_fg.webp"))).convert("RGBA").resize((whole, whole), Image.LANCZOS)
    at = (whole - side) // 2
    im = np.asarray(big.rotate(-turn, Image.BICUBIC).crop((at, at, at + side, at + side)), float) / 255
    small = lambda a: a.reshape(n, fine, n, fine).mean((1, 3))
    there = small(im[..., 3])
    light = small(im[..., 3] * (im[..., :3] @ [0.299, 0.587, 0.114])) / np.maximum(there, 0.01)
    inside = there > 0.5
    far = np.arange(n)
    w = np.exp(-((far[:, None] - far) ** 2) / (2 * (n / 5) ** 2))
    blur = lambda a: w @ a @ w / w[n // 2].sum() ** 2

    def spread(a):
        lo, hi = np.quantile(a[inside], [0.06, 0.94])
        return np.clip((a - lo) / max(hi - lo, 0.12), 0, 1)
    light = spread(light)
    light = spread(np.clip(light - (blur(light * there) / np.maximum(blur(there), 0.05) - np.median(light[inside])) * 0.6, 0, 1))
    p = np.pad(inside, 1)
    rim = inside & ~(p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:])
    dark, half = np.quantile(light[inside & ~rim], [0.26, 0.46])
    dark = min(0.36, dark)
    half = max(dark, min(0.62, half))
    even = np.add.outer(far, far) % 2 == 0
    ink = rim | (light <= dark) | ((light <= half) & even)
    return ["".join("." if not inside[y, x] else "#" if ink[y, x] else "o" for x in range(n)) for y in range(n)]


class Poster:
    def __init__(self, wide, high, dot, glows):
        self.wide, self.high, self.dot = wide, high, dot
        back = Image.new("RGB", (wide // 8, high // 8), NIGHT)
        for x, y, r, much in glows:
            spot = Image.new("L", back.size)
            ImageDraw.Draw(spot).ellipse([(x - r) / 8, (y - r) / 8, (x + r) / 8, (y + r) / 8], fill=round(255 * much))
            back.paste(Image.new("RGB", back.size, GLOW), mask=spot.filter(ImageFilter.GaussianBlur(r / 16)))
        self.back = back.resize((wide, high), Image.BICUBIC)
        self.front = Image.new("RGBA", (wide, high))

    def figure(self, rows, x, y, k=None, much=1.0, colours=(TOP, PINK)):
        """At night the game's ink is light and its paper dark. [y] is where it stands."""
        k = k or self.dot
        a, b = (np.array(c) for c in colours)
        out = np.zeros((len(rows), len(rows[0]), 4), np.uint8)
        for v, row in enumerate(rows):
            for u, s in enumerate(row):
                if s != ".":
                    out[v, u] = [*(a + (b - a) * v / max(len(rows) - 1, 1) if s == "#" else NIGHT), 255 * much]
        im = Image.fromarray(out, "RGBA").resize((len(rows[0]) * k, len(rows) * k), Image.NEAREST)
        self.front.alpha_composite(im, (round(x), round(y) - im.height))

    def box(self, x, y, w, h, much):
        self.front.alpha_composite(Image.new("RGBA", (round(w), round(h)), (*PINK, round(255 * much))), (round(x), round(y)))

    def title(self, words, x, y, k):
        for s in words.upper():
            if s in letters:
                self.figure(letters[s], x, y + 7 * k, k)
            x += k * (len(letters[s][0]) + 1 if s in letters else 4)
        return x - k

    def words(self, s, x, y, size, font="inter_semibold", much=1.0, anchor="lm"):
        layer = Image.new("RGBA", self.front.size)
        ImageDraw.Draw(layer).text((x, y), s, font=ImageFont.truetype(str(res / f"font/{font}.ttf"), size), fill=(*TOP, round(255 * much)), anchor=anchor)
        self.front.alpha_composite(layer)

    def star(self, x, y, large=False):
        d = self.dot
        self.box(x, y, d, d, 0.75)
        if large:
            for u, v in ((-d, 0), (d, 0), (0, -d), (0, d)):
                self.box(x + u, y + v, d, d, 0.45)

    def ground(self, y):
        d, r = self.dot, np.random.default_rng(5)
        self.box(0, y, self.wide, d, 1)
        x = 0
        while x < self.wide:
            self.box(x, y + d * int(r.choice([3, 5, 5, 8, 11])), d * int(r.integers(1, 5)), d, 0.5)
            x += d * int(r.integers(4, 16))

    def save(self, name, round_by):
        light = self.front.filter(ImageFilter.GaussianBlur(self.dot * 2.4))
        soft = Image.new("RGBA", self.front.size, (*GLOW, 0))
        soft.putalpha(light.getchannel("A").point(lambda v: round(v * 0.55)))
        im = self.back.convert("RGBA")
        im.alpha_composite(soft)
        im.alpha_composite(self.front)
        # Round corners and a thin edge, like the cards above it.
        big = Image.new("L", (self.wide * 2, self.high * 2))
        ImageDraw.Draw(big).rounded_rectangle([0, 0, self.wide * 2 - 1, self.high * 2 - 1], round_by * 2, fill=255)
        whole = big.resize(im.size, Image.LANCZOS)
        big.paste(0, [0, 0, *big.size])
        ImageDraw.Draw(big).rounded_rectangle([7, 7, self.wide * 2 - 8, self.high * 2 - 8], round_by * 2 - 7, fill=255)
        im.paste((139, 62, 170, 255), mask=ImageChops.subtract(whole, big.resize(im.size, Image.LANCZOS)))
        im.putalpha(whole)
        im.save(root / f"docs/images/{name}.webp", quality=90, method=6)
        print(name, im.size)

    def leap(self, x, ground, high, reach):
        """The cookie at the top of its jump, with the way it came; a chocolate chip waits ahead."""
        d = self.dot
        for i in range(1, 8):
            t = i / 8
            self.box(x + 10 * d - reach * d * (1 - t), ground - high * d * (1 - (1 - t) ** 2) - 9 * d, d, d, 0.45 + 0.5 * t)
        # By day its dough is light: that's how you know it here too.
        dough = str.maketrans("#o", "o#")
        self.figure([r.translate(dough) for r in cookie(20)], x, ground - high * d)
        self.figure(art["chip"][0], x + 34 * d, ground - (high + 2) * d)


STARS = [(0.05, 0.50), (0.31, 0.58), (0.44, 0.46), (0.63, 0.24), (0.40, 0.66), (0.66, 0.14), (0.70, 0.42), (0.80, 0.08), (0.87, 0.34), (0.955, 0.42)]


def wide():
    p = Poster(2025, 860, 7, [(240, 700, 420, 0.75), (1760, 420, 430, 0.55)])
    d, g = p.dot, 756
    for i, (x, y) in enumerate(STARS):
        p.star(x * p.wide, y * p.high, i % 3 == 0)
    p.figure(art["moon"][0], 1500, 246)
    p.figure(art["cloud"][0], 1230, 330, much=0.7)
    p.ground(g)
    end = p.title("Cookie Roll", 90, 84, 18)
    p.words("No internet? Play while you wait.", 90, 274, 54)
    p.words("Jump over dinosaurs. Stay down when birds fly high.", 90, 346, 38, "inter_medium", 0.78)
    p.figure(art["mug"][0], 330, g)
    p.leap(322, g, 21, 34)
    p.figure(art["raptor"][0], 700, g)
    p.figure(art["raptor"][1], 862, g)
    p.figure(art["bird"][0], 1060, g - 36 * d)
    p.figure(art["stego"][0], 1160, g)
    p.figure(art["ptero"][0], 1440, g - 33 * d)
    p.figure(art["rex"][0], 1690, g)
    p.save("cookie-roll", 48)
    return end


def compact():
    p = Poster(1200, 1130, 7, [(190, 960, 380, 0.75), (1020, 620, 360, 0.55)])
    d, g = p.dot, 1026
    for i, (x, y) in enumerate(STARS):
        p.star(x * p.wide, 0.36 * p.high + y * 0.62 * p.high, i % 3 == 0)
    p.ground(g)
    p.title("Cookie Roll", (1200 - 61 * 16) / 2, 84, 16)
    p.words("No internet?", 600, 272, 64, anchor="mm")
    p.words("Play while you wait.", 600, 350, 64, anchor="mm")
    p.figure(art["moon"][0], 910, 640)
    p.figure(art["bird"][0], 560, g - 42 * d)
    p.figure(art["mug"][0], 168, g)
    p.leap(160, g, 21, 20)
    p.figure(art["raptor"][0], 520, g)
    p.figure(art["raptor"][1], 682, g)
    p.figure(art["rex"][0], 940, g)
    p.save("cookie-roll-compact", 60)


wide()
compact()
