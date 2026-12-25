"""Regenerate the packed resource and cast independent triangle rays across every compiled pose."""
import math
import subprocess
import sys
import unittest

from decor_collision_data import ROOT, grids
from tools.apply_optimized_meshes import collision_meshes, sculpture_meshes


class DecorCollisionTest(unittest.TestCase):
    def test_all_compiled_meshes_match_the_placed_source_and_triangle_rays(self):
        subprocess.run([sys.executable, str(ROOT / "tools/generate_decor_collision.py"), "--audit"], check=True)

    def test_hollow_urns_have_closed_walls_and_pickable_floors(self):
        models = collision_meshes()
        # Heights measured from the support plane in the medium pose. The
        # Pithos foot is a pedestal, so its bowl stops higher than the others.
        for name, floor in (("urn_stamnos", .069), ("urn_pithos", .309), ("urn_pelike", .086)):
            with self.subTest(model=name):
                path, _ = models[name]
                directed = set()
                for line in path.read_bytes().splitlines():
                    if not line.startswith(b"f "):
                        continue
                    a, b, c = (int(ref.split(b"/")[0]) for ref in line.split()[1:])
                    for edge in ((a, b), (b, c), (c, a)):
                        self.assertNotIn(edge, directed)
                        directed.add(edge)
                self.assertTrue(directed)
                self.assertEqual(directed, {(b, a) for a, b in directed})
                grid = grids()[name, 0]
                for x, z in ((0, 0), (.07, 0), (-.07, 0), (0, .07), (0, -.07)):
                    self.assertTrue(grid.contains((x, floor, z)))
                    for i in range(1, 65):
                        y = floor + (grid.high[1] - floor) * i / 64
                        if y > floor + 1 / 64:
                            self.assertFalse(grid.contains((x, y, z)), (x, y, z))

    def test_both_sculpture_grids_cover_the_shipped_vertices_and_stop_at_their_bounds(self):
        sculptures = sculpture_meshes()
        expected = {key for key, angle in grids() if angle == 0
                    and (key.startswith(("bust_", "statue_")) or key.endswith("_statue"))}
        self.assertEqual(expected - {"horse_standing_statue", "horse_rearing_statue"}, set(sculptures))
        for key, (path, definition) in sculptures.items():
            points = [tuple(map(float, line.split()[1:4])) for line in path.read_bytes().splitlines()
                      if line.startswith(b"v ")]
            if definition.get("fit_to_block", True):
                low = tuple(map(min, zip(*points)))
                high = tuple(map(max, zip(*points)))
                span = max(b - a for a, b in zip(low, high))
                origin = ((low[0] + high[0]) / 2, low[1], (low[2] + high[2]) / 2)
                points = [tuple((v - o) / span for v, o in zip(p, origin)) for p in points]
                centre = 0
            else:
                centre = .5
            sx, sy, sz = definition["scale"]
            tx, ty, tz = definition["translate"]
            placed = [(x * sx + tx - centre, y * sy + ty, z * sz + tz - centre) for x, y, z in points]
            diagonal = [((x - z) * math.sqrt(.5), y, (x + z) * math.sqrt(.5)) for x, y, z in placed]
            for angle, vertices in enumerate((placed, diagonal)):
                with self.subTest(mesh=key, angle=angle):
                    grid = grids()[key, angle]
                    self.assertAlmostEqual(0, grid.low[1], delta=1e-6)
                    for axis, coordinates in enumerate(zip(*vertices)):
                        self.assertAlmostEqual(min(coordinates), grid.low[axis], delta=1e-6)
                        self.assertAlmostEqual(max(coordinates), grid.high[axis], delta=1e-6)
                    for vertex in vertices:
                        self.assertTrue(grid.contains(vertex), vertex)
