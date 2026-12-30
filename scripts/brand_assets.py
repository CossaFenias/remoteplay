"""Encode the provisional monitor/play design as Windows icons on the hosted runner."""

from pathlib import Path

from PIL import Image, ImageDraw

DEST = Path("target/brand")
SIZES = [(n, n) for n in (16, 20, 24, 32, 40, 48, 64, 128, 256)]


def icon(light, badge):
    # Draw in the same 28-unit coordinate system as assets/icons/monitor-play.svg.
    background, line, edge = ("#ffffff", "#005aa5", "#a5b7cc") if light else (
        "#0c1117", "#86c9ff", "#49657c")
    canvas = Image.new("RGBA", (560, 560))
    pen = ImageDraw.Draw(canvas)
    pen.rounded_rectangle((10, 10, 550, 550), radius=110, fill=background, outline=edge, width=20)
    pen.rectangle((130, 170, 430, 370), outline=line, width=20)
    pen.line((220, 400, 340, 400), fill=line, width=20)
    pen.polygon([(240, 220), (340, 270), (240, 320)], fill=line)
    if badge:
        pen.ellipse((342, 342, 552, 552), fill=badge, outline=background, width=24)
    return canvas.resize((256, 256), Image.Resampling.LANCZOS)


if __name__ == "__main__":
    DEST.mkdir(exist_ok=True, parents=True)
    for mode in ("light", "dark"):
        for state, color in {"app": None, "idle": "#88caff", "live": "#71e5be",
                             "warning": "#ffda91", "stopped": "#9aa8bc"}.items():
            path = DEST / f"{mode}-{state}.ico"
            icon(mode == "light", color).save(path, sizes=SIZES)
            with Image.open(path) as check:
                if check.ico.sizes() != set(SIZES):
                    raise ValueError(path)
