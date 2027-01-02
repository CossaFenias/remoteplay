"""Compare annotated camera frames with visual-latency estimates, offline."""
import argparse
import csv
import json
import math
import statistics


def compare(rows, fps):
    if not math.isfinite(fps) or fps <= 0:
        raise ValueError("Invalid camera frame rate")
    observed, differences = [], []
    previous = -1
    for row in rows:
        if set(row) != {"pc_frame", "phone_frame", "estimate_ms"}:
            raise ValueError("Use only frame indices and the estimate")
        pc, phone = int(row["pc_frame"]), int(row["phone_frame"])
        estimate = float(row["estimate_ms"])
        if pc <= previous or phone < pc or not math.isfinite(estimate) or estimate < 0:
            raise ValueError("Invalid measurement or duplicate source transition")
        previous = pc
        elapsed = (phone - pc) * 1000 / fps
        observed.append(elapsed)
        differences.append(estimate - elapsed)
    if not observed:
        raise ValueError("Missing observations")
    n = len(observed)
    return {
        "samples": n,
        "camera_fps": fps,
        "camera_step_ms": 1000 / fps,
        "external_median_ms": statistics.median(observed),
        "external_p95_ms": sorted(observed)[math.ceil(n * 0.95) - 1],
        "median_estimate_minus_external_ms": statistics.median(differences),
        "mean_absolute_error_ms": statistics.mean(map(abs, differences)),
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("csv_file", type=argparse.FileType(encoding="utf-8-sig"))
    parser.add_argument("--fps", type=float, required=True)
    args = parser.parse_args()
    print(json.dumps(compare(csv.DictReader(args.csv_file), args.fps), indent=2))
