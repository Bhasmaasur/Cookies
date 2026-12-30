"""What the posters on the project page have in common: the night behind them, their words and their edge."""
from pathlib import Path
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

root = Path(__file__).resolve().parents[2]
res = root / "app/src/main/res"
NIGHT, GLOW, TOP, PINK = (13, 6, 33), (176, 22, 190), (255, 246, 255), (249, 158, 246)


def night(wide, high, glows):
    """Dark, with soft lights: each has its middle, how far it reaches, and how bright it is."""
    back = Image.new("RGB", (wide // 8, high // 8), NIGHT)
    for x, y, r, much in glows:
        spot = Image.new("L", back.size)
        ImageDraw.Draw(spot).ellipse([(x - r) / 8, (y - r) / 8, (x + r) / 8, (y + r) / 8], fill=round(255 * much))
        back.paste(Image.new("RGB", back.size, GLOW), mask=spot.filter(ImageFilter.GaussianBlur(r / 16)))
    return back.resize((wide, high), Image.BICUBIC)


def font(name, size):
    return ImageFont.truetype(str(res / f"font/{name}.ttf"), size)


def rounded(size, r):
    """A smooth mask with round corners."""
    big = Image.new("L", (size[0] * 2, size[1] * 2))
    ImageDraw.Draw(big).rounded_rectangle([0, 0, big.width - 1, big.height - 1], r * 2, fill=255)
    return big.resize(size, Image.LANCZOS)


def save(im, name, r):
    """With round corners and a thin edge, like the cards on the page."""
    im = im.convert("RGBA")
    whole = rounded(im.size, r)
    big = Image.new("L", (im.width * 2, im.height * 2))
    ImageDraw.Draw(big).rounded_rectangle([7, 7, big.width - 8, big.height - 8], r * 2 - 7, fill=255)
    im.paste((139, 62, 170, 255), mask=ImageChops.subtract(whole, big.resize(im.size, Image.LANCZOS)))
    im.putalpha(whole)
    im.save(root / f"docs/images/{name}.webp", quality=90, method=6)
    print(name, im.size)
