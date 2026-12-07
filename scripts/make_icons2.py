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
NIGHT = (16, 18, 17)


def font(size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(r"C:\Windows\Fonts\STSONG.TTF", size)


def grain(img: Image.Image, amount: int = 5) -> Image.Image:
    rng = random.Random(11)
    px = img.load()
    for _ in range(12000):
        x, y = rng.randrange(S), rng.randrange(S)
        r, g, b = px[x, y]
        d = rng.randint(-amount, amount)
        px[x, y] = (max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d)))
    return img


def d1() -> Image.Image:
    img = grain(Image.new("RGB", (S, S), PAPER))
    d = ImageDraw.Draw(img)
    heights = [340, 600, 880, 560, 720]
    xs = [360, 500, 640, 780, 920]
    for i, (x, h) in enumerate(zip(xs, heights)):
        color = VERM if i == 2 else INK
        d.rounded_rectangle((x, 1024 - h // 2, x + 90, 1024 + h // 2), radius=45, fill=color)
    d.rounded_rectangle((1030, 978, 1450, 1070), radius=46, fill=INK)
    d.ellipse((1490, 880, 1780, 1170), fill=VERM)
    return img


def d2() -> Image.Image:
    img = Image.new("RGB", (S, S), NIGHT)
    d = ImageDraw.Draw(img)
    heights = [340, 600, 880, 560, 720]
    xs = [360, 500, 640, 780, 920]
    for i, (x, h) in enumerate(zip(xs, heights)):
        color = VERM if i == 2 else PAPER
        d.rounded_rectangle((x, 1024 - h // 2, x + 90, 1024 + h // 2), radius=45, fill=color)
    d.rounded_rectangle((1030, 978, 1450, 1070), radius=46, fill=PAPER)
    d.ellipse((1490, 880, 1780, 1170), fill=VERM)
    return img

def e1() -> Image.Image:
    img = grain(Image.new("RGB", (S, S), PAPER))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((300, 970, 1320, 1078), radius=54, fill=INK)
    d.ellipse((1370, 860, 1750, 1240), fill=VERM)
    d.line([(300, 1390), (500, 1390)], fill=GOLD, width=10)
    return img


def e2() -> Image.Image:
    img = Image.new("RGB", (S, S), NIGHT)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((728, 970, 1748, 1078), radius=54, fill=PAPER)
    d.ellipse((298, 860, 678, 1240), fill=VERM)
    d.line([(1540, 1390), (1740, 1390)], fill=GOLD, width=10)
    return img


def f1() -> Image.Image:
    img = Image.new("RGB", (S, S), NIGHT)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((884, 250, 1164, 1798), radius=140, fill=PAPER)
    d.ellipse((958, 958, 1090, 1090), fill=VERM)
    d.line([(884, 1500), (1164, 1500)], fill=GOLD, width=8)
    return img


def f2() -> Image.Image:
    img = grain(Image.new("RGB", (S, S), PAPER))
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((884, 250, 1164, 1798), radius=140, fill=INK)
    d.ellipse((958, 958, 1090, 1090), fill=VERM)
    d.line([(884, 480), (1164, 480)], fill=GOLD, width=8)
    return img


SPECS = [
    ("d1", "声纹成句 · 纸", "声音走成一句话，收在句点", d1),
    ("d2", "声纹成句 · 夜", "夜色里，声音收进朱砂句点", d2),
    ("e1", "句点 · 纸", "一句话结束，一天留了下来", e1),
    ("e2", "句点 · 夜", "纸白句子，朱砂句点", e2),
    ("f1", "门缝 · 夜", "从缝隙里看见一天的光", f1),
    ("f2", "门缝 · 纸", "墨色缝隙与朱砂眼", f2),
]


def board(images):
    W, H = 2520, 1840
    sheet = Image.new("RGB", (W, H), (18, 18, 18))
    d = ImageDraw.Draw(sheet)
    title = ImageFont.truetype(r"C:\Windows\Fonts\STSONG.TTF", 64)
    label = ImageFont.truetype(r"C:\Windows\Fonts\Deng.ttf", 30)
    small = ImageFont.truetype(r"C:\Windows\Fonts\Deng.ttf", 22)
    d.text((90, 70), "主角的旁白 · 图标方向 02", font=title, fill=PAPER)
    d.text((90, 160), "声纹成句 / 句点 / 门缝 · 六稿", font=small, fill=(170, 160, 145))
    d.line([(90, 230), (W - 90, 230)], fill=(60, 55, 48), width=2)

    for i, (name, title_cn, desc, img) in enumerate(images):
        col, row = i % 3, i // 3
        x, y = 90 + col * 790, 290 + row * 760
        d.rectangle((x - 2, y - 2, x + 362, y + 362), outline=(72, 67, 58), width=2)
        sheet.paste(img.resize((360, 360), Image.LANCZOS), (x, y))
        d.text((x, y + 390), title_cn, font=label, fill=PAPER)
        d.text((x, y + 438), desc, font=small, fill=(170, 160, 145))
        d.text((x, y + 480), name.upper(), font=small, fill=GOLD)
        for j, size in enumerate((72, 48)):
            tx = x + 470 + j * 100
            sheet.paste(img.resize((size, size), Image.LANCZOS), (tx, y + 300))
            d.rectangle((tx - 1, y + 299, tx + size, y + 300 + size), outline=(72, 67, 58), width=1)
    d.text((90, H - 70), "小尺寸检查：72 / 48 px", font=small, fill=(130, 120, 108))
    return sheet


def main():
    rendered = []
    for name, title, desc, fn in SPECS:
        img = fn().resize((DISPLAY, DISPLAY), Image.LANCZOS)
        img.save(os.path.join(OUT, f"icon2-{name}.png"))
        rendered.append((name, title, desc, img))
    board(rendered).save(os.path.join(OUT, "icon-board-2.png"))
    print(os.path.join(OUT, "icon-board-2.png"))


if __name__ == "__main__":
    main()



