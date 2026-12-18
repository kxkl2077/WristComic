"""Generate launcher PNG fallbacks and a 512px store icon for WristComic."""
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
DOCS = ROOT / "docs"

INK = (11, 15, 26, 255)
ACCENT = (130, 177, 255, 255)
MINT = (94, 234, 212, 255)

DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def draw_icon(size: int, round_icon: bool) -> Image.Image:
    scale = size / 108.0
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)

    if round_icon:
        draw.ellipse((0, 0, size - 1, size - 1), fill=INK)
    else:
        radius = int(22 * scale)
        draw.rounded_rectangle((0, 0, size - 1, size - 1), radius=radius, fill=INK)

    panel = (
        24 * scale,
        26 * scale,
        84 * scale,
        82 * scale,
    )
    draw.rounded_rectangle(panel, radius=10 * scale, fill=ACCENT)

    # Left page.
    draw.rounded_rectangle(
        (33 * scale, 34 * scale, 53 * scale, 70 * scale),
        radius=4 * scale,
        fill=INK,
    )
    # Top-right panel.
    draw.rounded_rectangle(
        (58 * scale, 34 * scale, 75 * scale, 54 * scale),
        radius=4 * scale,
        fill=INK,
    )
    # Bottom-right panel.
    draw.rounded_rectangle(
        (58 * scale, 60 * scale, 75 * scale, 69 * scale),
        radius=3 * scale,
        fill=INK,
    )

    # Four-point spark.
    spark = [
        (82 * scale, 18 * scale),
        (84.5 * scale, 25.5 * scale),
        (92 * scale, 28 * scale),
        (84.5 * scale, 30.5 * scale),
        (82 * scale, 38 * scale),
        (79.5 * scale, 30.5 * scale),
        (72 * scale, 28 * scale),
        (79.5 * scale, 25.5 * scale),
    ]
    draw.polygon(spark, fill=MINT)
    return image


def main() -> None:
    for density, size in DENSITIES.items():
        folder = RES / f"mipmap-{density}"
        folder.mkdir(parents=True, exist_ok=True)
        draw_icon(size, round_icon=False).save(folder / "ic_launcher.png")
        draw_icon(size, round_icon=True).save(folder / "ic_launcher_round.png")

    DOCS.mkdir(parents=True, exist_ok=True)
    draw_icon(512, round_icon=False).save(DOCS / "icon-512.png")
    print("icons written")


if __name__ == "__main__":
    main()