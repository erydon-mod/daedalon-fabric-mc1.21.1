"""Capture close-up render comparisons of actual blocks from a completed gallery fixture."""
import argparse
import csv
import json
import math
import re
from pathlib import Path

from run_benchmark_series import publish_request, wait_for_result


# Camera offsets from the block's centre in world coordinates, followed by aim height.
# The gallery includes the lantern's hanging assembly and waterlogged basin.
EXHIBITS = {
    "statue": ("statue_spartan_promachos_aganite", (0.7, 1.5, 3.8), 1.15),
    "lantern": ("aganite_georgian_lantern", (1.6, 0.65, 3.4), 0.25),
    "frieze": ("aganite_gothic_frieze", (1.4, 0.6, 2.9), 0.65),
    "fountain": ("aganite_gothic_fountain_basin", (3.1, 2.3, 3.5), 0.85),
    "water": ("aganite_louterion_basin", (1.0, 1.45, 2.45), 0.6),
    "glaux": ("glaux", (0.7, 0.55, 2.85), 1.05),
}


def camera(position, offset, target_height):
    x, y, z = position
    dx, dy, dz = offset
    # A standing spectator camera sits at eye height above the transmitted feet position.
    yaw = math.degrees(math.atan2(dx, -dz))
    pitch = math.degrees(math.atan2(dy + 1.62 - target_height, math.hypot(dx, dz)))
    return [x + 0.5 + dx, y + dy, z + 0.5 + dz, yaw, pitch]


def capture(instance, coverage, prefix, names):
    if not re.fullmatch(r"[a-zA-Z0-9][a-zA-Z0-9_-]{0,35}", prefix):
        raise ValueError("Use a short unique comparison ID")
    with coverage.open(encoding="utf-8", newline="") as stream:
        rows = {row["id"]: row for row in csv.DictReader(stream)}
    root = instance / "daedalon-benchmark"
    for scene in names:
        block, offset, aim = EXHIBITS[scene]
        block_id = "daedalon:" + block
        row = rows[block_id]
        pos = [int(row[k]) for k in ("x", "y", "z")]
        name = f"{prefix}-{scene}"
        publish_request(root, name, "pose", "detail", block=block_id, position=pos, camera=camera(pos, offset, aim))
        result = wait_for_result(root, name, 360)
        status = json.loads((result / "status.json").read_text(encoding="utf-8"))
        if not status.get("subjectState") or not status["runtime"]["focused"] or not (result / "scene.png").is_file():
            raise ValueError(f"Unverified close-up of {block_id}")
        print(scene, status["subjectState"], result / "scene.png", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--instance", type=Path, required=True)
    parser.add_argument("--coverage", type=Path, required=True)
    parser.add_argument("--id", required=True)
    parser.add_argument("--scenes", nargs="+", choices=list(EXHIBITS), default=list(EXHIBITS))
    args = parser.parse_args()
    capture(args.instance, args.coverage, args.id, args.scenes)
