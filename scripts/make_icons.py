from __future__ import annotations

import os
import random

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs", "icons")
os.makedirs(OUT, exist_ok=True)

S = 2048
DISPLAY = 1024
PAPER = (247, 242, 232)
INK = (32, 26, 20)
VERM = (150, 58, 44)
GOLD = (201, 164, 90)
CREAM = (255, 250, 240)

SONG = r"C:\Windows\Fonts\STSONG.TTF"


def font(size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(SONG, size)


def grain(img: Image.Image, amount: int = 5) -> Image.Image:
    rng = random.Random(7)
    px = img.load()
    for _ in range(14000):
        x = rng.randrange(S)
        y = rng.randrange(S)
        r, g, b = px[x, y]
        d = rng.randint(-amount, amount)
        px[x, y] = (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)))
    return img


def centered_text(draw: ImageDraw.ImageDraw, box, text: str, f, fill):
    x0, y0, x1, y1 = box
    bbox = draw.textbbox((0, 0), text, font=f)
    w = bbox[2] - bbox[0]
    h = bbox[3] - bbox[1]
    draw.text(((x0 + x1 - w) / 2 - bbox[0], (y0 + y1 - h) / 2 - bbox[1]), text, font=f, fill=fill)


def a1() -> Image.Image:
    img = grain(Image.new("RGB", (S, S), PAPER))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((330, 330, 1718, 1718), radius=150, fill=VERM)
    d.rounded_rectangle((420, 420, 1628, 1628), radius=90, outline=PAPER, width=10)
    centered_text(d, (330, 300, 1718, 1750), "白", font(1040), PAPER)
    return img


def a2() -> Image.Image:
    img = Image.new("RGB", (S, S), VERM)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((300, 300, 1748, 1748), radius=170, fill=PAPER)
    d.rounded_rectangle((390, 390, 1658, 1658), radius=110, outline=VERM, width=8)
    centered_text(d, (300, 270, 1748, 1778), "白", font(1080), INK)
    return img


def b1() -> Image.Image:
    img = grain(Image.new("RGB", (S, S), PAPER))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((250, 330, 1006, 1718), radius=8, fill=INK)
    d.rounded_rectangle((1042, 330, 1798, 1718), radius=8, fill=CREAM)
    d.line([(1024, 250), (1024, 1800)], fill=GOLD, width=12)
    d.ellipse((982, 982, 1066, 1066), fill=GOLD)
    d.line([(250, 1560), (1006, 1560)], fill=(90, 76, 62), width=6)
    d.line([(1042, 1560), (1798, 1560)], fill=(205, 190, 168), width=6)
    return img


def b2() -> Image.Image:
    img = grain(Image.new("RGB", (S, S), PAPER))
    d = ImageDraw.Draw(img)
    left = [(250, 560), (986, 440), (986, 1610), (250, 1550)]
    right = [(1062, 440), (1798, 560), (1798, 1550), (1062, 1610)]
    d.polygon(left, fill=CREAM, outline=INK, width=14)
    d.polygon(right, fill=CREAM, outline=INK, width=14)
    d.line([(1024, 430), (1024, 1620)], fill=VERM, width=12)
    d.text((430, 690), "“", font=font(520), fill=INK)
    d.ellipse((1420, 1240, 1552, 1372), fill=VERM)
    return img


def c1() -> Image.Image:
    img = grain(Image.new("RGB", (S, S), PAPER))
    d = ImageDraw.Draw(img)

    def bracket(x, mirror=False, color=INK, stroke=84):
        top, bottom = 520, 1500
        arm = 260
        if not mirror:
            d.line([(x, top), (x, bottom)], fill=color, width=stroke)
            d.line([(x, top), (x + arm, top)], fill=color, width=stroke)
            d.line([(x, bottom), (x + arm, bottom)], fill=color, width=stroke)
        else:
            d.line([(x, top), (x, bottom)], fill=color, width=stroke)
            d.line([(x, top), (x - arm, top)], fill=color, width=stroke)
            d.line([(x, bottom), (x - arm, bottom)], fill=color, width=stroke)

    bracket(440)
    bracket(1608, mirror=True)
    d.ellipse((930, 930, 1118, 1118), fill=VERM)
    return img


def c2() -> Image.Image:
    img = Image.new("RGB", (S, S), INK)
    d = ImageDraw.Draw(img)

    def bracket(x, mirror=False, color=PAPER, stroke=84):
        top, bottom = 520, 1500
        arm = 260
        if not mirror:
            d.line([(x, top), (x, bottom)], fill=color, width=stroke)
            d.line([(x, top), (x + arm, top)], fill=color, width=stroke)
            d.line([(x, bottom), (x + arm, bottom)], fill=color, width=stroke)
        else:
            d.line([(x, top), (x, bottom)], fill=color, width=stroke)
            d.line([(x, top), (x - arm, top)], fill=color, width=stroke)
            d.line([(x, bottom), (x - arm, bottom)], fill=color, width=stroke)

    bracket(440)
    bracket(1608, mirror=True)
    d.ellipse((930, 930, 1118, 1118), fill=VERM)
    return img

SPECS = [
    ("a1", "朱印 · 纸", "宣纸底、朱砂印、「白」字", a1),
    ("a2", "朱印 · 反白", "朱砂满底、纸白印章", a2),
    ("b1", "对页 · 轴", "左右对页 + 金色时间轴", b1),
    ("b2", "对页 · 引", "摊开的书 + 引号与朱点", b2),
    ("c1", "引号 · 纸", "墨色引号，朱砂句点", c1),
    ("c2", "引号 · 夜", "夜色底，纸白引号", c2),
]


def board(images):
    W, H = 2520, 1840
    bg = (18, 18, 18)
    sheet = Image.new("RGB", (W, H), bg)
    d = ImageDraw.Draw(sheet)
    title = ImageFont.truetype(SONG, 64)
    label = ImageFont.truetype(r"C:\Windows\Fonts\Deng.ttf", 30)
    small = ImageFont.truetype(r"C:\Windows\Fonts\Deng.ttf", 22)
    d.text((90, 70), "主角的旁白 · 图标方向", font=title, fill=PAPER)
    d.text((90, 160), "三方向门 / 六稿：朱印 · 对页 · 引号", font=small, fill=(170, 160, 145))
    d.line([(90, 230), (W - 90, 230)], fill=(60, 55, 48), width=2)

    for i, (name, title_cn, desc, img) in enumerate(images):
        col = i % 3
        row = i // 3
        x = 90 + col * 790
        y = 290 + row * 760
        icon = img.resize((360, 360), Image.LANCZOS)
        sheet.paste(icon, (x, y))
        d.text((x, y + 390), title_cn, font=label, fill=PAPER)
        d.text((x, y + 438), desc, font=small, fill=(170, 160, 145))
        d.text((x, y + 480), name.upper(), font=small, fill=GOLD)

        # small-size previews
        for j, size in enumerate((72, 48)):
            thumb = img.resize((size, size), Image.LANCZOS)
            sheet.paste(thumb, (x + 470 + j * 100, y + 300))

    d.text((90, H - 70), "小尺寸检查：72 / 48 px", font=small, fill=(130, 120, 108))
    return sheet


def main():
    rendered = []
    for name, title, desc, fn in SPECS:
        img = fn().resize((DISPLAY, DISPLAY), Image.LANCZOS)
        img.save(os.path.join(OUT, f"icon-{name}.png"))
        rendered.append((name, title, desc, img))
    sheet = board(rendered)
    sheet.save(os.path.join(OUT, "icon-board.png"))
    print(os.path.join(OUT, "icon-board.png"))


if __name__ == "__main__":
    main()



