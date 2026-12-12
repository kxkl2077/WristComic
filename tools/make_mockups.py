"""Render high-fidelity UI previews and a demo-page contact sheet.

The previews are mockups of the Compose layout, not emulator screenshots.
"""
from __future__ import annotations

from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[1]
DEMO = ROOT / "app" / "src" / "main" / "assets" / "demo"
DOCS = ROOT / "docs"
FONT_BOLD = r"C:\Windows\Fonts\msyhbd.ttc"
FONT_REG = r"C:\Windows\Fonts\msyh.ttc"

INK = (5, 6, 10)
SURFACE = (18, 20, 29)
SURFACE_HIGH = (29, 32, 43)
OUTLINE = (42, 46, 60)
AMBER = (255, 180, 84)
SKY = (127, 209, 255)
TEXT = (244, 239, 228)
MUTED = (154, 161, 178)


def font(size: int, bold: bool = False) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(FONT_BOLD if bold else FONT_REG, size, index=0)


def text(draw, xy, value, size, color, bold=False, anchor="la", spacing=4):
    draw.multiline_text(xy, value, font=font(size, bold), fill=color, anchor=anchor,
                        spacing=spacing, align="left")


def gradient(size, top, bottom):
    image = Image.new("RGB", (1, size[1]))
    draw = ImageDraw.Draw(image)
    for y in range(size[1]):
        t = y / max(1, size[1] - 1)
        draw.point((0, y), tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)))
    return image.resize(size)


def rounded_mask(size, radius):
    mask = Image.new("L", size, 0)
    ImageDraw.Draw(mask).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius=radius, fill=255)
    return mask


def pasted_cover(base, path, box, radius):
    cover = Image.open(path).convert("RGB")
    width, height = box[2] - box[0], box[3] - box[1]
    scale = max(width / cover.width, height / cover.height)
    cover = cover.resize((int(cover.width * scale + 0.5), int(cover.height * scale + 0.5)), Image.LANCZOS)
    left = (cover.width - width) // 2
    top = (cover.height - height) // 2
    cover = cover.crop((left, top, left + width, top + height))
    base.paste(cover, box[:2], rounded_mask((width, height), radius))


def watch(content: Image.Image, size: int = 1000) -> Image.Image:
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))

    shadow = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).ellipse(
        (size * 0.10, size * 0.13, size * 0.90, size * 0.93), fill=(0, 0, 0, 160)
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(size * 0.035))
    canvas.alpha_composite(shadow)

    draw = ImageDraw.Draw(canvas)
    draw.ellipse((size * 0.085, size * 0.075, size * 0.915, size * 0.905), fill=(24, 27, 35, 255))
    draw.ellipse((size * 0.10, size * 0.09, size * 0.90, size * 0.89), fill=(8, 9, 13, 255))
    draw.ellipse(
        (size * 0.105, size * 0.095, size * 0.895, size * 0.885),
        outline=(68, 74, 90, 255),
        width=max(2, size // 420),
    )

    inner = int(size * 0.80)
    content = content.resize((inner, inner), Image.LANCZOS).convert("RGBA")
    mask = Image.new("L", (inner, inner), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, inner - 1, inner - 1), fill=255)
    offset = (size - inner) // 2
    canvas.paste(content, (offset, offset), mask)
    return canvas


def card(draw, box, radius=40):
    draw.rounded_rectangle(box, radius=radius, fill=SURFACE, outline=OUTLINE, width=2)


