"""Relax the authored UVs of one reviewed Limit OBJ, without changing its shape.

Offline authoring only (NumPy and SciPy). The ordinary build uses the reviewed
output from optimized-meshes. Use the original uncut OBJ for its texture scale.
"""
import argparse
from pathlib import Path

import numpy as np
from scipy.optimize import minimize
from scipy.sparse import coo_matrix
from scipy.sparse.csgraph import connected_components


def positions(lines):
    return np.array([line.split()[1:4] for line in lines if line.startswith("v ")], dtype=float)


def charts(edges, uv, corners):
    """Split only on folds near a stretched face. Never join authored seams."""
    normal = np.cross(edges[:, 0], edges[:, 1])
    area = np.linalg.norm(normal, axis=1)
    normal /= area[:, None]
    a, b, c, d = (uv[corners[:, 1:]] - uv[corners[:, :1]]).reshape(-1, 4).T
    lengths = ((edges[:, 0] * d[:, None] - edges[:, 1] * b[:, None]) ** 2
               + (edges[:, 1] * a[:, None] - edges[:, 0] * c[:, None]) ** 2)
    # Squared Frobenius norm / absolute determinant = aspect + 1/aspect.
    good = lengths.sum(1) < 3.25 * area * np.abs(a * d - b * c)
    end = np.roll(corners, -1, axis=1)
    keys = np.minimum(corners, end) * len(uv) + np.maximum(corners, end)
    order = keys.ravel().argsort()
    keys = keys.ravel()[order]
    paired = np.where(keys[:-1] == keys[1:])[0]
    left, right = order[paired], order[paired + 1]
    adjacent = (normal[left // 3] * normal[right // 3]).sum(1)
    keep = (adjacent > np.cos(np.radians(34))) | (good[left // 3] & good[right // 3])
    left, right = left[keep], right[keep]

    def following(index):
        return index // 3 * 3 + (index % 3 + 1) % 3

    first, second = np.r_[left, following(left)], np.r_[following(right), right]
    equal = corners.ravel()[first] == corners.ravel()[second]
    graph = coo_matrix((np.ones(sum(equal)), (first[equal], second[equal])), shape=(corners.size,) * 2)
    count, ids = connected_components(graph, directed=False)
    result = np.zeros((count, 2))
    result[ids] = uv[corners].reshape(-1, 2)
    return result, ids.reshape(corners.shape)


def relax(edges, uv, corners, span):
    """Minimise area-weighted aspect and density error, anchored to the original charts."""
    area = np.linalg.norm(np.cross(edges[:, 0], edges[:, 1]), axis=1)
    orientation = np.sign(np.linalg.det(uv[corners[:, 1:]] - uv[corners[:, :1]]))
    # Triangle coordinates (0,0), (width,0), (offset,height) in its own tangent plane.
    width = np.linalg.norm(edges[:, 0], axis=1)
    offset = (edges[:, 0] * edges[:, 1]).sum(1) / width
    height = area / width
    dx = np.stack([-1 / width, 1 / width, 0 * width], 1)
    dy = np.stack([(offset / width - 1) / height, -offset / width / height, 1 / height], 1)
    gradients = np.stack([dx, dy], 1) * np.sqrt(area[:, None, None])
    rows = np.repeat(np.arange(len(edges) * 2), 3)
    matrix = coo_matrix((gradients.ravel(), (rows, np.repeat(corners, 2, 0).ravel())),
                        shape=(len(edges) * 2, len(uv))).tocsr() * span
    anchor, density = .12, .35
    scale = 1 / np.sqrt(np.array(matrix.multiply(matrix).sum(axis=0)).ravel()[:, None] + anchor)

    def objective(x, penalty):
        delta = x.reshape(uv.shape) * scale
        a, b, c, d = (matrix @ (uv + delta)).reshape(-1, 4).T
        det = (a * d - b * c) * orientation
        stretch = a*a + b*b + c*c + d*d
        # Quadratic continuation of 1/det keeps trial steps finite near a foldover.
        limit = np.maximum(.004 * area, det)
        inv = area / limit
        r = 1 - det / limit
        reciprocal = inv * (1 + r + r*r)
        excess = np.maximum(0, stretch * reciprocal / area - 2.85)
        cost = ((stretch + density * area) * reciprocal + density * det
                - 2 * (1 + density) * area + area * excess**2 * penalty).sum()
        slope = 1 + 2 * penalty * excess
        derivative = orientation * (density - (stretch * slope + density * area) * inv * (1 + 2*r) / limit)
        jacobian = (2 * (slope * reciprocal)[:, None] * np.stack([a, b, c, d], 1)
                    + derivative[:, None] * np.stack([d, -c, -b, a], 1))
        grad = matrix.T @ jacobian.reshape(-1, 2)
        return cost + anchor * np.sum(delta**2), ((grad + 2 * anchor * delta) * scale).ravel()

    x = np.zeros(uv.size)
    for penalty in (0, .6):
        x = minimize(objective, x, args=(penalty,), jac=True, method="L-BFGS-B",
                     options={"maxiter": 150, "ftol": 1e-11}).x
    result = uv + x.reshape(uv.shape) * scale
    size = np.ptp(result, 0)
    result = ((result - result.min(0)) / max(1, size.max() / .9999)
              + np.clip(result.min(0), 0, np.maximum(0, 1 - size)))
    if not np.all(np.linalg.det(result[corners[:, 1:]] - result[corners[:, :1]]) * orientation > 0):
        raise ValueError("UV foldover")
    return result


def author(source, gallery, destination):
    span = np.ptp(positions(source.read_text().splitlines()), 0).max()
    lines = gallery.read_text().splitlines()
    uv = np.array([s.split()[1:3] for s in lines if s.startswith("vt ")], dtype=float)
    refs = [[p.split("/") for p in s.split()[1:]] for s in lines if s.startswith("f ")]
    vertices = np.array([[int(p[0]) - 1 for p in face] for face in refs])
    corners = np.array([[int(p[1]) - 1 for p in face] for face in refs])
    points = positions(lines)[vertices]
    edges = points[:, 1:] - points[:, :1]
    if edges.shape[1] != 2 or (np.linalg.det(uv[corners[:, 1:]] - uv[corners[:, :1]]) == 0).any():
        raise ValueError("Expected triangles with authored UVs")
    uv, corners = charts(edges, uv, corners)
    result = relax(edges, uv, corners, span)
    output = []
    face = 0
    written = False
    for line in lines:
        if line.startswith("vt "):
            if not written:
                output.extend(f"vt {u:.12g} {v:.12g}" for u, v in result)
                written = True
            continue
        if line.startswith("f "):
            for p, index in zip(refs[face], corners[face]):
                p[1] = str(index + 1)
            line = "f " + " ".join("/".join(p) for p in refs[face])
            face += 1
        output.append(line)
    destination.write_bytes(("\n".join(output) + "\n").encode())


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("source", "gallery", "destination"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    author(args.source, args.gallery, args.destination)
