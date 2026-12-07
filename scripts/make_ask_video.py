from __future__ import annotations

import math
import os
import subprocess
import wave

import imageio_ffmpeg
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageOps

W, H, FPS, DUR = 1080, 1920, 30, 45
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT_DIR = os.path.join(ROOT, "docs", "video")
os.makedirs(OUT_DIR, exist_ok=True)

BG = (15, 23, 19)
SURF = (23, 34, 28)
INK = (237, 231, 214)
SEC = (169, 184, 168)
GOLD = (201, 164, 90)
RULE = (43, 59, 49)
BLACK = (8, 10, 9)

STSONG = r"C:\Windows\Fonts\STSONG.TTF"
STKAITI = r"C:\Windows\Fonts\STKAITI.TTF"
DENG = r"C:\Windows\Fonts\Deng.ttf"


def font(path: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(path, size)


TITLE = font(STSONG, 68)
TITLE_S = font(STSONG, 50)
BODY = font(STSONG, 30)
BODY_S = font(STSONG, 26)
LABEL = font(DENG, 20)
SMALL = font(DENG, 17)
SUB = font(STSONG, 37)
Q_BIG = font(STSONG, 56)


def clamp(x: float, lo: float = 0.0, hi: float = 1.0) -> float:
    return max(lo, min(hi, x))


def ease(x: float) -> float:
    x = clamp(x)
    return 1 - (1 - x) ** 3


def fade(t: float, start: float, dur: float = 0.5) -> float:
    return clamp((t - start) / dur)


def canvas() -> Image.Image:
    return Image.new("RGBA", (W, H), BG + (255,))


def tracked(draw: ImageDraw.ImageDraw, x: int, y: int, text: str, f, fill, tracking=5, alpha=255):
    for ch in text:
        draw.text((x, y), ch, font=f, fill=fill + (alpha,))
        x += int(draw.textlength(ch, font=f)) + tracking
    return x


def wrap(draw: ImageDraw.ImageDraw, text: str, f, width: int) -> list[str]:
    lines, cur = [], ""
    for ch in text:
        if ch == "\n":
            lines.append(cur)
            cur = ""
            continue
        if draw.textlength(cur + ch, font=f) <= width:
            cur += ch
        else:
            lines.append(cur)
            cur = ch
    if cur:
        lines.append(cur)
    return lines


def para(draw, x, y, text, f, fill, width, line_h, alpha=255):
    for line in wrap(draw, text, f, width):
        draw.text((x, y), line, font=f, fill=fill + (alpha,))
        y += line_h
    return y


def subtitle(img: Image.Image, t: float, start: float, end: float, text: str, color=INK):
    if not (start <= t <= end):
        return
    a = int(255 * min(fade(t, start, 0.45), 1 - fade(t, end - 0.45, 0.45)))
    if a <= 0:
        return
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    lines = wrap(d, text, SUB, 900)
    total = len(lines) * 52
    y = 1800 - total
    d.line([(90, y - 22), (190, y - 22)], fill=GOLD + (a,), width=2)
    for line in lines:
        d.text((90, y), line, font=SUB, fill=color + (a,))
        y += 52
    img.alpha_composite(layer)


def phone(img: Image.Image, screen: Image.Image, x=150, y=250, w=780, h=1460):
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle((x - 12, y - 12, x + w + 12, y + h + 12), radius=52, fill=(0, 0, 0, 70))
    d.rounded_rectangle((x - 12, y - 12, x + w + 12, y + h + 12), radius=52, outline=RULE + (255,), width=2)
    if screen.size != (w, h):
        screen = ImageOps.fit(screen.convert("RGB"), (w, h), method=Image.LANCZOS)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, w, h), radius=38, fill=255)
    img.paste(screen.convert("RGB"), (x, y), mask)


