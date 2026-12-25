"""Build the opt-in all-block FPS gallery datapack for a fresh, disposable 1.20.1 flat world.

Run: python tools/generate_fps_fixture.py --output build/fps-fixture --jar PATH_TO_DAEDALON
Put daedalon_bench.zip in the fresh world's datapacks directory before first load.
Setup is automatic. /data get storage daedalon_bench:status reports its progress.
coverage.csv locates every ID. An independent save audit can use the same coordinates.
"""
from __future__ import annotations

import argparse
import csv
import json
from collections import defaultdict
from dataclasses import dataclass, field
from itertools import zip_longest
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

from audit_daedalon_jar import GENERATOR, INTERNAL_BLOCK_IDS


ROOT = Path(__file__).resolve().parents[1]
WIDTH = 240
FLOOR = 79
Y = FLOOR + 1
NS = "daedalon_bench"
STATUS = "storage daedalon_bench:status"
OBJ = "ddbench"
MIXED_MARKER = (120, 79, 100)
CONTROL_MARKER = (-400, 79, -400)
CAMERAS = {
    "stationary": {"feet": [120.5, 86, 99.5], "yaw": 0, "pitch": 12},
    "flight": {"from": [53.5, 85, 90.5], "to": [185.5, 85, 90.5], "yaw": 18, "pitch": 12},
    "control": {"feet": [-399.5, 86, -399.5], "yaw": 0, "pitch": 12},
}


def xyz(pos: tuple[int, int, int]) -> str:
    return " ".join(map(str, pos))


@dataclass
class Exhibit:
    block: str
    pos: tuple[int, int, int]
    family: str
    state: str = ""
    owner: str = ""
    # World edits in addition to the anchor (paired blocks and wall supports).
    before: list[str] = field(default_factory=list)
    after: list[str] = field(default_factory=list)
    checks: list[str] = field(default_factory=list)

    def target(self) -> str:
        return f"daedalon:{self.block}" + (f"[{self.state}]" if self.state else "")


def spacing(family: str) -> int:
    if family in GENERATOR.FOUNTAIN_BASIN_FAMILIES or family == "monopteros_dome":
        return 6
    if family in GENERATOR.WIDTH_FAMILIES or family == "obeliskos_monument":
        return 4
    return 3


def gallery():
    # Interleave families by material so a normal stationary view samples many meshes.
    groups = defaultdict(list)
    for family in GENERATOR.ALL_FAMILIES:
        groups[spacing(family)].append([(family, block) for block in GENERATOR.family_block_ids(family)])
    for block in GENERATOR.ADDITIONAL_BLOCK_IDS:
        groups[3].append([(block, block)])

    exhibits, helpers = [], []
    first = set()
    z_start = 0
    for pitch, families in sorted(groups.items()):
        cells = [cell for variants in zip_longest(*families) for cell in variants if cell is not None]
        columns = WIDTH // pitch
        for index, (family, block) in enumerate(cells):
            x = index % columns * pitch + pitch // 2
            z = z_start + index // columns * pitch + pitch // 2
            item = Exhibit(block, (x, Y, z), family)
            first_family = family not in first
            first.add(family)
            if block == "glaux":
                item.state = "half=lower,facing=south"
                upper = f"{x} {Y+1} {z} daedalon:glaux[half=upper,facing=south]"
                item.after.append("setblock " + upper)
                item.checks.append(upper)
            elif family in GENERATOR.PANEL_FAMILIES or family in GENERATOR.CORBEL_FAMILIES:
                # Display wall-mounted work on the south face of a solid backing.
                item.state = "facing=south"
                item.before.append(f"setblock {x} {Y} {z-1} minecraft:smooth_stone")
            elif family in ("louterion_basin", "pege_fountain"):
                item.state = "waterlogged=true"
            elif family in GENERATOR.FOUNTAIN_BASIN_FAMILIES:
                item.state = "waterlogged=true,size=medium"
                if first_family and family == "gothic_fountain_basin":
                    helpers.append(Exhibit("fountain_basin_part", (x+1, Y, z), family,
                                           "offset_x=3,offset_y=0,offset_z=2", block))
            elif family == "monopteros_dome":
                item.state = "diameter=4"
                if first_family:
                    helpers.append(Exhibit("monopteros_part", (x+2, Y, z), family,
                                           "offset_x=6,offset_y=0,offset_z=4", block))
            elif first_family and family == "byzantine":
                item.state = "size=double"
                helpers.append(Exhibit("capital_part", (x+1, Y, z), family,
                                       "offset_x=1,offset_y=0,offset_z=0", block))
            elif first_family and family == "obeliskos_monument":
                item.state = "size=large"
                helpers.append(Exhibit("obeliskos_part", (x, Y+1, z), family,
                                       "offset_x=1,offset_y=1,offset_z=1", block))
            elif first_family and family == "georgian_lantern":
                # Ceiling, one extension with canopy, owner, and its real lower helper.
                item.pos = (x, Y+2, z)
                item.state = "mount=hanging,size=large,canopy=false"
                item.before.append(f"setblock {x} {Y+4} {z} minecraft:smooth_stone")
                chain = Exhibit("lantern_chain", (x, Y+3, z), family, "canopy=true,size=large", block)
                item.after.append(f"setblock {xyz(chain.pos)} {chain.target()}")
                helpers.extend([chain, Exhibit("lantern_part", (x, Y+1, z), family, "offset_y=0", block)])
            exhibits.append(item)
        z_start += (len(cells)+columns-1) // columns * pitch
    return exhibits, helpers, z_start