def library_content() -> Image.Image:
    s = 980
    image = gradient((s, s), (11, 16, 32), (5, 6, 10)).convert("RGBA")
    draw = ImageDraw.Draw(image)
    text(draw, (200, 150), "18:10", 24, MUTED)
    text(draw, (196, 188), "腕上漫画", 76, TEXT, bold=True)
    text(draw, (200, 282), "2 本 · 完全离线", 25, MUTED)

    # Continue-reading card.
    card(draw, (150, 360, 830, 508))
    pasted_cover(image, DEMO / "001.png", (168, 376, 288, 492), 26)
    text(draw, (310, 384), "星尘快递员", 40, TEXT, bold=True)
    draw.rounded_rectangle((602, 390, 666, 422), radius=16, fill=AMBER)
    text(draw, (613, 395), "示例", 17, INK, bold=True)
    text(draw, (310, 438), "第 3 / 8 页 · 已读 38%", 22, MUTED)
    draw.rounded_rectangle((310, 476, 806, 484), radius=4, fill=OUTLINE)
    draw.rounded_rectangle((310, 476, 548, 484), radius=4, fill=AMBER)

    # Second card.
    card(draw, (150, 528, 830, 676))
    pasted_cover(image, DEMO / "007.png", (168, 544, 288, 660), 26)
    text(draw, (310, 552), "夜航", 40, TEXT, bold=True)
    text(draw, (310, 606), "24 页", 22, MUTED)
    draw.rounded_rectangle((310, 644, 806, 652), radius=4, fill=OUTLINE)

    # Import hint.
    draw.rounded_rectangle((180, 700, 800, 800), radius=30, fill=(18, 20, 29, 210), outline=OUTLINE, width=2)
    text(draw, (204, 712), "把漫画放进手表", 24, AMBER, bold=True)
    text(draw, (204, 750), "Android/data/com.wristcomic/files/Comics", 16, MUTED)
    text(draw, (204, 774), "支持 .cbz / .zip / 图片文件夹", 17, MUTED)

    # Bottom pills.
    labels = [("帮助", 274), ("设置", 434), ("刷新", 594)]
    for label, x in labels:
        draw.rounded_rectangle((x, 840, x + 112, 896), radius=28, fill=SURFACE, outline=OUTLINE, width=2)
        text(draw, (x + 56, 854), label, 22, TEXT, anchor="ma")
    text(draw, (490, 930), "本地离线 · 无广告", 18, (120, 127, 145), anchor="ma")
    return image


