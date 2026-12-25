"""Install the reviewed render meshes into the staged Daedalon resources."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re


ROOT = Path(__file__).resolve().parents[1]
ASSET_DIRECTORY = Path('assets/daedalon/models/mesh')
SOURCE_DIRECTORY = ROOT / 'src/main/resources' / ASSET_DIRECTORY
OPTIMIZED_DIRECTORY = ROOT / 'src/main/optimized-meshes'


def _manifest() -> dict:
    manifest = json.loads((OPTIMIZED_DIRECTORY / 'manifest.json').read_text(encoding='utf-8'))
    candidates = {path.name for path in OPTIMIZED_DIRECTORY.glob('*.obj')}
    if candidates != manifest.keys():
        raise ValueError('Optimized mesh files differ from their manifest')
    return manifest


def optimized_meshes() -> dict[str, bytes]:
    result = {}
    for name, expected in sorted(_manifest().items()):
        if re.fullmatch(r'[a-z0-9_]+\.obj', name) is None:
            raise ValueError(f'Invalid optimized mesh name {name}')
        source = (SOURCE_DIRECTORY / name).read_bytes()
        optimized = (OPTIMIZED_DIRECTORY / name).read_bytes()
        if hashlib.sha256(source).hexdigest() != expected['source_sha256']:
            raise ValueError(f'{name} changed after its optimized mesh was reviewed')
        if hashlib.sha256(optimized).hexdigest() != expected['optimized_sha256']:
            raise ValueError(f'{name} does not match the reviewed optimized mesh')
        result[name] = optimized
    return result


def _bounds(path: Path):
    points = (tuple(map(float, line.split()[1:4])) for line in path.read_bytes().splitlines()
              if line.startswith(b'v '))
    return [(min(axis), max(axis)) for axis in zip(*points)]


def sculpture_meshes() -> dict[str, tuple[Path, dict]]:
    """Sculptures with reviewed placement overrides for the staged resources."""
    return collision_meshes(sculptures_only=True)


def collision_meshes(*, sculptures_only: bool = False) -> dict[str, tuple[Path, dict]]:
    """Render and pick the same geometry where an edit changes the solid volume."""
    result = {}
    for name, record in _manifest().items():
        stem = record.get('sculpture')
        if not stem and not sculptures_only:
            stem = record.get('collision')
        if not stem:
            continue
        model = json.loads((SOURCE_DIRECTORY / (stem + '.json')).read_bytes())
        if stem in result or model['obj'] != 'daedalon:models/mesh/' + name:
            raise ValueError(f'Unexpected collision definition for {name}')
        path = OPTIMIZED_DIRECTORY / name
        if record.get('plinth_removed'):
            # Fitting the shorter mesh again would enlarge the figure. Keep the
            # original scale and horizontal pivot, lowering just the new sole to Y=0.
            bounds = _bounds(SOURCE_DIRECTORY / name)
            ground = _bounds(path)[1][0]
            if not model['fit_to_block'] or not bounds[1][0] < ground < bounds[1][1]:
                raise ValueError(f'Unexpected plinth removal for {name}')
            span = max(hi - lo for lo, hi in bounds)
            origin = [(lo + hi) / 2 for lo, hi in bounds]
            origin[1] = ground
            scale = [size / span for size in model['scale']]
            model['fit_to_block'] = False
            model['box_projection_span'] = max(*model['scale'], model.get('box_projection_span', 0))
            model['scale'] = scale
            model['translate'] = [base + delta - centre * factor for base, delta, centre, factor
                                  in zip((.5, 0, .5), model['translate'], origin, scale)]
        result[stem] = path, model
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('stage_root', type=Path)
    args = parser.parse_args()
    destination = args.stage_root / ASSET_DIRECTORY
    for name, data in optimized_meshes().items():
        staged = destination / name
        if not staged.is_file():
            raise FileNotFoundError(f'Staged mesh is missing {staged}')
        staged.write_bytes(data)
    for stem, (_, model) in sculpture_meshes().items():
        staged = destination / (stem + '.json')
        if json.loads(staged.read_bytes()) != model:
            staged.write_bytes((json.dumps(model, indent=2) + '\n').encode())


if __name__ == '__main__':
    main()
