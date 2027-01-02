"""Compare the Android ComposeView renders against the M0.0 reference rectangles."""
import csv
import html
import os

from PIL import Image, ImageChops, ImageDraw, ImageStat

from compare_windows import DESIGN, LIMIT, ROOT, TOKENS, edge, measure

OUT = ROOT / "apps/android/app/build/review"
COMPACT = [14, 62, 228, 40]


def circle_bounds(image, rect):
    """A circle reaches each extreme only on its central diameter."""
    x, y, w, h = rect
    pixels = image.load()
    mid_x, mid_y = x + w // 2, y + h // 2
    left, right = (edge(pixels, i, mid_y - 6, 12, True) for i in (x, x + w))
    top, bottom = (edge(pixels, i, mid_x - 6, 12, False) for i in (y, y + h))
    if None in (left, right, top, bottom):
        return None
    return left, top, right - left, bottom - top


def compare():
    for shift in (-3, -2, 0, 2, 3):
        sample = Image.new("RGB", (100, 100))
        ImageDraw.Draw(sample).ellipse((16+shift, 16, 83+shift, 83), fill="white")
        assert circle_bounds(sample, (16, 16, 68, 68)) == (16+shift, 16, 68, 68)
    assert circle_bounds(Image.new("RGB", (100, 100)), (16, 16, 68, 68)) is None
    rows = []
    report = ['<!doctype html><meta charset="utf-8"><title>AT-M1.2</title>',
              '<style>body{background:#10131a;color:white;font:15px system-ui;margin:25px}'
              'img{max-width:100%}summary{cursor:pointer;padding:10px}</style>',
              '<h1>Figma · Compose · absolute difference (×3)</h1>', html.escape(os.environ["GITHUB_SHA"])]
    for device, count in (("android", 27), ("tablet", 2)):
        sources = sorted((DESIGN / "references" / device).glob("*.jpg"))
        if len(sources) != count:
            raise ValueError(device)
        x, y, w, h = TOKENS["crop"][device]
        for source in sources:
            key = source.stem
            reference = Image.open(source).convert("RGB").crop((x, y, x + w, y + h))
            candidate = Image.open(OUT / f"{key}.png").convert("RGB")
            if candidate.size != (w, h):
                raise ValueError(f"{key} size {candidate.size}")
            diff = ImageChops.difference(reference, candidate)
            error = round(sum(ImageStat.Stat(diff).mean) / 3, 2)
            sheet = Image.new("RGB", (3*w, h))
            for i, tile in enumerate((reference, candidate, diff.point(lambda n: min(255, n*3)))):
                sheet.paste(tile, (i*w, 0))
            sheet.save(OUT / f"{key}-review.jpg", quality=91, subsampling=0)
            report.append(f'<h2>{key} · RGB MAE {error}</h2><img src="{key}-review.jpg" alt="{key}">')
            report.append('<details><summary>Geometry in logical pixels</summary>')
            for name, ref in TOKENS["geometry"][key].items():
                # Q142–144 replace both observed HUD placements with one compact layout.
                target = COMPACT if name == "hud" else ref
                detector = circle_bounds if name in ("left", "right") else measure
                actual = detector(candidate, target)
                delta = [n-r for n, r in zip(actual, ref)] if actual else ["missing"] * 4
                ok = actual and max(abs(n-t) for n, t in zip(actual, target)) <= LIMIT
                result = ("approved HUD" if name == "hud" else "pass") if ok else "fail"
                rows.append([key, name, *delta, error, result])
                report.append(f"<pre>{name} {delta} {result}</pre>")
                if not ok:
                    print(f"::error::{key} {name}: expected {target}, got {actual}")
            report.append('</details>')
    variants = sorted(OUT.glob("variant-*.png"))
    if len(variants) != 24:
        raise ValueError("Incomplete device/locale/theme/rotation matrix")
    for item in variants:
        shot = Image.open(item)
        _, device, language, theme, direction = item.stem.split("-")
        dimensions = (840, 400) if device == "0" else (1000, 560)
        if direction == "port":
            dimensions = dimensions[::-1]
        if shot.size != dimensions or ImageStat.Stat(shot).var[0] < 10:
            raise ValueError(item.name)
        report.append(f'<h3>{item.stem}</h3><img src="{item.name}" alt="{item.stem}">')
    baseline = len(rows)
    # Measure the actual session pages in addition to the offline prototype.
    for state, key in (("EDITOR", "2-27"), ("CHANGED", "2-28"), ("FILES", "2-29"),
                       ("HUD", "2-24"), ("HUDTABLET", "2-34"), ("HUDOPTIONS", "2-26"), ("DIAGNOSTICS", "2-26"),
                       ("SOURCES", "2-26"), ("QUALITY", "2-18"), ("LITE", "2-18"), ("SETTINGS", "2-26"), ("INPUT", "2-26"), ("DESKTOP", "2-24"), ("KEYS", "2-24")):
        for language in range(3):
            for theme in ("false", "true"):
                stem = f"wifi-{language}-{theme}-{state}"
                with Image.open(OUT / f"{stem}.png") as shot:
                    candidate = shot.convert("RGB")
                if candidate.size != ((1000, 560) if key == "2-34" else (840, 400)):
                    raise ValueError(stem)
                report.append(f'<h3>{stem} · {key}</h3><img src="{stem}.png" alt="{stem}">')
                for name, rect in TOKENS["geometry"][key].items():
                    # Desktop uses the gear and settings grid. Gamepad-only anchors
                    # and the layout editor action do not exist in these extensions.
                    if state in ("HUD", "HUDTABLET") and name == "hud":
                        rect = COMPACT
                    elif key in ("2-24", "2-34") and name != "gear":
                        continue
                    if key == "2-26" and name == "editor" and state not in ("HUDOPTIONS", "SETTINGS", "DIAGNOSTICS"):
                        continue
                    actual = measure(candidate, rect)
                    delta = [a-b for a, b in zip(actual, rect)] if actual else ["missing"] * 4
                    ok = actual and max(map(abs, delta)) <= LIMIT
                    rows.append([stem, name, *delta, "", "pass" if ok else "fail"])
                    if not ok:
                        print(f"::error::{stem} {name}: expected {rect}, got {actual}")
    print(f"{len(rows)-baseline} live rectangles, 18 layout and 18 Desktop and 12 video and 6 source and 18 HUD and 6 diagnostic and 6 lightweight views")
    with (OUT / "geometry.csv").open("w", newline="", encoding="utf-8") as output:
        writer = csv.writer(output)
        writer.writerow(["frame", "anchor", "dx", "dy", "dw", "dh", "rgb_mae", "result"])
        writer.writerows(rows)
    (OUT / "index.html").write_text("\n".join(report), encoding="utf-8")
    print(f"{baseline} rectangles, 29 frames, 24 additional views")
    if any(row[-1] == "fail" for row in rows):
        raise SystemExit("Android geometry check failed")


if __name__ == "__main__":
    compare()
