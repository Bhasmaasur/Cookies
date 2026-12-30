"""The posters that show how Grabber, "Download from a link" and "Hide a part" work, from pictures of the app itself.

First ./gradlew :app:testDebugUnitTest --tests '*HowItWorksTest', which takes the steps in the app and leaves a picture
of each, with where the finger goes. Then python3 tools/icons/howto.py
"""
import json
from PIL import Image, ImageDraw, ImageFilter
from poster import GLOW, PINK, TOP, font, night, root, rounded, save

pictures = root / "app/build/pictures"
TAP = (255, 38, 158)
# For each step: what to do, a word more, which part of the screen shows it on a computer and on a phone (from, to),
# how far the ring stands off what's tapped, and where a finger touches the page. Last, a line for the bottom.
POSTERS = {
    "grabber": ("Grab what’s on a page", "Videos, pictures, music and files, with Grabber.", [
        ("Open Grabber", "On a page: ••• → Grabber", (0, 1767), (650, 1104), 2),
        ("Tap what you want", "Or tap the circles for several", (0, 1767), (416, 994), 4),
        ("Choose a quality", "Then tap Download", (490, 2257), (1270, 2098), 10),
    ]),
    "link": ("Download from a link", "Videos, music, photos and other files.", [
        ("Open the menu", "••• → Download from a link", (478, 2257), (1716, 2106), 0),
        ("Paste your link", "Copy it first, then tap Paste", (478, 2257), (680, 1092), 6),
        ("Start the download", "Choose Video or Audio first", (478, 2257), (1100, 2010), 10),
    ]),
    "hide": ("Hide what bothers you", "Clear pop-ups, banners and pictures off a site.", [
        ("Open Hide a part", "On a page: ••• → Hide a part", (482, 2257), (650, 1108), 8),
        ("Tap it, then Hide", "+ and − pick more or less", (482, 2257), (1410, 2247), 8, (850, 2060)),
        ("It’s gone", "Tap Done. It stays off this site", (482, 2257), (1410, 2122), 8),
    ], "Want it back? Tap the shield → Hidden by you here."),
}


def screen(name, step, part, wide, off, finger=None):
    """A part of the screen as a card, with a ring around what's tapped, and a spot where a [finger] touches the page."""
    im = Image.open(pictures / f"howto-{name}-{step}.png").convert("RGB")
    k = wide / im.width
    x0, y0, x1, y1 = json.loads((pictures / f"howto-{name}-{step}.json").read_text())[0]
    im = im.crop((0, part[0], im.width, part[1])).resize((wide, round((part[1] - part[0]) * k)), Image.LANCZOS)
    big = 3
    edge = 12 * k + 3
    ring = Image.new("L", (im.width * big, im.height * big))
    box = [(x0 - off) * k, (y0 - part[0] - off) * k, (x1 + off) * k, (y1 - part[0] + off) * k]
    box = [max(box[0], edge), max(box[1], edge), min(box[2], im.width - edge), min(box[3], im.height - edge)]
    r = min((box[3] - box[1]) / 2, 62 * k)
    ImageDraw.Draw(ring).rounded_rectangle([v * big for v in box], r * big, outline=255, width=round(edge * big * 0.75))
    ring = ring.resize(im.size, Image.LANCZOS)
    soft = ring.filter(ImageFilter.GaussianBlur(edge * 1.3)).point(lambda v: min(255, round(v * 1.5)))
    im.paste(TAP, mask=soft)
    im.paste(TAP, mask=ring)
    if finger:
        x, y, r = finger[0] * k, (finger[1] - part[0]) * k, 62 * k
        for far, colour, much in ((1.0, TAP, 0.45), (0.62, (255, 255, 255), 1.0), (0.46, TAP, 1.0)):
            spot = Image.new("L", (im.width * big, im.height * big))
            ImageDraw.Draw(spot).ellipse([(x - r * far) * big, (y - r * far) * big, (x + r * far) * big, (y + r * far) * big], fill=round(255 * much))
            im.paste(colour, mask=spot.resize(im.size, Image.LANCZOS))
    return im


def put(im, card, x, y, r):
    """With a light behind it, and a thin bright edge."""
    glow = Image.new("L", im.size)
    ImageDraw.Draw(glow).rounded_rectangle([x, y, x + card.width, y + card.height], r, fill=150)
    im.paste(GLOW, mask=glow.filter(ImageFilter.GaussianBlur(26)))
    im.paste((222, 150, 240), (x - 3, y - 3), rounded((card.width + 6, card.height + 6), r + 3))
    im.paste(card, (x, y), rounded(card.size, r))


