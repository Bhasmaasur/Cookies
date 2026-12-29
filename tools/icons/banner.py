"""The icon pictures on the project page, from the app's own artwork: python3 tools/icons/banner.py"""
from pathlib import Path
import re
from PIL import Image, ImageDraw, ImageFilter, ImageFont

root = Path(__file__).resolve().parents[2]
res = root / "app/src/main/res"
code = (root / "app/src/main/java/app/cookies/browser/ui/CookieIcon.kt").read_text()
art = {n: a for n, a in re.findall(r"^    (\w+)\(\"[^\"]+\", R\.drawable\.(\w+)", code, re.M)}
order = re.findall(r"CookieIcon\.(\w+)", code[code.index("iconShelves"):code.index("\n)", code.index("iconShelves"))])


def first_cookie(size):
    """The app's first icon is a drawing, not a picture: a white cookie on black, as OriginalTile shows it on a dark page."""
    s = size * 4
    path = re.search(r'pathData="([^"]+)"', (res / "drawable/cookies_icon_fg.xml").read_text()).group(1)
    edge, *chips = [part for part in path.split("Z") if part.strip()]
    k = s * 0.64 / 44.08
    at = lambda x, y: ((float(x) - 54) * k + s / 2, (float(y) - 54) * k + s / 2)
    black = re.search(r'name="cookies_logo_bg">(#\w+)<', (res / "values/colors.xml").read_text()).group(1)
    im = Image.new("RGB", (s, s), "#" + black[-6:])
    d = ImageDraw.Draw(im)
    d.polygon([at(x, y) for x, y in re.findall(r"([\d.]+),([\d.]+)", edge)], fill="white")
    for chip in chips:
        x, y, r = map(float, re.search(r"M([\d.]+),([\d.]+) A([\d.]+),", chip).groups())
        d.ellipse([*at(x, y - r), *at(x + 2 * r, y + r)], fill="#" + black[-6:])
    d.rounded_rectangle([0, 0, s - 1, s - 1], s * 0.2375, outline=(41, 41, 41), width=round(s * 0.0125))
    return im.convert("RGBA").resize((size, size), Image.LANCZOS)


def picture(name, size):
    if name == "Original":
        im = first_cookie(size)
    else:
        path = next(p for p in res.glob(f"drawable*/{art[name]}.*") if p.suffix in {".webp", ".png"})
        im = Image.open(path).convert("RGBA").resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size * 4, size * 4))
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size * 4 - 1, size * 4 - 1], size * 0.95, fill=255)
    im.putalpha(mask.resize((size, size), Image.LANCZOS))
    return im


def banner(out, width, columns, size, gap, title):
    names = order
    rows = [names[i:i + columns] for i in range(0, len(names), columns)]
    top = 190
    height = top + len(rows) * (size + gap) + 50
    im = Image.new("RGB", (width, height), (13, 8, 40))
    glow = Image.new("RGB", (width // 8, height // 8), (13, 8, 40))
    d = ImageDraw.Draw(glow)
    d.ellipse([-20, height // 16, width // 20, height // 8 + 30], fill=(92, 20, 120))
    d.ellipse([width // 11, -30, width // 8 + 20, height // 14], fill=(120, 50, 20))
    im.paste(glow.filter(ImageFilter.GaussianBlur(26)).resize((width, height), Image.BICUBIC))
    font = ImageFont.truetype(str(res / "font/inter_bold.ttf"), 64)
    d = ImageDraw.Draw(im)
    d.text((width / 2, 104), title, font=font, fill=(255, 255, 255), anchor="mm")
    y = top
    for row in rows:
        x = (width - len(row) * size - (len(row) - 1) * gap) // 2
        for n in row:
            p = picture(n, size)
            im.paste(p, (x, y), p)
            x += size + gap
        y += size + gap
    im.save(out, quality=90, method=6)
    print(out, im.size, len(names))


banner(root / "docs/images/icons.webp", 2025, 10, 154, 34, "Choose your cookie")
banner(root / "docs/images/icons-compact.webp", 1200, 8, 114, 24, "Choose your cookie")
