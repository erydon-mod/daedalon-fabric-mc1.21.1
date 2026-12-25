"""Compile the placed OBJ definitions into material-independent, server-side hit shapes."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

if __package__:
    from .apply_optimized_meshes import collision_meshes
else:
    from apply_optimized_meshes import collision_meshes

ROOT = Path(__file__).resolve().parents[1]
MESH = ROOT / 'src/main/resources/assets/daedalon/models/mesh'
OUTPUT = ROOT / 'src/main/resources/data/daedalon/geometry/decor_collision.bin.gz'


def definitions():
    # Both the compiler and the independent ray audit read this same manifest.
    # Removed pedestals and closed urn mouths must also disappear from picking.
    overrides = collision_meshes()
    for file in sorted(MESH.glob('*.json')):
        name = file.stem
        if name.endswith('_item') or name.startswith('monopteros_') or name == 'olympian_god_medallion':
            continue
        if name in ('glaux_head_mid', 'glaux_head_far'):
            continue
        if name in overrides:
            path, model = overrides[name]
            obj = os.path.relpath(path, MESH)
        else:
            model = json.loads(file.read_text())
            obj = Path(model['obj']).name
        if name == 'glaux_head_near':
            # The head renderer supplies this pivot in owner coordinates; the collision belongs to the upper cell.
            x, y, z = json.loads((MESH.parents[1] / 'glaux/rig.json').read_text())['pivot']
            model['translate'] = [x + .5, y - 1, z + .5]
        args = [name, obj, str(model.get('fit_to_block', True)).lower(),
                *map(str, model.get('scale', [1] * 3)), *map(str, model.get('translate', [0] * 3))]
        yield '\t'.join(args)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--check', action='store_true')
    parser.add_argument('--audit', action='store_true', help='Measure solid/empty ray agreement independently against OBJ triangles')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as temp:
        temp = Path(temp)
        manifest = temp / 'meshes.tsv'
        manifest.write_text('\n'.join(definitions()) + '\n', encoding='utf-8')
        sources = ('DecorCollisionCompiler.java', 'DecorCollisionAudit.java', 'SculptureCollision.java',
                   'SculptureSupportCollision.java')
        subprocess.run(['javac', '--release', '17', '-d', str(temp),
                        *(str(ROOT / 'tools' / source) for source in sources)], check=True)
        result = temp / 'collision.gz'
        subprocess.run(['java', '-Xmx1G', '-cp', str(temp), 'DecorCollisionCompiler',
                        str(MESH), str(manifest), str(result)], check=True)
        if args.check or args.audit:
            if not OUTPUT.exists() or OUTPUT.read_bytes() != result.read_bytes():
                raise SystemExit('Regenerate decor_collision.bin.gz from the placed OBJ definitions')
        else:
            OUTPUT.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(result, OUTPUT)
        if args.audit:
            report = ROOT / 'build/reports/decor-collision.csv'
            report.parent.mkdir(parents=True, exist_ok=True)
            subprocess.run(['java', '-Xmx1G', '-cp', str(temp), 'DecorCollisionAudit',
                            str(MESH), str(manifest), str(OUTPUT), str(report)], check=True)


if __name__ == '__main__':
    main()