def shaded(im, s, x, y, size):
    """A title that goes from white to pink, as on the cards."""
    f = font("inter_bold", size)
    mask = Image.new("L", im.size)
    ImageDraw.Draw(mask).text((x, y), s, font=f, fill=255, anchor="ls")
    im.paste(GLOW, mask=mask.filter(ImageFilter.GaussianBlur(size / 6)).point(lambda v: round(v * 0.6)))
    fade = Image.new("RGB", (1, size))
    for i in range(size):
        fade.putpixel((0, i), tuple(round(a + (b - a) * i / size) for a, b in zip(TOP, PINK)))
    colour = Image.new("RGB", im.size, PINK)
    colour.paste(fade.resize((im.width, size)), (0, round(y - size * 0.78)))
    im.paste(colour, mask=mask)


def words(im, s, x, y, size, name="inter_medium", much=0.86, anchor="ls"):
    layer = Image.new("L", im.size)
    ImageDraw.Draw(layer).text((x, y), s, font=font(name, size), fill=round(255 * much), anchor=anchor)
    im.paste(TOP, mask=layer)


def number(im, n, x, y, d):
    big = Image.new("L", (d * 4, d * 4))
    ImageDraw.Draw(big).ellipse([0, 0, d * 4 - 1, d * 4 - 1], fill=255)
    im.paste(TAP, (x, y), big.resize((d, d), Image.LANCZOS))
    ImageDraw.Draw(im).text((x + d / 2, y + d / 2), str(n), font=font("inter_bold", round(d * 0.58)), fill=(255, 255, 255), anchor="mm")


def sparkle(im, x, y, r):
    big = Image.new("L", (r * 8, r * 8))
    points = [(4, 0), (4.7, 3.3), (8, 4), (4.7, 4.7), (4, 8), (3.3, 4.7), (0, 4), (3.3, 3.3)]
    ImageDraw.Draw(big).polygon([(a * r, b * r) for a, b in points], fill=255)
    soft = Image.new("L", im.size)
    soft.paste(big.resize((r * 2, r * 2), Image.LANCZOS), (x - r, y - r))
    im.paste(GLOW, mask=soft.filter(ImageFilter.GaussianBlur(r / 2)))
    im.paste(TOP, mask=soft)


def wide(name):
    title, more, steps, *last = POSTERS[name]
    w, side, gap = 2025, 72, 48
    card = (w - 2 * side - 2 * gap) // 3
    top = 440
    cards = [screen(name, i + 1, s[2], card, *s[4:]) for i, s in enumerate(steps)]
    im = night(w, top + cards[0].height + (132 if last else 72), [(260, 1200, 560, 0.7), (1720, 520, 520, 0.6)])
    shaded(im, title, side, 142, 92)
    words(im, more, side, 212, 44)
    for x, y, r in ((1560, 96, 26), (1838, 168, 17), (1690, 214, 11), (1920, 70, 12)):
        sparkle(im, x, y, r)
    for i, (s, c) in enumerate(zip(steps, cards)):
        x = side + i * (card + gap)
        number(im, i + 1, x, 288, 96)
        words(im, s[0], x + 118, 330, 46, "inter_bold", 1)
        words(im, s[1], x + 118, 380, 32)
        put(im, c, x, top, 44)
    for s in last:
        words(im, s, w / 2, im.height - 46, 40, "inter_semibold", 1, "ms")
    save(im, f"how-{name}", 48)


def compact(name):
    title, more, steps, *last = POSTERS[name]
    w, side = 1200, 56
    cards = [screen(name, i + 1, s[3], w - 2 * side, *s[4:]) for i, s in enumerate(steps)]
    head, before, after = 232, 160, 58
    im = night(w, head + sum(c.height + before + after for c in cards) + (70 if last else 0), [(180, 620, 520, 0.7), (1050, 1700, 560, 0.6)])
    shaded(im, title, side, 134, 86)
    words(im, more, side, 200, 43)
    y = head
    for i, (s, c) in enumerate(zip(steps, cards)):
        number(im, i + 1, side, y + 24, 112)
        words(im, s[0], side + 140, y + 74, 58, "inter_bold", 1)
        words(im, s[1], side + 140, y + 130, 42)
        put(im, c, side, y + before, 44)
        y += before + c.height + after
    for s in last:
        words(im, s, w / 2, im.height - 50, 42, "inter_semibold", 1, "ms")
    save(im, f"how-{name}-compact", 48)


for which in POSTERS:
    wide(which)
    compact(which)
