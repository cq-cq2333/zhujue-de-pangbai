from __future__ import annotations

import math
import os
import subprocess
import sys
import wave

import imageio_ffmpeg
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageOps

sys.path.insert(0, os.path.dirname(__file__))
import make_ask_video as b  # 复用手机框、首页截图、问问示意与字幕工具

W, H, FPS, DUR = 1080, 1920, 30, 68
OUT_DIR = os.path.join(b.ROOT, "docs", "video")
os.makedirs(OUT_DIR, exist_ok=True)

PAPER = (247, 242, 232)
PAPER_INK = (32, 26, 20)
PAPER_SEC = (104, 92, 79)
PAPER_RULE = (223, 210, 190)
VERMILION = (150, 58, 44)
DARK = (10, 12, 11)


def detail_screen() -> Image.Image:
    src = Image.open(os.path.join(b.ROOT, "docs", "redesign", "accept-detail.png")).convert("RGB")
    src = src.crop((0, 105, 1080, 2340))
    screen = Image.new("RGB", (780, 1460), b.BG)
    fit = ImageOps.contain(src, (780, 1460), method=Image.LANCZOS)
    screen.paste(fit, ((780 - fit.width) // 2, (1460 - fit.height) // 2))
    return screen


def record_screen(t: float) -> Image.Image:
    s = Image.new("RGB", (780, 1460), PAPER)
    d = ImageDraw.Draw(s)
    d.text((34, 36), "记录", font=b.font(b.STSONG, 40), fill=PAPER_INK)
    d.text((640, 46), "11·27", font=b.font(b.DENG, 16), fill=PAPER_SEC)
    d.line([(34, 104), (746, 104)], fill=PAPER_RULE, width=1)
    d.text((34, 128), "尚未开始记录", font=b.font(b.DENG, 17), fill=PAPER_SEC)

    # 麦克风圆 + 波形
    cx, cy = 390, 388
    d.ellipse((cx - 108, cy - 108, cx + 108, cy + 108), fill=VERMILION)
    d.rounded_rectangle((cx - 16, cy - 56, cx + 16, cy + 12), radius=16, fill=PAPER)
    d.arc((cx - 38, cy - 14, cx + 38, cy + 58), 0, 180, fill=PAPER, width=7)
    d.line([(cx, cy + 58), (cx, cy + 82)], fill=PAPER, width=7)

    bars = 34
    for i in range(bars):
        x = 114 + i * 16
        amp = 10 + 30 * abs(math.sin(t * 3.2 + i * 0.55)) + 16 * abs(math.sin(t * 6.1 + i))
        d.rounded_rectangle((x, 560 - amp, x + 7, 560 + amp), radius=3, fill=VERMILION)

    d.rounded_rectangle((270, 640, 510, 702), radius=31, fill=VERMILION)
    d.text((338, 656), "暂停", font=b.font(b.DENG, 22), fill=PAPER)
    d.text((34, 760), "本机转写 · 不上传声音", font=b.font(b.DENG, 16), fill=PAPER_SEC)

    # 转写卡
    d.rounded_rectangle((24, 830, 756, 1130), radius=16, fill=(255, 252, 246), outline=PAPER_RULE, width=1)
    d.text((48, 852), "转写", font=b.font(b.DENG, 15), fill=VERMILION)
    d.text((48, 892), "今天下班雨特别大，", font=b.font(b.STSONG, 27), fill=PAPER_INK)
    d.text((48, 942), "我在楼下站了十分钟。", font=b.font(b.STSONG, 27), fill=PAPER_INK)
    d.text((48, 1040), "16:42 · 主角", font=b.font(b.DENG, 15), fill=PAPER_SEC)

    d.text((34, 1190), "手记", font=b.font(b.DENG, 17), fill=PAPER_SEC)
    d.text((190, 1190), "保留原音 · 关", font=b.font(b.DENG, 17), fill=PAPER_SEC)
    d.line([(34, 1240), (746, 1240)], fill=PAPER_RULE, width=1)
    d.text((34, 1280), "素材会按天收进时间轴", font=b.font(b.DENG, 16), fill=PAPER_SEC)
    return s


def home_screen() -> Image.Image:
    src = Image.open(os.path.join(b.ROOT, "docs", "redesign", "accept-home.png")).convert("RGB")
    src = src.crop((0, 105, 1080, 2340))
    screen = Image.new("RGB", (780, 1460), b.BG)
    fit = ImageOps.contain(src, (780, 1460), method=Image.LANCZOS)
    screen.paste(fit, ((780 - fit.width) // 2, (1460 - fit.height) // 2))
    return screen


def style_card(t: float, start: float, end: float, name: str, quote: str, accent) -> Image.Image:
    a = int(255 * min(b.fade(t, start, 0.5), 1 - b.fade(t, end - 0.4, 0.4)))
    img = Image.new("RGBA", (W, H), b.BG + (255,))
    d = ImageDraw.Draw(img)
    if a <= 0:
        return img.convert("RGB")
    d.line([(90, 700), (170, 700)], fill=accent + (a,), width=3)
    d.text((90, 740), name, font=b.font(b.DENG, 22), fill=accent + (a,))
    lines = b.wrap(d, quote, b.font(b.STSONG, 52), 880)
    y = 820
    for line in lines:
        d.text((90, y), line, font=b.font(b.STSONG, 52), fill=b.INK + (a,))
        y += 92
    d.text((90, y + 50), "同一件事，换一种写法。", font=b.font(b.STSONG, 28), fill=b.SEC + (a,))
    return img.convert("RGB")


def theme_card(name: str, sub: str, path: str, t: float) -> Image.Image:
    src = Image.open(os.path.join(b.ROOT, "docs", "redesign", path)).convert("RGB")
    src = src.crop((0, 105, 1080, 2340))
    fit = ImageOps.contain(src, (W, H), method=Image.LANCZOS)
    img = Image.new("RGBA", (W, H), b.BG + (255,))
    img.paste(fit, ((W - fit.width) // 2, (H - fit.height) // 2))
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rectangle((0, 1500, W, H), fill=(0, 0, 0, 150))
    d.line([(90, 1560), (170, 1560)], fill=b.GOLD + (255,), width=3)
    d.text((90, 1600), name, font=b.font(b.STSONG, 44), fill=b.INK)
    d.text((90, 1666), sub, font=b.font(b.DENG, 18), fill=b.SEC)
    img.alpha_composite(layer)
    return img.convert("RGB")


def privacy_card(t: float) -> Image.Image:
    img = Image.new("RGBA", (W, H), b.BG + (255,))
    d = ImageDraw.Draw(img)
    b.tracked(d, 90, 600, "留在本机", b.font(b.DENG, 20), b.GOLD, 7)
    d.text((90, 650), "有些东西，", font=b.font(b.STSONG, 54), fill=b.INK)
    d.text((90, 720), "不需要上云。", font=b.font(b.STSONG, 54), fill=b.INK)
    rows = [("转写", "在本机完成"), ("声纹", "只存本机"), ("API Key", "加密保存")]
    y = 900
    for label, value in rows:
        d.line([(90, y + 58), (990, y + 58)], fill=b.RULE, width=1)
        d.text((90, y), label, font=b.font(b.DENG, 22), fill=b.GOLD)
        d.text((360, y), value, font=b.font(b.STSONG, 28), fill=b.INK)
        y += 96
    d.text((90, 1240), "成章与问答，用你自己的模型；", font=b.font(b.STSONG, 26), fill=b.SEC)
    d.text((90, 1290), "只有达到成章条件的相关素材会发送。", font=b.font(b.STSONG, 26), fill=b.SEC)
    d.text((90, 1440), "朋友版 · 模型内置 · 安装即用", font=b.font(b.DENG, 19), fill=b.GOLD)
    return img.convert("RGB")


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
        start = i * seg
        if start >= DUR:
            break
        m = (t >= start) & (t < start + seg + 1.2)
        tt = t[m] - start
        env = np.minimum(1.0, tt / 1.4) * np.exp(-np.maximum(0, tt - seg) / 0.6)
        for k, freq in enumerate(chords[i % 4]):
            for h, gain in ((1, 0.55), (2, 0.16), (3, 0.06)):
                mix[m] += env * gain * np.sin(2 * math.pi * freq * h * tt + k * 0.7) * 0.05
    for i in range(16):
        start = 2.0 + i * 4.0
        if start >= DUR:
            break
        m = (t >= start) & (t < start + 2.2)
        tt = t[m] - start
        env = np.exp(-tt / 0.9) * np.minimum(1.0, tt / 0.02)
        freq = [440.0, 523.25, 587.33, 659.25, 783.99][(i * 3) % 5]
        mix[m] += env * (np.sin(2 * math.pi * freq * tt) + 0.3 * np.sin(4 * math.pi * freq * tt)) * 0.03
    mix += np.random.default_rng(9).normal(0, 0.0015, n)
    mix *= np.minimum(1.0, t / 2.5) * np.minimum(1.0, (DUR - t) / 4.0)
    mix = mix / (np.max(np.abs(mix)) + 1e-9) * 0.30
    stereo = np.stack([mix, np.roll(mix, 53)], axis=1)
    pcm = (stereo * 32767).astype(np.int16)
    with wave.open(path, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes(pcm.tobytes())


def frame(t: float) -> Image.Image:
    if t < 4:
        img = Image.new("RGBA", (W, H), b.BG + (255,))
        d = ImageDraw.Draw(img)
        a = int(255 * min(b.fade(t, 0.3, 0.8), 1 - b.fade(t, 3.5, 0.45)))
        b.tracked(d, 90, 760, "主角的旁白", b.font(b.DENG, 20), b.GOLD, 8, a)
        d.text((90, 820), "把一天，", font=b.font(b.STSONG, 72), fill=b.INK + (a,))
        d.text((90, 920), "写成小说。", font=b.font(b.STSONG, 72), fill=b.INK + (a,))
        d.line([(90, 1050), (230, 1050)], fill=b.GOLD + (a,), width=2)
        d.text((90, 1100), "记录 · 转写 · 成章 · 阅读", font=b.font(b.DENG, 20), fill=b.SEC + (a,))
        return img.convert("RGB")

    if t < 10:
        img = b.canvas()
        d = ImageDraw.Draw(img)
        a = int(255 * b.fade(t, 4, 0.6))
        b.tracked(d, 90, 140, "01 / 把一天收进来", b.font(b.DENG, 18), b.GOLD, 6, a)
        d.line([(90, 196), (990, 196)], fill=b.RULE + (a,), width=1)
        b.phone(img, home_screen(), 150, 250)
        b.subtitle(img, t, 4.6, 9.6, "你说的话，会被收进一条时间轴。")
        return img.convert("RGB")

    if t < 18:
        img = b.canvas()
        d = ImageDraw.Draw(img)
        a = int(255 * b.fade(t, 10, 0.6))
        b.tracked(d, 90, 140, "02 / 记录", b.font(b.DENG, 18), b.GOLD, 6, a)
        d.line([(90, 196), (990, 196)], fill=b.RULE + (a,), width=1)
        b.phone(img, record_screen(t), 150, 250)
        b.subtitle(img, t, 10.6, 14.2, "你正常生活，app 后台录制你一天的故事。")
        b.subtitle(img, t, 14.4, 17.6, "转写在本机完成，声音不出手机。")
        return img.convert("RGB")

    if t < 26:
        img = b.canvas()
        d = ImageDraw.Draw(img)
        a = int(255 * b.fade(t, 18, 0.6))
        b.tracked(d, 90, 140, "03 / 成章", b.font(b.DENG, 18), b.GOLD, 6, a)
        d.line([(90, 196), (990, 196)], fill=b.RULE + (a,), width=1)
        b.phone(img, detail_screen() if t >= 21.5 else home_screen(), 150, 250)
        b.subtitle(img, t, 18.6, 21.2, "值得记住的事，会被攒成一篇。")
        b.subtitle(img, t, 21.6, 25.6, "主角是你，叙述者是另一个人。")
        return img.convert("RGB")

    if t < 38:
        if t < 27.6:
            return style_card(t, 26.0, 27.6, "玄幻", "那一夜，山门外的雪停了。", b.GOLD)
        if t < 29.2:
            return style_card(t, 27.6, 29.2, "视奸", "你锁门的时候，我已经在楼下了。", (217, 72, 31))
        if t < 30.8:
            return style_card(t, 29.2, 30.8, "玛丽苏", "人家今天不想上班嘛。", (224, 92, 140))
        if t < 32.4:
            return style_card(t, 30.8, 32.4, "鼠鼠", "鼠鼠我呀，今天又没敢在群里说话。", (169, 139, 90))
        img = Image.new("RGBA", (W, H), b.BG + (255,))
        d = ImageDraw.Draw(img)
        b.tracked(d, 90, 620, "七种文体", b.font(b.DENG, 20), b.GOLD, 7)
        names = ["玄幻", "克苏鲁", "都市异能", "名人自传", "玛丽苏", "鼠鼠", "视奸"]
        y = 700
        for n in names:
            d.text((90, y), n, font=b.font(b.STSONG, 46), fill=b.INK)
            y += 68
        b.subtitle(img, t, 32.8, 37.4, "每种文体，都有自己的口吻和样章。")
        return img.convert("RGB")

    if t < 46:
        cuts = [
            ("青玉 · 玄幻", "菱形节点", "theme-xuanhuan.png"),
            ("深渊 · 克苏鲁", "螺旋节点", "theme-cthulhu.png"),
            ("糖霜 · 玛丽苏", "闪片节点", "theme-favorite.png"),
            ("墙角 · 鼠鼠", "种子节点", "theme-rat.png"),
        ]
        idx = min(3, int((t - 38) / 2.0))
        img = theme_card(cuts[idx][0], cuts[idx][1], cuts[idx][2], t).convert("RGBA")
        d = ImageDraw.Draw(img)
        b.subtitle(img, t, 38.4, 45.4, "每种文体，一套界面。")
        return img.convert("RGB")

    if t < 54:
        img = b.canvas()
        d = ImageDraw.Draw(img)
        a = int(255 * b.fade(t, 46, 0.6))
        b.tracked(d, 90, 140, "04 / 问问", b.font(b.DENG, 18), b.GOLD, 6, a)
        d.line([(90, 196), (990, 196)], fill=b.RULE + (a,), width=1)
        b.phone(img, b.mock_ask(t - 33.0), 150, 250)
        b.subtitle(img, t, 46.6, 53.4, "忘了哪天说的，直接问。答案带出处。")
        return img.convert("RGB")

    if t < 62:
        img = privacy_card(t).convert("RGBA")
        b.subtitle(img, t, 54.6, 61.2, "你填自己的 Key；转写与声纹留在本机。")
        return img.convert("RGB")

    img = Image.new("RGBA", (W, H), DARK + (255,))
    d = ImageDraw.Draw(img)
    a = int(255 * b.fade(t, 62.2, 0.9))
    b.tracked(d, 90, 720, "主角的旁白", b.font(b.DENG, 20), b.GOLD, 8, a)
    d.text((90, 780), "把日子，", font=b.font(b.STSONG, 72), fill=b.INK + (a,))
    d.text((90, 880), "写成你的故事。", font=b.font(b.STSONG, 72), fill=b.INK + (a,))
    d.line([(90, 1010), (240, 1010)], fill=b.GOLD + (a,), width=2)
    d.text((90, 1060), "安装包：GitHub Releases", font=b.font(b.DENG, 20), fill=b.SEC + (a,))
    d.text((90, 1600), "界面示意 · 合成素材", font=b.font(b.DENG, 17), fill=b.SEC + (a,))
    return img.convert("RGB")


def main() -> None:
    bgm = os.path.join(OUT_DIR, "app-intro-bgm.wav")
    build_bgm(bgm)
    out = os.path.join(OUT_DIR, "app-intro.mp4")
    ffmpeg = imageio_ffmpeg.get_ffmpeg_exe()
    cmd = [
        ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-",
        "-i", bgm,
        "-c:v", "libx264", "-preset", "medium", "-crf", "20", "-pix_fmt", "yuv420p",
        "-c:a", "aac", "-b:a", "160k", "-shortest", "-movflags", "+faststart", out,
    ]
    proc = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    poster_at = 9 * FPS
    try:
        for i in range(FPS * DUR):
            im = frame(i / FPS)
            if i == poster_at:
                im.save(os.path.join(OUT_DIR, "app-intro-poster.png"))
            proc.stdin.write(im.tobytes())
    finally:
        proc.stdin.close()
        proc.wait()
    print(out)


if __name__ == "__main__":
    main()







