"""Diagnostic only: locate red pin tips and optionally calibrate manually verified landmarks.

Label centres are not valid geographic anchors. Never use the reference drop coordinate
as a fitting anchor: it is ground truth for evaluation only. No coordinates reach the app.
"""
import argparse
from collections import deque
import json
import math
from pathlib import Path

RADIUS = 6378137.0


def mercator(lat, lon):
    if not (-85 < lat < 85 and -180 <= lon <= 180):
        raise ValueError("Coordinate outside experiment projection range")
    return RADIUS * math.radians(lon), RADIUS * math.log(math.tan(math.pi / 4 + math.radians(lat) / 2))


def inverse(x, y):
    return math.degrees(2 * math.atan(math.exp(y / RADIUS)) - math.pi / 2), math.degrees(x / RADIUS)


def fit(anchors):
    if len(anchors) < 3:
        raise ValueError("At least three independently verified landmark points are required")
    pixels = [(a["pixel"][0], -a["pixel"][1]) for a in anchors]
    world = [mercator(*a["coordinate"]) for a in anchors]
    mx, my = [sum(p[k] for p in pixels) / len(pixels) for k in (0, 1)]
    wx, wy = [sum(p[k] for p in world) / len(world) for k in (0, 1)]
    spread = sum((x - mx) ** 2 + (y - my) ** 2 for x, y in pixels)
    covariance = sum((x - mx) * (y - my) for x, y in pixels)
    xx, yy = [sum((p[k] - (mx, my)[k]) ** 2 for p in pixels) for k in (0, 1)]
    if spread <= 0 or xx * yy - covariance ** 2 < spread ** 2 * 0.01:
        raise ValueError("Landmarks are coincident, too clustered or nearly collinear")
    # Similarity transform handles scale and rotation of a flat Mercator map.
    a = sum((x - mx) * (u - wx) + (y - my) * (v - wy) for (x, y), (u, v) in zip(pixels, world)) / spread
    b = sum((x - mx) * (v - wy) - (y - my) * (u - wx) for (x, y), (u, v) in zip(pixels, world)) / spread
    if a * a + b * b < 1e-12:
        raise ValueError("Invalid map scale")
    return a, b, wx - a * mx + b * my, wy - b * mx - a * my


def estimate(transform, pixel):
    a, b, tx, ty = transform
    x, y = pixel[0], -pixel[1]
    return inverse(a * x - b * y + tx, b * x + a * y + ty)


def distance(first, second):
    lat1, lon1, lat2, lon2 = map(math.radians, (*first, *second))
    h = math.sin((lat2 - lat1) / 2) ** 2 + math.cos(lat1) * math.cos(lat2) * math.sin((lon2 - lon1) / 2) ** 2
    return 2 * 6371008.8 * math.asin(min(1, math.sqrt(h)))


def pin_candidates(image, bounds):
    pixels = image.convert("RGB")
    width, height = pixels.size
    x0, y0, x1, y1 = bounds
    red = {(x, y) for y in range(max(0, y0), min(height, y1)) for x in range(max(0, x0), min(width, x1))
           if (lambda c: c[0] > 175 and c[0] > c[1] * 1.4 and c[0] > c[2] * 1.2)(pixels.getpixel((x, y)))}
    components = []
    while red:
        start = red.pop()
        queue, points = deque([start]), [start]
        while queue:
            x, y = queue.popleft()
            for point in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)):
                if point in red:
                    red.remove(point); queue.append(point); points.append(point)
        if len(points) < 100:
            continue
        xs, ys = zip(*points)
        box = [min(xs), min(ys), max(xs), max(ys)]
        components.append((box, points))
    result = []
    for box, points in components:
        left, top, right, bottom = box
        w, h = right - left + 1, bottom - top + 1
        if not (width * .025 <= w <= width * .16 and h > w * .9 and h < w * 2.2):
            continue
        label = any((b[2] - b[0] > w * 2 and 0 <= top - b[3] < h
                     and abs((b[0] + b[2] - left - right) / 2) < w * 2) for b, _ in components)
        tip = [p for p in points if p[1] >= bottom - 1]
        result.append({"bounds": box, "tip_pixel": [sum(p[0] for p in tip) / len(tip), bottom],
                       "red_label_above": label, "identity_unverified": True})
    return result


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("image", type=Path)
    parser.add_argument("--map-bounds", nargs=4, type=int, required=True)
    parser.add_argument("--calibration", type=Path)
    parser.add_argument("--reference", nargs=2, type=float)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    from PIL import Image
    with Image.open(args.image) as image:
        candidates = pin_candidates(image, args.map_bounds)
    report = {"diagnostic_only": True, "navigation_enabled": False, "candidates": candidates,
              "reference_coordinate": args.reference, "status": "Need verified landmark anchors and independent checkpoints"}
    if args.calibration:
        data = json.loads(args.calibration.read_text())
        transform = fit(data["anchors"])
        checkpoints = data.get("checkpoints", [])
        errors = [distance(estimate(transform, c["pixel"]), c["coordinate"]) for c in checkpoints]
        report["checkpoint_errors_metres"] = errors
        report["status"] = "Measured prototype; manual landmark identity and map perspective remain assumptions"
        report["estimates"] = [estimate(transform, c["tip_pixel"]) for c in candidates]
        if args.reference:
            report["drop_errors_metres"] = [distance(p, args.reference) for p in report["estimates"]]
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(report, indent=2) + "\n")
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
