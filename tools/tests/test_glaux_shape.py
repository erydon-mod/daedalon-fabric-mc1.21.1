"""The owl's server shape uses authored body halves and its shared neutral head."""
import unittest
from decor_collision_data import grids


class GlauxShapeSafetyTest(unittest.TestCase):
    def test_both_body_halves_and_neutral_head_have_real_geometry(self):
        profiles = grids()
        lower, upper, head = (profiles[key, 0] for key in ('glaux_body_lower', 'glaux_body_upper', 'glaux_head_near'))
        self.assertAlmostEqual(1, lower.high[1])
        self.assertAlmostEqual(0, upper.low[1])
        self.assertGreater(head.high[1], upper.high[1])
        self.assertLess(head.low[1], upper.high[1])
        self.assertFalse(lower.contains((lower.low[0], .22, lower.high[2])))
