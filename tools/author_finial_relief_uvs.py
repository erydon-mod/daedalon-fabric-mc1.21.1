"""Author coherent texture coordinates on Kynara leaves and Strobilos scales.

Run with Python and NumPy. Source and optimized geometry each keep their exact
face order, winding, corner normals and material assignments. Untouched cores
and pedestals keep the existing runtime projection.
"""

from __future__ import annotations

import argparse
import math
from collections import defaultdict
from pathlib import Path

import numpy as np


ROOT = Path(__file__).resolve().parents[1]
# The curled Kynara tips need a slightly earlier crease to keep local pixel
# density even. Both recipes keep every join of up to 30 degrees continuous.
RECIPES = {"finial_kynara": (34, 31), "finial_strobilos": (210, 35)}


class Components:
    def __init__(self, count):
        self.parents = list(range(count))

    def find(self, index):
        while self.parents[index] != index:
            self.parents[index] = self.parents[self.parents[index]]
            index = self.parents[index]
        return index

    def join(self, a, b):
        self.parents[self.find(a)] = self.find(b)


def relief_charts(points, triangles, expected_parts, crease_degrees):
    parts = Components(len(points))
    charts = Components(len(triangles))
    shared = defaultdict(list)
    xyz = points[triangles]
    normals = np.cross(xyz[:, 1] - xyz[:, 0], xyz[:, 2] - xyz[:, 0])
    normals /= np.linalg.norm(normals, axis=1)[:, None]
    for face, (a, b, c) in enumerate(triangles):
        parts.join(a, b)
        parts.join(b, c)
        for first, second in ((a, b), (b, c), (c, a)):
            shared[min(first, second), max(first, second)].append(face)
    crease_cos = math.cos(math.radians(crease_degrees))
    for neighbors in shared.values():
        if len(neighbors) == 2:
            a, b = neighbors
            if normals[a] @ normals[b] >= crease_cos:
                charts.join(a, b)

    part_indices = defaultdict(list)
    for index in range(len(points)):
        part_indices[parts.find(index)].append(index)
    relief = set()
    for part, indices in part_indices.items():
        xz = points[indices][:, [0, 2]]
        # The backing core and both pedestal sections surround the vertical
        # axis. Each closed leaf or scale occupies only its own sector.
        if not ((xz.min(axis=0) < 0) & (xz.max(axis=0) > 0)).all():
            relief.add(part)
    if len(relief) != expected_parts:
        raise ValueError(f"Expected {expected_parts} detached relief components, found {len(relief)}")
    grouped = defaultdict(list)
    for face, triangle in enumerate(triangles):
        if parts.find(triangle[0]) in relief:
            grouped[charts.find(face)].append(face)
    return grouped.values()


