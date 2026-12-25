from __future__ import annotations

import re
import unittest

from daedalon_test_support import JAVA_ROOT


URN_SOURCE = JAVA_ROOT / "block/UrnBlock.java"
STATUE_SOURCE = JAVA_ROOT / "block/StatueBlock.java"
TRANSFORM_SOURCE = JAVA_ROOT / "block/DecorShapeTransforms.java"
BAKED_SOURCE = JAVA_ROOT / "client/model/obj/ObjMeshBakedModel.java"


class DecorOffsetShapeContractTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.urn = URN_SOURCE.read_text(encoding="utf-8")
        cls.statue = STATUE_SOURCE.read_text(encoding="utf-8")
        cls.transform = TRANSFORM_SOURCE.read_text(encoding="utf-8")
        cls.baked = BAKED_SOURCE.read_text(encoding="utf-8")

    @staticmethod
    def constant(source: str, name: str) -> float:
        match = re.search(rf"\b{name}\s*=\s*([0-9.]+)F", source)
        if match is None:
            raise AssertionError(f"Missing constant {name}")
        return float(match.group(1))

    def test_shape_transform_matches_visible_model_transform(self) -> None:
        self.assertEqual(
            self.constant(self.baked, "OFFSET_DISTANCE"),
            self.constant(self.transform, "OFFSET_DISTANCE"),
        )
        self.assertEqual(
            self.constant(self.baked, "OFFSET_BASE_Y"),
            self.constant(self.transform, "OFFSET_BASE_Y"),
        )
        self.assertEqual(0.0, self.constant(self.transform, "OFFSET_BASE_Y"))
        self.assertIn("0.5 + (minX - 0.5) * scale", self.transform)
        self.assertIn("minY * scale + baseY", self.transform)
        self.assertIn(
            "0.5 + (minZ - 0.5) * scale - northOffset", self.transform
        )
        self.assertRegex(
            self.transform,
            r"VoxelShapes\.cuboid\(\s*1\.0 - maxZ,",
        )

    def test_urn_pose_uses_each_family_mesh_and_visible_offset(self):
        from decor_collision_data import grids
        profiles = re.findall(r'[A-Z]+\("([a-z]+)", "[A-Z][a-z]+"\)', self.urn)
        self.assertEqual(11, len(profiles))
        for profile in profiles:
            shape = grids()['urn_' + profile, 0]
            self.assertLess(shape.low[1], .00001)
            expected_height = {"kylix": .6624231722, "stamnos": .8042735469}.get(profile, 1.0)
            self.assertAlmostEqual(expected_height, shape.high[1], places=7)
        self.assertIn('MeshVoxelShapes.pose(style.resourceStem()', self.urn)
        self.assertIn('facing.getOffsetX() * DecorShapeTransforms.OFFSET_DISTANCE', self.urn)
        self.assertIn('facing.getOffsetZ() * DecorShapeTransforms.OFFSET_DISTANCE', self.urn)

    def test_only_the_visible_shape_is_pickable_including_debug_editing(self):
        for source in (self.urn, self.statue):
            self.assertNotIn('DecorShapeTransforms.TARGET_POST', source)
            self.assertNotIn('DecorShapeTransforms.DEBUG_EDIT_TARGET', source)
            self.assertIn('public VoxelShape getRaycastShape(', source)

    def test_statue_mesh_and_renderer_share_support_pose_without_resizing_offsets(self):
        self.assertIn('builder.add(SIZE, OFFSET, FACING, ORIENTATION)', self.statue)
        self.assertIn('rotationStepsForPose(facing, offset) * 2 + orientation.ordinal()', self.statue)
        self.assertIn('profile.rotationStepsForPose(facing, offset) * 2 + orientation.ordinal()', self.baked)
        self.assertIn('DecorShapeTransforms.OFFSET_DISTANCE', self.statue)
        self.assertIn('DecorShapeTransforms.OFFSET_BASE_Y', self.statue)
        self.assertNotRegex(self.baked, r'OFFSET_(?:DISTANCE|BASE_Y)\s*\*\s*size\.scale\(\)')


if __name__ == "__main__":
    unittest.main()
