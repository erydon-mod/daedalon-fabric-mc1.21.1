"""Rebuild the two-tier Pege render mesh and its matching annular waterlines."""
import hashlib
import json
from math import cos, sin, tau
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main"
MESH = ROOT / "optimized-meshes/fountain_pege.obj"
WATER = ROOT / "resources/data/daedalon/fountain_water"
STEPS = 40
# Walk the solid from the underside to the finial. Each row gives height,
# radius and optional depth of the ten radial folds, in Small block units.
FOOT = [
    (0, 0), (0, .251), (.015, .268), (.042, .268), (.058, .249),
    (.058, .219), (.071, .219), (.086, .231), (.103, .217),
    (.115, .165), (.135, .135), (.155, .125), (.163, .145),
    (.181, .155, .012), (.218, .151, .023), (.251, .128, .021),
    (.294, .103, .012), (.315, .103), (.322, .128), (.34, .128),
]
LOWER = [
    (.35, .155), (.361, .223, .012), (.388, .312, .024),
    (.425, .39, .028), (.468, .444, .022), (.5, .461),
    (.505, .475), (.518, .475), (.523, .465), (.542, .465),
    (.55, .494), (.56, .5), (.582, .5), (.594, .487),
    (.594, .45), (.583, .437),
]
RISER = [
    (.534, .4), (.5, .345), (.47, .255), (.464, .155),
    (.476, .111), (.503, .091), (.516, .102), (.532, .102),
    (.546, .083),
]
UPPER = [
    (.624, .054), (.65, .054), (.662, .077), (.679, .077),
    (.687, .067), (.709, .083), (.726, .135, .008),
    (.748, .199, .018), (.779, .247, .02), (.814, .272, .012),
    (.824, .269), (.833, .288), (.846, .294), (.863, .294),
    (.875, .282), (.875, .256), (.865, .246),
]
CROWN = [
    (.822, .21), (.789, .143), (.783, .084), (.798, .056),
    (.822, .048),
]
BUD = [
    (.864, .034), (.875, .054), (.901, .064, .008),
    (.926, .053, .008), (.957, .024, .005), (.975, 0),
]
# Both ends meet a vertex ring on the bowl and on the central stem.
LEVELS = {"pege_lower": (.566, .425, .072), "pege_upper": (.85, .236, .035)}


def ring(radius, fold=0):
    for i in range(STEPS):
        angle = tau * i / STEPS
        r = radius - fold * (1 - cos(10 * angle)) / 2
        yield round(r * cos(angle), 7), round(r * sin(angle), 7)


def mesh():
    y, rim, stem = LEVELS["pege_lower"]
    v, lip, bud = LEVELS["pege_upper"]
    profile = (FOOT + LOWER + [(y, rim)] + RISER + [(y, stem)] + UPPER
               + [(v, lip)] + CROWN + [(v, bud)] + BUD)
    lines = ["# Pege Fountain | tools/generate_pege.py", "mtllib fountain_pege.mtl"]
    faces = []
    previous = []
    count = 0
    for height, radius, *fold in profile:
        points = list(ring(radius, *fold)) if radius else [(0, 0)]
        current = list(range(count + 1, count + 1 + len(points)))
        count += len(points)
        lines.extend(f"v {x:.7f} {height:.7f} {z:.7f}" for x, z in points)
        if previous:
            for i in range(STEPS):
                a, b = previous[i % len(previous)], previous[(i + 1) % len(previous)]
                c, d = current[i % len(current)], current[(i + 1) % len(current)]
                if c != d:
                    faces.append(f"f {a} {c} {d}")
                if a != b:
                    faces.append(f"f {a} {d} {b}")
        previous = current
    return ("\n".join(lines + ["usemtl none"] + faces) + "\n").encode()


def waterline(height, rim, stem):
    return {"water_surface_y": height, "inner_fraction": stem / rim, "points": list(ring(rim))}


if __name__ == "__main__":
    MESH.write_bytes(mesh())
    manifest = MESH.with_name("manifest.json")
    entries = json.loads(manifest.read_bytes())
    entries[MESH.name].update(collision=MESH.stem, optimized_sha256=hashlib.sha256(mesh()).hexdigest())
    manifest.write_bytes((json.dumps(entries, sort_keys=True, indent=2) + "\n").encode())
    for name, level in LEVELS.items():
        (WATER / f"{name}.json").write_bytes((json.dumps(waterline(*level)) + "\n").encode())
