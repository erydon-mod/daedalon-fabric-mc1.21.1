"""Guard the horse outline cost without filling the gaps between supports."""
import math
import unittest

from decor_collision_data import grids


def support_count(grid, height):
    nx, ny, nz = grid.sizes
    y = int((height - grid.low[1]) * ny / (grid.high[1] - grid.low[1]))
    occupancy = int.from_bytes(grid.data, "little")
    cells = {(x, z) for x in range(nx) for z in range(nz)
             if occupancy >> ((x * ny + y) * nz + z) & 1}
    count = 0
    while cells:
        count += 1
        connected = [cells.pop()]
        while connected:
            x, z = connected.pop()
            for adjacent in ((x - 1, z), (x + 1, z), (x, z - 1), (x, z + 1)):
                if adjacent in cells:
                    cells.remove(adjacent)
                    connected.append(adjacent)
    return count


def side_ray_hits(grid, angle, height, source_z):
    yaw = angle * math.pi / 4
    sine, cosine = math.sin(yaw), math.cos(yaw)
    for step in range(-400, 401):
        source_x = step * .005
        if grid.contains((source_x * cosine - source_z * sine, height,
                          source_x * sine + source_z * cosine)):
            return True
    return False


class HorseCollisionDetailTest(unittest.TestCase):
    def test_horses_keep_their_separate_contacts_and_authored_height(self):
        for name, expected in (("horse_standing_statue", {0.01: 4, 0.75: 4, 1.05: 4}),
                               ("horse_rearing_statue", {0.01: 3, 0.18: 3})):
            for angle in (0, 1):
                with self.subTest(mesh=name, angle=angle):
                    grid = grids()[name, angle]
                    self.assertEqual((0.0, 3.0), (grid.low[1], grid.high[1]))
                    for height, supports in expected.items():
                        self.assertEqual(supports, support_count(grid, height), height)

    def test_horses_keep_their_underbody_openings_and_front_leg_targets(self):
        cases = (
            ("horse_standing_statue", ((.65, -.02), (.8, 0)), (.8, .95)),
            ("horse_rearing_statue", ((.45, .9), (.8, .95), (1.15, .75)), (1.4, 1.2)),
        )
        for name, openings, leg in cases:
            for angle in (0, 1):
                grid = grids()[name, angle]
                with self.subTest(mesh=name, angle=angle):
                    for height, source_z in openings:
                        self.assertFalse(side_ray_hits(grid, angle, height, source_z), (height, source_z))
                    self.assertTrue(side_ray_hits(grid, angle, *leg))
