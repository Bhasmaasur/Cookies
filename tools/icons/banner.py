"""The icon pictures on the project page, from the app's own artwork: python3 tools/icons/banner.py"""
from pathlib import Path
import re
from PIL import Image, ImageDraw, ImageFilter, ImageFont

root = Path(__file__).resolve().parents[2]
res = root / "app/src/main/res"
code = (root / "app/src/main/java/app/cookies/browser/ui/CookieIcon.kt").read_text()
art = {n: a for n, a in re.findall(r"^    (\w+)\(\"[^\"]+\", R\.drawable\.(\w+)", code, re.M)}
order = re.findall(r"CookieIcon\.(\w+)", code[code.index("iconShelves"):code.index("\n)", code.index("iconShelves"))])


def picture(name, size):
    path = next(p for p in res.glob(f"drawable*/{art[name]}.*") if p.suffix in {".webp", ".png"})
    im = Image.open(path).convert("RGBA").resize((size, size), Image.LANCZOS)
    mask = Image.new("L", (size * 4, size * 4))
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, size * 4 - 1, size * 4 - 1], size * 0.95, fill=255)
    im.putalpha(mask.resize((size, size), Image.LANCZOS))
    return im


def banner(out, width, columns, size, gap, title):
    names = [n for n in order if n != "Original" and any(p.suffix in {".webp", ".png"} for p in res.glob(f"drawable*/{art[n]}.*"))]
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
