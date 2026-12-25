"""Verify a saved Minecraft 1.20.1 benchmark world against its gallery CSV and Daedalon JAR.

Usage: python tools/verify_benchmark_save.py WORLD coverage.csv daedalon.jar
Requires nbtlib. Read the overworld after a save-all flush or clean shutdown.
"""
import argparse
import csv
import gzip
import io
import json
import sys
import zipfile
import zlib
from collections import defaultdict
from pathlib import Path

import nbtlib


def load_chunk(region, cx, cz):
    region.seek(4 * ((cx % 32) + 32 * (cz % 32)))
    location = int.from_bytes(region.read(4), "big")
    if not location:
        return None
    region.seek((location >> 8) * 4096)
    size = int.from_bytes(region.read(4), "big")
    compression = region.read(1)
    if not 1 <= size <= (location & 255) * 4096 - 4:
        raise ValueError(f"Invalid saved chunk length at {cx}, {cz}")
    payload = region.read(size - 1)
    if compression == b"\x02":
        payload = zlib.decompress(payload)
    elif compression == b"\x01":
        payload = gzip.decompress(payload)
    elif compression != b"\x03":
        raise ValueError(f"Unsupported region compression at {cx}, {cz}: {compression.hex()}")
    tag = nbtlib.File.parse(io.BytesIO(payload))
    if (int(tag["xPos"]), int(tag["zPos"])) != (cx, cz):
        raise ValueError(f"Saved chunk coordinates disagree at {cx}, {cz}")
    return {int(section["Y"]): section["block_states"]
            for section in tag["sections"] if "block_states" in section}


def block_at(sections, x, y, z):
    states = sections.get(y // 16)
    if states is None:
        return "minecraft:air"
    palette = states["palette"]
    index = 0
    if len(palette) > 1:
        bits = max(4, (len(palette) - 1).bit_length())
        index_in_section = (y % 16) * 256 + (z % 16) * 16 + (x % 16)
        word, slot = divmod(index_in_section, 64 // bits)
        index = (int(states["data"][word]) >> (slot * bits)) & ((1 << bits) - 1)
    return str(palette[index]["Name"])


def verify(world, manifest, jar, registry=None):
    prefix = "assets/daedalon/blockstates/"
    with zipfile.ZipFile(jar) as archive:
        expected = {"daedalon:" + name[len(prefix):-5] for name in archive.namelist()
                    if name.startswith(prefix) and name.endswith(".json")}
    if not expected:
        raise ValueError("No Daedalon blockstates found in the input JAR")
    runtime_ids = None
    if registry:
        values = json.loads(registry.read_text(encoding="utf-8"))
        if not isinstance(values, list) or not all(
            isinstance(value, str) and value.startswith("daedalon:") for value in values
        ):
            raise ValueError("Expected a JSON array of Daedalon block identifiers")
        runtime_ids = set(values)
        if not runtime_ids or len(runtime_ids) != len(values):
            raise ValueError("Runtime registry is empty or contains duplicate IDs")

    by_region = defaultdict(lambda: defaultdict(list))
    listed = set()
    positions = set()
    with manifest.open(encoding="utf-8-sig", newline="") as handle:
        for row in csv.DictReader(handle):
            block = row["id"]
            x, y, z = (int(row[key]) for key in ("x", "y", "z"))
            if block in listed or (x, y, z) in positions:
                raise ValueError(f"Duplicate gallery ID or coordinates: {block}, {(x, y, z)}")
            listed.add(block)
            positions.add((x, y, z))
            by_region[x // 512, z // 512][x // 16, z // 16].append((block, x, y, z))

    mismatches = []
    checked = set()
    for (rx, rz), chunks in by_region.items():
        path = world / "region" / f"r.{rx}.{rz}.mca"
        if not path.is_file():
            continue
        with path.open("rb") as region:
            for (cx, cz), entries in chunks.items():
                sections = load_chunk(region, cx, cz)
                if sections is None:
                    continue
                for block, x, y, z in entries:
                    found = block_at(sections, x, y, z)
                    checked.add(block)
                    if found != block:
                        mismatches.append(dict(expected=block, found=found, x=x, y=y, z=z))
    valid = listed == checked == expected and not mismatches
    report = {
        "valid": valid,
        "jarIds": len(expected),
        "manifestIds": len(listed),
        "savedMatches": len(checked) - len(mismatches),
        "missingFromManifest": sorted(expected - listed),
        "unexpectedInManifest": sorted(listed - expected),
        "unsaved": sorted(listed - checked),
        "mismatches": mismatches,
    }
    if runtime_ids is not None:
        report.update(valid=valid and expected == runtime_ids, registryIds=len(runtime_ids),
                      onlyInRegistry=sorted(runtime_ids - expected),
                      absentFromRegistry=sorted(expected - runtime_ids))
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("jar", type=Path)
    parser.add_argument("--registry", type=Path, help="JSON ID list from the running Fabric registry")
    parser.add_argument("--output", type=Path, help="Also save the complete JSON audit")
    args = parser.parse_args()
    report = verify(args.world, args.manifest, args.jar, args.registry)
    result = json.dumps(report, indent=2)
    if args.output:
        args.output.write_text(result + "\n", encoding="utf-8")
    print(result)
    return 0 if report["valid"] else 1


if __name__ == "__main__":
    sys.exit(main())
