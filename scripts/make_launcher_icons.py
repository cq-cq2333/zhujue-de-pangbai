from __future__ import annotations

import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
SOURCE = os.path.join(ROOT, "docs", "icons", "icon2-d1.png")

S = 2048
PAPER = (247, 242, 232)
INK = (32, 26, 20)
VERM = (150, 58, 44)


def draw_art(transparent: bool) -> Image.Image:
    mode = "RGBA" if transparent else "RGB"
    bg = (0, 0, 0, 0) if transparent else PAPER
    img = Image.new(mode, (S, S), bg)
    d = ImageDraw.Draw(img)
    heights = [340, 600, 880, 560, 720]
    xs = [360, 500, 640, 780, 920]
    for i, (x, h) in enumerate(zip(xs, heights)):
        color = VERM if i == 2 else INK
        d.rounded_rectangle((x, 1024 - h // 2, x + 90, 1024 + h // 2), radius=45, fill=color)
    d.rounded_rectangle((1030, 978, 1450, 1070), radius=46, fill=INK)
    d.ellipse((1490, 880, 1780, 1170), fill=VERM)
    return img


def centered(transparent: bool) -> Image.Image:
    art = draw_art(True)
    box = art.getbbox()
    crop = art.crop(box)
    if transparent:
        canvas = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        canvas.paste(crop, ((S - crop.width) // 2, (S - crop.height) // 2), crop)
    else:
        canvas = Image.new("RGB", (S, S), PAPER)
        canvas.paste(crop, ((S - crop.width) // 2, (S - crop.height) // 2), crop)
    return canvas


def foreground(size: int) -> Image.Image:
    art = centered(True)
    scale = 0.72
    inner = art.resize((int(S * scale), int(S * scale)), Image.LANCZOS)
    canvas = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    canvas.paste(inner, ((S - inner.width) // 2, (S - inner.height) // 2))
    return canvas.resize((size, size), Image.LANCZOS)


def legacy(size: int) -> Image.Image:
    art = draw_art(True)
    crop = art.crop(art.getbbox())
    factor = min(S * 0.75 / crop.width, S * 0.75 / crop.height)
    inner = crop.resize((int(crop.width * factor), int(crop.height * factor)), Image.LANCZOS)
    canvas = Image.new("RGB", (S, S), PAPER)
    canvas.paste(inner, ((S - inner.width) // 2, (S - inner.height) // 2), inner)
    return canvas.resize((size, size), Image.LANCZOS)


def main():
    densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
    for name, mult in densities.items():
        folder = os.path.join(RES, f"mipmap-{name}")
        os.makedirs(folder, exist_ok=True)
        size = int(48 * mult)
        legacy(size).save(os.path.join(folder, "ic_launcher.png"))
        legacy(size).save(os.path.join(folder, "ic_launcher_round.png"))
        foreground(int(108 * mult)).save(os.path.join(folder, "ic_launcher_foreground.png"))
    print("icons written")


if __name__ == "__main__":
    main()