def reader_content() -> Image.Image:
    s = 980
    image = Image.new("RGBA", (s, s), (0, 0, 0, 255))
    page = Image.open(DEMO / "007.png").convert("RGB")
    scale = s / page.height
    page = page.resize((int(page.width * scale), s), Image.LANCZOS)
    image.paste(page, ((s - page.width) // 2, 0))

    overlay = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    draw = ImageDraw.Draw(overlay)

    # Top chrome.
    draw.rounded_rectangle((200, 150, 780, 240), radius=45, fill=(0, 0, 0, 208), outline=OUTLINE, width=2)
    draw.ellipse((212, 162, 268, 218), fill=SURFACE, outline=OUTLINE, width=2)
    draw.line((248, 178, 232, 190, 248, 202), fill=TEXT, width=4, joint="curve")
    text(draw, (286, 166), "星尘快递员", 24, TEXT, bold=True)
    text(draw, (286, 196), "第 7 / 8 页", 18, MUTED)

    # Bottom chrome.
    draw.rounded_rectangle((180, 700, 800, 840), radius=38, fill=(0, 0, 0, 210), outline=OUTLINE, width=2)
    draw.rounded_rectangle((216, 742, 764, 752), radius=5, fill=OUTLINE)
    draw.rounded_rectangle((216, 742, 686, 752), radius=5, fill=AMBER)
    draw.ellipse((666, 727, 708, 769), fill=TEXT)
    draw.ellipse((674, 735, 700, 761), fill=AMBER)
    text(draw, (218, 790), "轻点翻页 · 表冠", 18, MUTED)
    text(draw, (762, 790), "7/8", 18, TEXT, anchor="ra")

    image.alpha_composite(overlay)
    return image


def settings_content() -> Image.Image:
    s = 980
    image = gradient((s, s), (11, 16, 32), (5, 6, 10)).convert("RGBA")
    draw = ImageDraw.Draw(image)

    draw.ellipse((200, 170, 266, 236), fill=SURFACE, outline=OUTLINE, width=2)
    draw.line((242, 190, 224, 203, 242, 216), fill=TEXT, width=4, joint="curve")
    text(draw, (284, 172), "设置", 54, TEXT, bold=True)
    text(draw, (286, 232), "阅读体验", 20, MUTED)

    text(draw, (200, 300), "阅读", 18, MUTED)
    rows = [
        ("翻页方向", "从右到左 · 日漫模式", True),
        ("屏幕常亮", "阅读时保持亮屏", True),
        ("手势提示", "在阅读器底部显示操作提示", True),
    ]
    y = 334
    for title, subtitle, checked in rows:
        card(draw, (150, y, 830, y + 122), radius=34)
        text(draw, (178, y + 22), title, 30, TEXT, bold=True)
        text(draw, (178, y + 70), subtitle, 20, MUTED)
        draw.rounded_rectangle((714, y + 38, 798, y + 84), radius=23, fill=AMBER if checked else OUTLINE)
        knob_x = 768 if checked else 724
        draw.ellipse((knob_x, y + 44, knob_x + 34, y + 78), fill=INK if checked else MUTED)
        y += 136

    text(draw, (200, 730), "存储", 18, MUTED)
    card(draw, (200, 760, 800, 860), radius=30)
    text(draw, (226, 776), "漫画目录", 24, TEXT, bold=True)
    text(draw, (774, 780), "2 本", 18, AMBER, anchor="ra")
    text(draw, (226, 814), "/sdcard/Android/data/com.wristcomic/files/Comics", 15, MUTED)

    draw.rounded_rectangle((280, 878, 620, 930), radius=26, fill=SURFACE, outline=OUTLINE, width=2)
    text(draw, (300, 891), "清除全部阅读进度", 20, TEXT)
    text(draw, (490, 954), "腕上漫画 1.0 · 完全离线", 18, (120, 127, 145), anchor="ma")
    return image


def hero() -> Image.Image:
    width, height = 1800, 1200
    image = gradient((width, height), (10, 14, 28), (4, 5, 9)).convert("RGBA")
    draw = ImageDraw.Draw(image)

    for x, y, r, color in [
        (1100, 160, 3, (255, 244, 220, 180)),
        (1560, 240, 2, (127, 209, 255, 170)),
        (900, 900, 2, (255, 180, 84, 160)),
        (1250, 980, 3, (244, 239, 228, 130)),
        (760, 260, 2, (244, 239, 228, 120)),
    ]:
        draw.ellipse((x - r, y - r, x + r, y + r), fill=color)

    draw.ellipse((1050, 620, 1780, 1350), fill=(255, 244, 220, 12))
    draw.ellipse((1080, 650, 1750, 1320), fill=(20, 27, 51, 80))

    text(draw, (110, 170), "腕上漫画", 128, TEXT, bold=True)
    text(draw, (116, 330), "W R I S T   C O M I C", 26, AMBER)
    text(draw, (110, 402), "把整座漫画库，\n戴在手腕上。", 56, TEXT, spacing=16)
    for i, line in enumerate([
        "CBZ / ZIP / 图片文件夹，即拷即读",
        "双击缩放 · 拖动查看 · 表冠翻页",
        "本地离线 · 自动续读 · 支持日漫右翻",
    ]):
        y = 610 + i * 62
        draw.ellipse((114, y + 14, 126, y + 26), fill=AMBER if i == 0 else SKY)
        text(draw, (146, y), line, 28, (207, 211, 221))
    text(draw, (110, 1040), "Wear OS 3+  ·  Kotlin + Jetpack Compose", 22, (130, 137, 155))

    lib = watch(library_content(), 1000).resize((840, 840), Image.LANCZOS)
    rd = watch(reader_content(), 1000).resize((840, 840), Image.LANCZOS)
    image.alpha_composite(rd, (980, 250))
    image.alpha_composite(lib, (760, 420))

    text(draw, (1740, 1140), "UI 设计预览 · 非真机截图", 18, (110, 117, 135), anchor="ra")
    return image


def contact_sheet() -> Image.Image:
    pages = sorted(DEMO.glob("*.png"))
    columns, rows = 4, 2
    thumb_w, thumb_h = 360, 540
    margin, gap = 46, 28
    width = margin * 2 + columns * thumb_w + (columns - 1) * gap
    height = margin * 2 + 100 + rows * thumb_h + (rows - 1) * gap
    image = Image.new("RGBA", (width, height), (8, 11, 20, 255))
    draw = ImageDraw.Draw(image)
    text(draw, (margin, 34), "《星尘快递员》· 8 页内置示例", 38, TEXT, bold=True)
    text(draw, (margin, 86), "STARDUST COURIER  ·  DEMO COMIC", 18, AMBER)

    for index, path in enumerate(pages):
        row, column = divmod(index, columns)
        x = margin + column * (thumb_w + gap)
        y = margin + 100 + row * (thumb_h + gap)
        page = Image.open(path).convert("RGB").resize((thumb_w, thumb_h), Image.LANCZOS)
        image.paste(page, (x, y))
        draw.rounded_rectangle((x, y, x + thumb_w - 1, y + thumb_h - 1), radius=18,
                               outline=(52, 58, 74, 255), width=2)
        text(draw, (x + 12, y + thumb_h - 30), f"{index + 1:02d}", 18, (235, 230, 218))
    return image


def main() -> None:
    DOCS.mkdir(parents=True, exist_ok=True)
    watch(library_content(), 1200).save(DOCS / "preview-library.png")
    watch(reader_content(), 1200).save(DOCS / "preview-reader.png")
    watch(settings_content(), 1200).save(DOCS / "preview-settings.png")
    hero().save(DOCS / "preview-hero.png")
    contact_sheet().save(DOCS / "demo-pages.png")
    print("previews written to", DOCS)


if __name__ == "__main__":
    main()