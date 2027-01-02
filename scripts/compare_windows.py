"""Compare native Slint frames against the cropped M0.0 Windows references."""

import csv
import json
import os
from pathlib import Path
from statistics import median

from PIL import Image, ImageChops, ImageStat

ROOT = Path(__file__).resolve().parents[1]
DESIGN = ROOT / "docs/design"
INPUT = ROOT / "target/review"
REPORT = INPUT / "report"
TOKENS = json.loads((DESIGN / "tokens.json").read_text(encoding="utf-8"))
LIMIT = TOKENS["logicalPixelTolerance"]


def edge(pixels, position, start, extent, vertical):
    """Detect the coherent edge nearest the expected side, ignoring rounded ends."""
    def contrast(i, j):
        a, b = ((i - 1, j), (i, j)) if vertical else ((j, i - 1), (j, i))
        return max(abs(x - y) for x, y in zip(pixels[a], pixels[b]))

    inset = min(12, extent // 4)
    candidates = []
    for i in range(position - 6, position + 7):
        score = median(contrast(i, j) for j in range(start + inset, start + extent - inset))
        if score >= 8:
            candidates.append((abs(position - i), -score, i))
    return min(candidates)[2] if candidates else None


def measure(image, rect):
    x, y, w, h = rect
    pixels = image.load()
    left, right = (edge(pixels, i, y, h, True) for i in (x, x + w))
    top, bottom = (edge(pixels, i, x, w, False) for i in (y, y + h))
    if None in (left, right, top, bottom):
        return None
    return (left, top, right - left, bottom - top)


def compare():
    REPORT.mkdir(parents=True, exist_ok=True)
    # Check both sides of the tolerance boundary independently of Slint.
    baseline = (20, 20, 70, 40)
    for shift in (-3, -2, 0, 2, 3):
        sample = Image.new("RGB", (120, 80))
        sample.paste("white", (20 + shift, 20, 90 + shift, 60))
        detected = measure(sample, baseline)
        if detected != (20 + shift, 20, 70, 40):
            raise ValueError("Incorrect horizontal edge measurement")
    if measure(Image.new("RGB", (120, 80)), baseline) is not None:
        raise ValueError("Missing control was not detected")
    x, y, w, h = TOKENS["crop"]["windows"]
    references = sorted((DESIGN / "references/windows").glob("*.jpg"))
    if len(references) != 17:
        raise ValueError("Expected 17 reference frames")
    rows = []
    html = ['<!doctype html><meta charset="utf-8"><title>AT-M1.1</title>',
            '<style>body{background:#10131a;color:white;font:15px system-ui;margin:32px}</style>',
            '<h1>Reference · Slint · absolute difference (×3)</h1>', os.environ["GITHUB_SHA"]]
    for file in references:
        key = file.stem
        ref = Image.open(file).convert("RGB").crop((x, y, x + w, y + h))
        shot = Image.open(INPUT / f"{key}.ppm").convert("RGB")
        if shot.size != (w, h):
            raise ValueError(f"{key} wrong viewport")
        diff = ImageChops.difference(ref, shot)
        mae = round(sum(ImageStat.Stat(diff).mean) / 3, 2)
        pair = Image.new("RGB", (3 * w, h))
        for i, image in enumerate((ref, shot, diff.point(lambda v: min(255, v * 3)))):
            pair.paste(image, (i * w, 0))
        pair.save(REPORT / f"{key}-review.png")
        shot.save(REPORT / f"{key}.png")
        html.append(f'<h2>{key} · RGB MAE {mae}</h2><img src="{key}-review.png" alt="{key}">')
        html.append('<details><summary>Geometry in logical px</summary><pre>Anchor    dx dy dw dh</pre>')
        for name, expected in TOKENS["geometry"][key].items():
            actual = measure(shot, expected)
            delta = [a - b for a, b in zip(actual, expected)] if actual else ["missing"] * 4
            ok = actual is not None and max(map(abs, delta)) <= LIMIT
            rows.append([key, name, *delta, mae, "pass" if ok else "fail"])
            html.append(f'<pre>{name:12} {delta} {"PASS" if ok else "FAIL"}</pre>')
            if not ok:
                print(f"::error::{key} {name} expected {expected} observed {actual}")
        html.append('</details>')
    wifi = sorted(INPUT.glob("wifi-*.ppm"))
    if len(wifi) != 96:
        raise ValueError("Missing Wi-Fi or USB variants")
    for file in wifi:
        shot = Image.open(file)
        if shot.size != (360, 520) or not ImageStat.Stat(shot).var[0]:
            raise ValueError(f"Invalid Wi-Fi preview {file}")
        if file.stem.endswith(("-sources", "-diagnostics")):
            frame = "2-8" if file.stem.endswith("-sources") else "2-2135"
            for name, expected in TOKENS["geometry"][frame].items():
                actual = measure(shot, expected)
                delta = [a - b for a, b in zip(actual, expected)] if actual else ["missing"] * 4
                ok = actual is not None and max(map(abs, delta)) <= LIMIT
                rows.append([file.stem, name, *delta, "", "pass" if ok else "fail"])
                if not ok:
                    print(f"::error::{file.stem} {name} expected {expected} observed {actual}")
        shot.save(REPORT / f"{file.stem}.png")
        html.append(f'<h3>{file.stem}</h3><img src="{file.stem}.png" alt="{file.stem}">')
    variants = sorted(INPUT.glob("variant-*.ppm"))
    if len(variants) != 30:
        raise ValueError("Missing locale, theme or resize check")
    for file in variants:
        shot = Image.open(file)
        if shot.size != (420, 580) or not ImageStat.Stat(shot).var[0]:
            raise ValueError(f"Invalid variant {file}")
        shot.save(REPORT / f"{file.stem}.png")
        html.append(f'<h3>{file.stem}</h3><img src="{file.stem}.png" alt="{file.stem}">')
    with (REPORT / "geometry.csv").open("w", newline="", encoding="utf-8") as output:
        writer = csv.writer(output)
        writer.writerow(["frame", "anchor", "dx", "dy", "dw", "dh", "rgb_mae", "result"])
        writer.writerows(rows)
    (REPORT / "index.html").write_text("\n".join(html), encoding="utf-8")
    print(f"{len(rows)} anchors, {len(references)} paired frames, {len(variants)} variants")
    if any(row[-1] == "fail" for row in rows):
        raise SystemExit("Geometry outside tolerance or missing")


if __name__ == "__main__":
    compare()