def validate_catalogue(exhibits, helpers, jar):
    prefix = "assets/daedalon/blockstates/"
    ids = [entry.block for entry in exhibits + helpers]
    if len(ids) != len(set(ids)) or {entry.block for entry in helpers} != INTERNAL_BLOCK_IDS:
        raise ValueError("Duplicate block or missing internal assembly witness")
    if len({entry.pos for entry in exhibits + helpers}) != len(ids):
        raise ValueError("Two coverage entries share a position")
    source = {p.stem for p in (ROOT / "src/main/resources" / prefix).glob("*.json")}
    if set(ids) != source:
        raise ValueError(f"Fixture/source blockstate difference: {sorted(set(ids) ^ source)}")
    if jar:
        with ZipFile(jar) as archive:
            installed = {n[len(prefix):-5] for n in archive.namelist() if n.startswith(prefix) and n.endswith(".json")}
        if set(ids) != installed:
            raise ValueError(f"Fixture/JAR blockstate difference: {sorted(set(ids) ^ installed)}")


def generate(output: Path, jar: Path | None):
    exhibits, helpers, depth = gallery()
    validate_catalogue(exhibits, helpers, jar)
    coverage = exhibits + helpers
    expected = len(coverage)
    chunks = [(x, z) for x in range(0, WIDTH, 16) for z in range(0, depth, 16)]
    if len(chunks) > 256:
        raise ValueError("Gallery exceeds the vanilla limit for one forceload rectangle")
    output.mkdir(parents=True, exist_ok=True)
    with (output / "coverage.csv").open("w", encoding="utf-8", newline="") as stream:
        table = csv.writer(stream, lineterminator="\n")
        table.writerow(["id", "x", "y", "z", "state", "family", "owner"])
        for item in coverage:
            table.writerow([f"daedalon:{item.block}", *item.pos, item.state, item.family,
                            f"daedalon:{item.owner}" if item.owner else ""])
    cameras = {"bounds": {"min": [0, FLOOR, 0], "max": [WIDTH-1, Y+5, depth-1]},
               "ready_markers": [MIXED_MARKER, CONTROL_MARKER], "poses": CAMERAS}
    (output / "cameras.json").write_text(json.dumps(cameras, indent=2) + "\n", encoding="utf-8")
    files = {}

    def function(name, commands):
        files[f"data/{NS}/functions/{name}.mcfunction"] = "\n".join(commands) + "\n"

    files["pack.mcmeta"] = json.dumps({"pack": {"pack_format": 15, "description": "Daedalon FPS gallery (fresh flat test world only)"}})
    files["data/minecraft/tags/functions/load.json"] = json.dumps({"values": [NS + ":load"]})
    bounds = f"0 0 {WIDTH-1} {depth-1}"
    control = f"{CONTROL_MARKER[0]} {CONTROL_MARKER[2]}"
    function("load", [
        f'execute unless data {STATUS} {{state:"ready"}} unless data {STATUS} {{state:"failed"}} run function {NS}:start',
    ])
    function("start", [
        f"scoreboard objectives add {OBJ} dummy",
        f'data merge {STATUS} {{state:"loading_chunks",expected:{expected},verified:0,missing:[]}}',
        "gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false",
        "time set noon", "weather clear", f"forceload add {bounds}", f"forceload add {control}",
        f"schedule function {NS}:wait_loaded 20t replace",
    ])
    function("wait_loaded", [
        f"scoreboard players set #pending {OBJ} 0",
        *[f"execute unless loaded {x} {Y} {z} run scoreboard players add #pending {OBJ} 1"
          for x, z in chunks + [(CONTROL_MARKER[0], CONTROL_MARKER[2])]],
        f"execute store result {STATUS} pendingChunks int 1 run scoreboard players get #pending {OBJ}",
        f"execute if score #pending {OBJ} matches 1.. run schedule function {NS}:wait_loaded 20t replace",
        f"execute if score #pending {OBJ} matches 0 run schedule function {NS}:build/000 1t replace",
    ])

    # A chunk at a time limits individual tick cost and avoids vanilla's command chain limit.
    owners_by_chunk = defaultdict(list)
    for item in exhibits:
        x, _, z = item.pos
        owners_by_chunk[(x//16*16, z//16*16)].append(item)
    for i, (x, z) in enumerate(chunks):
        batch = [f'data merge {STATUS} {{state:"building",batch:{i+1},batches:{len(chunks)}}}',
                 f"fill {x} {FLOOR} {z} {min(WIDTH-1,x+15)} {FLOOR} {min(depth-1,z+15)} minecraft:smooth_stone"]
        for item in owners_by_chunk[(x, z)]:
            batch.extend(item.before)
            batch.append(f"setblock {xyz(item.pos)} {item.target()}")
            batch.extend(item.after)
        if i+1 < len(chunks):
            batch.append(f"schedule function {NS}:build/{i+1:03d} 1t replace")
        else:
            batch.extend([f'data modify {STATUS} state set value "settling"',
                          f"schedule function {NS}:audit 100t replace"])
        function(f"build/{i:03d}", batch)

    function("audit", [f'data merge {STATUS} {{state:"auditing",missing:[]}}',
                       f"scoreboard players set #verified {OBJ} 0", f"function {NS}:audit/000"])
    for offset in range(0, expected, 100):
        batch = []
        for item in coverage[offset:offset+100]:
            checks = [f"{xyz(item.pos)} {item.target()}", *item.checks]
            conditions = " ".join(f"if block {target}" for target in checks)
            batch.append(f"execute {conditions} run scoreboard players add #verified {OBJ} 1")
            for target in checks:
                batch.append(f'execute unless block {target} run data modify {STATUS} missing append value "daedalon:{item.block}"')
        following = f"audit/{offset//100+1:03d}" if offset+100 < expected else "finish"
        batch.append(f"schedule function {NS}:{following} 1t replace")
        function(f"audit/{offset//100:03d}", batch)
    function("finish", [
        f"execute store result {STATUS} verified int 1 run scoreboard players get #verified {OBJ}",
        f"execute if score #verified {OBJ} matches {expected} run function {NS}:ready",
        f'execute unless score #verified {OBJ} matches {expected} run data modify {STATUS} state set value "failed"',
        f"execute unless score #verified {OBJ} matches {expected} run say DAEDALON_BENCH_FAILED - inspect daedalon_bench:status",
        f"forceload remove {bounds}", f"forceload remove {control}",
    ])
    function("ready", [
        *[f"setblock {xyz(pos)} minecraft:polished_andesite" for pos in (MIXED_MARKER, CONTROL_MARKER)],
        f'data modify {STATUS} state set value "ready"',
        f"say DAEDALON_BENCH_READY {expected}/{expected}",
    ])
    target = output / "daedalon_bench.zip"
    with ZipFile(target, "w", compression=ZIP_DEFLATED) as archive:
        for name, content in sorted(files.items()):
            info = ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
            info.compress_type = ZIP_DEFLATED
            archive.writestr(info, content.encode("utf-8"))
    print(f"{target}: {len(exhibits)} public, {len(helpers)} internal, {len(chunks)} gallery chunks")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--jar", type=Path, help="Check the exact Daedalon JAR's blockstate ID inventory")
    args = parser.parse_args()
    generate(args.output, args.jar)