def flatten_chart(xyz, triangles, min_y, span):
    """Fit one least-squares conformal field across each crease-bounded chart."""
    ids, local = np.unique(triangles, return_inverse=True)
    local = local.reshape(-1, 3)
    count = len(ids)
    vertices = np.empty((count, 3))
    vertices[local] = xyz
    # Two far-separated anchors eliminate free rotation, scale and translation.
    first = np.argmax(np.linalg.norm(vertices - vertices[0], axis=1))
    second = np.argmax(np.linalg.norm(vertices - vertices[first], axis=1))
    ab, ac = xyz[:, 1] - xyz[:, 0], xyz[:, 2] - xyz[:, 0]
    length = np.linalg.norm(ab, axis=1)
    cross = np.cross(ab, ac)
    twice_area = np.linalg.norm(cross, axis=1)
    x = (ab * ac).sum(axis=1) / length
    y = twice_area / length

    # Cauchy-Riemann equations in each triangle's own tangent plane.
    scale = np.sqrt(twice_area)[:, None]
    real = np.stack((length - x, x, -length), axis=1) / scale
    imag = np.stack((-y, y, np.zeros_like(y)), axis=1) / scale
    rows = np.arange(len(xyz))[:, None]
    system = np.zeros((2 * len(xyz), 2 * count))
    system[rows, local] = real
    system[rows, local + count] = -imag
    system[rows + len(xyz), local] = imag
    system[rows + len(xyz), local + count] = real
    free = np.ones(2 * count, dtype=bool)
    free[[first, second, first + count, second + count]] = False
    solution = np.zeros(2 * count)
    solution[second] = np.linalg.norm(vertices[second] - vertices[first])
    solution[free] = np.linalg.lstsq(system[:, free], -system[:, second] * solution[second], rcond=None)[0]
    uv = np.stack((solution[:count], -solution[count:]), axis=1)
    uv -= np.average(uv[local].mean(axis=1), axis=0, weights=twice_area)

    # Rotate the whole chart to the material's horizontal grain and restore
    # its physical density using one uniform scale. Preserve UV handedness.
    normal = cross.sum(axis=0)
    normal /= np.linalg.norm(normal)
    horizontal = np.cross([0, 1, 0], normal)
    if np.linalg.norm(horizontal) < 0.03:
        horizontal = np.array([1., 0., 0.]) - normal * normal[0]
    horizontal /= np.linalg.norm(horizontal)
    vertical = np.cross(horizontal, normal)
    centre = np.average(xyz.mean(axis=1), axis=0, weights=twice_area)
    target = np.stack(((xyz - centre) @ horizontal, (xyz - centre) @ vertical), axis=-1)
    covariance = (uv[local] * twice_area[:, None, None]).reshape(-1, 2).T @ target.reshape(-1, 2)
    left, _, right = np.linalg.svd(covariance)
    if np.linalg.det(left @ right) < 0:
        left[:, -1] *= -1
    uv = uv @ (left @ right)
    a, b = uv[local[:, 1]] - uv[local[:, 0]], uv[local[:, 2]] - uv[local[:, 0]]
    signed_area = a[:, 0] * b[:, 1] - a[:, 1] * b[:, 0]
    if not (signed_area < 0).all():
        raise ValueError("Relief chart folded during conformal fitting")
    uv *= math.sqrt(twice_area.sum() / -signed_area.sum()) / span
    angle = math.atan2(centre[0], -centre[2])
    anchor = np.array([.5 + .25 * angle / math.pi, 1 - (centre[1] - min_y) / span])
    # Only translate the entire chart to fit; preserve every physical edge.
    margin = 1e-5
    lower, upper = margin - uv.min(axis=0), 1 - margin - uv.max(axis=0)
    if (lower > upper).any():
        raise ValueError("Relief chart exceeds its available material window")
    uv += np.clip(anchor, lower, upper)
    return ids, np.stack((uv[:, 0], 1 - uv[:, 1]), axis=1)  # authored OBJ V


def authored_text(path):
    lines = path.read_text(encoding="utf-8").splitlines()
    lines = [line for line in lines if not line.startswith("vt ")]
    positions = np.array([list(map(float, line.split()[1:])) for line in lines if line.startswith("v ")])
    face_lines = [i for i, line in enumerate(lines) if line.startswith("f ")]
    refs = [[corner.split("/") for corner in lines[i].split()[1:]] for i in face_lines]
    for face in refs:
        for corner in face:
            corner[1] = ""
    triangles = np.array([[int(corner[0]) - 1 for corner in face] for face in refs])
    charts = relief_charts(positions, triangles, *RECIPES[path.stem])
    span = float(np.ptp(positions, axis=0).max())
    uv_records = []
    for face_ids in charts:
        chart = triangles[face_ids]
        vertices, uvs = flatten_chart(positions[chart], chart, positions[:, 1].min(), span)
        indices = {index: len(uv_records) + i + 1 for i, index in enumerate(vertices)}
        uv_records.extend(f"vt {u:.7f} {v:.7f}" for u, v in uvs)
        for face in face_ids:
            for corner in refs[face]:
                corner[1] = str(indices[int(corner[0]) - 1])
    for line, face in zip(face_lines, refs):
        lines[line] = "f " + " ".join("/".join(corner) for corner in face)
    return "\n".join(lines[:face_lines[0]] + uv_records + lines[face_lines[0]:]) + "\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    choice = parser.add_mutually_exclusive_group(required=True)
    choice.add_argument("--write", action="store_true")
    choice.add_argument("--check", action="store_true")
    parser.add_argument("meshes", nargs="*", type=Path, help="defaults to both authoring and optimized finials")
    args = parser.parse_args()
    directories = (ROOT / "src/main/resources/assets/daedalon/models/mesh", ROOT / "src/main/optimized-meshes")
    paths = args.meshes or [directory / f"{name}.obj" for directory in directories for name in RECIPES]
    for path in paths:
        text = authored_text(path)
        if args.write:
            path.write_text(text, encoding="utf-8", newline="\n")
        elif path.read_bytes() != text.encode("utf-8"):
            raise SystemExit(f"Stale finial relief UVs in {path}")
        print(f"{path.name}: {text.count(chr(10) + 'vt ')} authored coordinates")


if __name__ == "__main__":
    main()