def home_screen() -> Image.Image:
    src = Image.open(os.path.join(ROOT, "docs", "redesign", "accept-home.png")).convert("RGB")
    src = src.crop((0, 105, 1080, 2340))
    screen = Image.new("RGB", (780, 1460), BG)
    fit = ImageOps.contain(src, (780, 1460), method=Image.LANCZOS)
    screen.paste(fit, ((780 - fit.width) // 2, (1460 - fit.height) // 2))
    return screen


def mock_ask(t: float) -> Image.Image:
    s = Image.new("RGB", (780, 1460), BG)
    d = ImageDraw.Draw(s)
    tracked(d, 34, 38, "问问", font(DENG, 16), GOLD, 5)
    d.text((34, 64), "问问这一天", font=font(STSONG, 38), fill=INK)
    d.text((700, 40), "11·27", font=font(DENG, 16), fill=SEC)
    d.line([(34, 122), (746, 122)], fill=RULE, width=1)

    # 日期
    d.rounded_rectangle((34, 150, 300, 200), radius=25, outline=RULE, width=1)
    d.text((54, 160), "11月27日 · 周五", font=font(DENG, 18), fill=SEC)

    # 问题卡
    d.rounded_rectangle((24, 226, 756, 452), radius=20, fill=SURF, outline=RULE, width=1)
    tracked(d, 48, 248, "你问", font(DENG, 15), GOLD, 4)
    q = "今天下午，我为什么没去成书店？"
    n = int(clamp((t - 12.0) / 3.0) * len(q))
    para(d, 48, 288, q[:n], font(STSONG, 29), INK, 650, 44)
    if 12.0 <= t <= 15.2 and int(t * 3) % 2 == 0:
        lines = wrap(d, q[:n], font(STSONG, 29), 650)
        last = lines[-1] if lines else ""
        cx = 48 + int(d.textlength(last, font=font(STSONG, 29)))
        cy = 288 + max(0, len(lines) - 1) * 44
        d.line([(cx + 3, cy + 4), (cx + 3, cy + 36)], fill=GOLD, width=2)

    # 回答卡
    if t >= 15.6:
        a = int(255 * fade(t, 15.6, 0.6))
        layer = Image.new("RGBA", s.size, (0, 0, 0, 0))
        dd = ImageDraw.Draw(layer)
        dd.rounded_rectangle((24, 476, 756, 760), radius=20, fill=SURF + (255,), outline=RULE + (255,), width=1)
        tracked(dd, 48, 498, "回答", font(DENG, 15), GOLD, 4, a)
        body = "下午你原本要去书店，出门前接到同事电话，临时改了路线；雨停后，你在楼下便利店买了伞，慢慢走回家。"
        para(dd, 48, 540, body, font(STSONG, 27), INK, 660, 44, a)
        s = Image.alpha_composite(s.convert("RGBA"), layer).convert("RGB")
        d = ImageDraw.Draw(s)

    # 出处
    if t >= 20.2:
        a = int(255 * fade(t, 20.2, 0.6))
        layer = Image.new("RGBA", s.size, (0, 0, 0, 0))
        dd = ImageDraw.Draw(layer)
        tracked(dd, 34, 790, "出处", font(DENG, 15), GOLD, 4, a)
        for i, txt in enumerate(["11·27 14:20 · 转写", "11·27 15:05 · 手记"]):
            yy = 828 + i * 58
            dd.rounded_rectangle((34, yy, 470, yy + 44), radius=22, outline=GOLD + (int(a * 0.7),), width=1)
            dd.text((52, yy + 10), txt, font=font(DENG, 17), fill=INK + (a,))
        s = Image.alpha_composite(s.convert("RGBA"), layer).convert("RGB")
        d = ImageDraw.Draw(s)

    # 接着问
    d.rounded_rectangle((24, 1180, 756, 1272), radius=26, fill=SURF, outline=RULE, width=1)
    d.text((48, 1208), "接着问：今天最想记住什么？", font=font(DENG, 17), fill=SEC)
    d.ellipse((688, 1196, 736, 1244), fill=GOLD)
    d.line([(704, 1220), (722, 1220)], fill=BG, width=2)
    d.line([(718, 1214), (722, 1220)], fill=BG, width=2)
    d.line([(718, 1226), (722, 1220)], fill=BG, width=2)

    d.text((34, 1360), "只依据素材回答 · 可点回原文", font=font(DENG, 15), fill=SEC)
    return s


def source_screen(t: float) -> Image.Image:
    s = Image.new("RGB", (780, 1460), BG)
    d = ImageDraw.Draw(s)
    tracked(d, 34, 38, "出处", font(DENG, 16), GOLD, 5)
    d.text((34, 64), "11月27日 下午", font=font(STSONG, 38), fill=INK)
    d.text((650, 40), "2 条", font=font(DENG, 16), fill=SEC)
    d.line([(34, 122), (746, 122)], fill=RULE, width=1)

    blocks = [
        ("14:20 · 转写", "下午本来要去书店，出门前接了个电话，临时改了路线。"),
        ("15:05 · 手记", "雨停了，在楼下便利店买了把伞，走回家。"),
    ]
    y = 170
    for label, text in blocks:
        d.rounded_rectangle((24, y, 756, y + 270), radius=18, fill=SURF, outline=RULE, width=1)
        d.text((48, y + 24), label, font=font(DENG, 17), fill=GOLD)
        para(d, 48, y + 76, text, font(STSONG, 26), INK, 650, 44)
        y += 300

    d.line([(48, 830), (300, 830)], fill=GOLD, width=2)
    d.text((48, 856), "回答里的每个细节，", font=font(STSONG, 27), fill=SEC)
    d.text((48, 900), "都能点回这里。", font=font(STSONG, 27), fill=SEC)
    return s


def build_bgm(path: str) -> None:
    sr = 44100
    n = sr * DUR
    t = np.arange(n) / sr
    mix = np.zeros(n, dtype=np.float64)
    chords = [
        [110.0, 130.81, 164.81, 196.0],
        [87.31, 110.0, 130.81, 164.81],
        [130.81, 164.81, 196.0, 246.94],
        [98.0, 123.47, 146.83, 196.0],
    ]
    seg = 4.0
    for i in range(int(DUR / seg) + 1):
        f = chords[i % 4]
        start = i * seg
        if start >= DUR:
            break
        m = t >= start
        m &= t < start + seg + 1.2
        tt = t[m] - start
        env = np.minimum(1.0, tt / 1.4) * np.exp(-np.maximum(0, tt - seg) / 0.6)
        for k, freq in enumerate(f):
            for h, w in ((1, 0.55), (2, 0.16), (3, 0.06)):
                mix[m] += env * w * np.sin(2 * math.pi * freq * h * tt + k * 0.7) * 0.055
    # 稀疏旋律
    pent = [440.0, 523.25, 587.33, 659.25, 783.99]
    for i in range(10):
        start = 2.0 + i * 4.0
        if start >= DUR:
            break
        m = (t >= start) & (t < start + 2.2)
        tt = t[m] - start
        env = np.exp(-tt / 0.9) * np.minimum(1.0, tt / 0.02)
        f = pent[(i * 3) % len(pent)]
        mix[m] += env * (np.sin(2 * math.pi * f * tt) + 0.3 * np.sin(2 * math.pi * f * 2 * tt)) * 0.035
    # 底噪
    rng = np.random.default_rng(7)
    mix += rng.normal(0, 0.0016, n)
    # 淡入淡出
    mix *= np.minimum(1.0, t / 2.5)
    mix *= np.minimum(1.0, (DUR - t) / 4.0)
    mix = mix / (np.max(np.abs(mix)) + 1e-9) * 0.32
    stereo = np.stack([mix, np.roll(mix, 37)], axis=1)
    pcm = (stereo * 32767).astype(np.int16)
    with wave.open(path, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes(pcm.tobytes())


def frame(t: float) -> Image.Image:
    img = canvas()
    d = ImageDraw.Draw(img)

    if t < 4.0:
        a = int(255 * min(fade(t, 0.35, 0.8), 1 - fade(t, 3.5, 0.45)))
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
        dd = ImageDraw.Draw(layer)
        tracked(dd, 90, 760, "问问这一天", font(DENG, 20), GOLD, 7, a)
        dd.text((90, 820), "今天，", font=TITLE, fill=INK + (a,))
        dd.text((90, 910), "到底发生了什么？", font=TITLE, fill=INK + (a,))
        dd.line([(90, 1030), (220, 1030)], fill=GOLD + (a,), width=2)
        dd.text((90, 1080), "不用翻记录。问它。", font=font(STSONG, 30), fill=SEC + (a,))
        img.alpha_composite(layer)

    elif t < 11.0:
        a = int(255 * fade(t, 4.0, 0.6))
        layer = Image.new("RGBA", img.size, (0, 0, 0, int(255 - a)))
        img.alpha_composite(layer)
        tracked(d, 90, 140, "01 / 时间轴", font(DENG, 18), GOLD, 6, a)
        d.line([(90, 196), (990, 196)], fill=RULE + (a,), width=1)
        phone(img, home_screen(), 150, 250)
        subtitle(img, t, 5.0, 10.5, "一天的事，都在这条时间轴里。")

    elif t < 27.0:
        a = int(255 * fade(t, 11.0, 0.6))
        layer = Image.new("RGBA", img.size, (0, 0, 0, int(255 - a)))
        img.alpha_composite(layer)
        tracked(d, 90, 140, "02 / 问问", font(DENG, 18), GOLD, 6, a)
        d.line([(90, 196), (990, 196)], fill=RULE + (a,), width=1)
        phone(img, mock_ask(t), 150, 250)
        subtitle(img, t, 11.6, 21.0, "问这一天的具体事，不用翻记录。")
        subtitle(img, t, 21.2, 26.6, "答案带出处，点开就是原文。")

    elif t < 34.0:
        a = int(255 * fade(t, 27.0, 0.6))
        layer = Image.new("RGBA", img.size, (0, 0, 0, int(255 - a)))
        img.alpha_composite(layer)
        tracked(d, 90, 140, "03 / 出处", font(DENG, 18), GOLD, 6, a)
        d.line([(90, 196), (990, 196)], fill=RULE + (a,), width=1)
        phone(img, source_screen(t), 150, 250)
        subtitle(img, t, 27.8, 33.5, "回答只依据素材。每一个细节，都能查。")

    elif t < 39.0:
        idx = 0 if t < 35.4 else (1 if t < 37.2 else 2)
        qs = ["今天，发生了什么？", "下午为什么没去成书店？", "那天我到底在烦什么？"]
        labels = ["问今天", "问细节", "问前因后果"]
        bg = [BG, SURF, BG][idx]
        img = Image.new("RGBA", (W, H), bg + (255,))
        d = ImageDraw.Draw(img)
        tracked(d, 90, 700, "可以这样问", font(DENG, 18), GOLD, 7)
        lines = wrap(d, qs[idx], Q_BIG, 880)
        y = 800
        for line in lines:
            d.text((90, y), line, font=Q_BIG, fill=INK)
            y += 84
        d.text((90, y + 40), labels[idx], font=font(STSONG, 28), fill=SEC)
        d.line([(90, y + 110), (220, y + 110)], fill=GOLD, width=2)
        subtitle(img, t, 34.2, 38.6, "按天问，问细节，也问前因后果。")

    else:
        a = int(255 * fade(t, 39.2, 0.9))
        layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
        dd = ImageDraw.Draw(layer)
        tracked(dd, 90, 740, "主角的旁白", font(DENG, 20), GOLD, 8, a)
        dd.text((90, 800), "问问这一天", font=font(STSONG, 76), fill=INK + (a,))
        dd.line([(90, 930), (250, 930)], fill=GOLD + (a,), width=2)
        dd.text((90, 975), "问具体的事，得到有出处的回答。", font=font(STSONG, 30), fill=SEC + (a,))
        dd.text((90, 1600), "界面示意 · 合成素材", font=font(DENG, 17), fill=SEC + (a,))
        img.alpha_composite(layer)

    return img.convert("RGB")


def main() -> None:
    bgm = os.path.join(OUT_DIR, "ask-day-bgm.wav")
    build_bgm(bgm)
    out = os.path.join(OUT_DIR, "ask-day.mp4")
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    cmd = [
        ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
        "-i", bgm,
        "-c:v", "libx264", "-preset", "medium", "-crf", "20", "-pix_fmt", "yuv420p",
        "-c:a", "aac", "-b:a", "160k", "-shortest", "-movflags", "+faststart", out,
    ]
    proc = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    total = FPS * DUR
    poster_at = 24 * FPS
    try:
        for i in range(total):
            im = frame(i / FPS)
            if i == poster_at:
                im.save(os.path.join(OUT_DIR, "ask-day-poster.png"))
            proc.stdin.write(im.tobytes())
    finally:
        proc.stdin.close()
        proc.wait()
    print(out)


if __name__ == "__main__":
    main()

