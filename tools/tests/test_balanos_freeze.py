"""Reject unsafe acorn rebuilds before any Blender or file side effects."""

import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from daedalon_test_support import MESH_ROOT, REPO_ROOT, sha256

TOOLS = REPO_ROOT / "tools"


class BalanosFreezeTest(unittest.TestCase):
    def test_cli_stops_before_opening_blender_or_creating_output(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            output = root / "proposed"
            run = subprocess.run(
                [sys.executable, "-B", TOOLS / "rebuild_finial_meshes.py",
                 "--style", "balanos", "--source-root", root,
                 "--output-dir", output, "--blender", root / "missing"],
                capture_output=True, text=True)
            self.assertNotEqual(run.returncode, 0)
            self.assertIn("duplicate acorn skin", run.stderr)
            self.assertEqual(list(root.iterdir()), [])

    def test_direct_helpers_and_export_leave_builder_and_mesh_unchanged(self):
        import runpy
        rebuild = runpy.run_path(str(TOOLS / "rebuild_finial_meshes.py"))
        relief = rebuild["load_helper"]("finial_balanos_relief")
        builder = rebuild["Builder"]()
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / "finial_balanos.obj"
            path.write_bytes(b"unchanged")
            for attempt in (
                lambda: rebuild["build"]("balanos", path),
                lambda: rebuild["export"]({"style": "balanos"}, path),
                lambda: relief.build_acorn_and_cup(builder, path, .298, 1, .25),
                lambda: relief._append_acorn(builder, .298, 1),
                lambda: relief._retain_cup(path),
            ):
                with self.assertRaisesRegex(RuntimeError, "duplicate acorn skin"):
                    attempt()
                self.assertEqual((builder.vertices, builder.faces), ([], []))
                self.assertEqual(path.read_bytes(), b"unchanged")
        self.assertEqual("4dd62f48fc7a614e7d6c6bacac3a8d72df20b97f19530e1d08f9cf5ac094b326",
                         sha256(MESH_ROOT / "finial_balanos.obj"))
