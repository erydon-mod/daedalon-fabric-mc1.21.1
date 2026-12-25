"""Check the actual authored and optimized OBJ corners used by both finial sizes."""
import hashlib
import math
import re
import struct
import unittest

from daedalon_test_support import MESH_ROOT, REPO_ROOT, load_json


def subtract(a, b):
    return tuple(x - y for x, y in zip(a, b))


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


class FinialReliefUvTests(unittest.TestCase):
    def test_leaf_and_scale_charts_keep_the_original_mesh_and_smooth_shared_edges(self):
        evidence = load_json(REPO_ROOT / "docs/evidence/finial-rebuild-source.json")
        for model in evidence["models"]:
            if model["style"] not in {"kynara", "strobilos"}:
                continue
            for directory, key in ((MESH_ROOT, "relief_uv_source_geometry_sha256"),
                                   (REPO_ROOT / "src/main/optimized-meshes", "relief_uv_optimized_geometry_sha256")):
                path = directory / f"finial_{model['style']}.obj"
                with self.subTest(path=path):
                    self.check_chart(path, model[key])

    def check_chart(self, path, geometry_digest):
        points, texels, neighbors = [], [], {}
        geometry = hashlib.sha256()
        density = []
        authored = unwrapped_edges = projected = 0
        for raw in path.read_bytes().splitlines(keepends=True):
            if raw.startswith(b"vt "):
                u, v = (struct.unpack("f", struct.pack("f", float(s)))[0] for s in raw.split()[1:])
                self.assertTrue(0 <= u <= 1 and 0 <= v <= 1)
                texels.append((u, v))
                continue
            geometry.update(re.sub(rb"(?<=\d)/\d+/(?=\d)", b"//", raw) if raw.startswith(b"f ") else raw)
            if raw.startswith(b"v "):
                points.append(tuple(map(float, raw.split()[1:])))
            if not raw.startswith(b"f "):
                continue
            refs = [corner.split(b"/") for corner in raw.split()[1:]]
            if not refs[0][1]:
                self.assertTrue(all(not ref[1] for ref in refs))
                projected += 1
                continue
            authored += 1
            indices = [int(ref[0]) - 1 for ref in refs]
            coords = [texels[int(ref[1]) - 1] for ref in refs]
            a, b, c = [points[i] for i in indices]
            e1, e2 = subtract(b, a), subtract(c, a)
            nx, ny, nz = (e1[i]*e2[j] - e1[j]*e2[i] for i, j in ((1, 2), (2, 0), (0, 1)))
            area = math.hypot(nx, ny, nz)
            normal = (nx/area, ny/area, nz/area)
            t1, t2 = subtract(coords[1], coords[0]), subtract(coords[2], coords[0])
            # OBJ V is flipped by the loader. A positive signed determinant
            # here preserves the surface's intended tangent-space handedness.
            uv_area = t1[0]*t2[1] - t1[1]*t2[0]
            self.assertGreater(uv_area, 1e-12)
            density.append(math.sqrt(uv_area / area))
            trace = dot(t1, t1)*dot(e2, e2) + dot(t2, t2)*dot(e1, e1) - 2*dot(t1, t2)*dot(e1, e2)
            self.assertLessEqual(trace/(uv_area*area), 2.5)  # r + 1/r <= 2.5 means stretch <= 2.
            for i, j in ((0, 1), (1, 2), (2, 0)):
                if indices[i] > indices[j]:
                    i, j = j, i
                key = (indices[i], indices[j])
                previous = neighbors.pop(key, None)
                if previous is None:
                    neighbors[key] = (normal, coords[i], coords[j])
                elif dot(normal, previous[0]) >= math.cos(math.radians(30)):
                    self.assertEqual((coords[i], coords[j]), previous[1:])
                    unwrapped_edges += 1
        self.assertEqual(geometry_digest, geometry.hexdigest())
        self.assertGreater(authored, 4000)
        self.assertGreater(projected, 2000)
        self.assertGreater(unwrapped_edges, 1500)
        density.sort()
        self.assertGreater(density[len(density)//100], .8)
        self.assertLess(density[-1-len(density)//100], 1.2)
