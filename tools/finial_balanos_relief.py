"""The checked-in Balanos OBJ is the frozen source for all materials and poses."""

CONFLICT = (
    "Balanos rebuild frozen: the retained acanthus cup includes duplicate acorn "
    "skin at source Z 0.52..0.665. Fit a shared surface and validate leaf relief "
    "before regenerating finial_balanos.obj. No radial adjustment is permitted."
)


def frozen():
    raise RuntimeError(CONFLICT)


# Old Blender scripts may import these helper names directly. Stop before
# mutating their builders, the Blender scene or any output file.
def build_acorn_and_cup(builder, source_path, z0, z1, max_radius):
    frozen()


def _append_acorn(builder, z0, z1):
    frozen()


def _retain_cup(source_path):
    frozen()


if __name__ == "__main__":
    raise SystemExit(CONFLICT)
