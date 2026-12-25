"""Provision and launch a private Minecraft 1.20.1 Fabric FPS benchmark on Windows.

Python 3.11+ and nbtlib are required. Use --help for the three commands. The
benchmark stays in build/performance-benchmark and uses a fresh local world.
"""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import time
from zipfile import ZipFile

import nbtlib as nbt


ROOT = Path(__file__).resolve().parents[1]
OUTPUT = ROOT / "build" / "performance-benchmark"
CLIENT = OUTPUT / "client"
WORLD = "Daedalon Showcase"
PACK = "daedalon_bench.zip"
MARKER = "DAEDALON_BENCHMARK_DISPOSABLE"


def sha256(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def write_json(path, value):
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def require_disposable():
    if CLIENT.resolve() != CLIENT or (CLIENT / MARKER).read_text("utf-8").strip() != WORLD:
        raise ValueError("Expected the marked disposable client under this project's build directory")
    for relative in ("options.txt", "launch.args", "mods", "saves", f"saves/{WORLD}"):
        path = CLIENT / relative
        if path.resolve() != path:
            raise ValueError(f"Redirected benchmark path: {path}")


def ensure_game_closed():
    # Return IDs only. Launch command lines from other profiles may contain credentials.
    query = (
        "Get-CimInstance Win32_Process -Filter \"name='java.exe' OR name='javaw.exe'\" "
        "| Where-Object { $_.CommandLine -match "
        "'KnotClient|devlaunchinjector.Main|minecraft.client.main.Main|net.minecraft.launchwrapper|"
        "build[\\\\/]performance-benchmark[\\\\/]client[\\\\/]launch.args|--quickPlaySingleplayer' } "
        "| Select-Object -ExpandProperty ProcessId"
    )
    ids = subprocess.check_output(["powershell.exe", "-NoProfile", "-Command", query], text=True).strip()
    if ids:
        raise RuntimeError(f"A Minecraft client is already running (PID {ids})")


def write_world(folder, datapack):
    """Create a fresh flat overworld whose grass surface has Y=78."""
    from nbtlib import Byte, Compound, Int, List, Long, String, parse_nbt

    overworld = parse_nbt(
        '{type:"minecraft:overworld",generator:{type:"minecraft:flat",settings:{biome:"minecraft:plains",'
        'features:0b,lakes:0b,structure_overrides:[],layers:[{block:"minecraft:bedrock",height:1},'
        '{block:"minecraft:stone",height:141},{block:"minecraft:grass_block",height:1}]}}}'
    )
    dimensions = Compound({"minecraft:overworld": overworld})
    for dimension, biome_source in (
        ("the_nether", '{type:"minecraft:multi_noise",preset:"minecraft:nether"}'),
        ("the_end", '{type:"minecraft:the_end"}'),
    ):
        settings = "nether" if dimension == "the_nether" else "end"
        dimensions["minecraft:" + dimension] = Compound({
            "type": String("minecraft:" + dimension), "generator": Compound({
                "type": String("minecraft:noise"), "settings": String("minecraft:" + settings),
                "biome_source": parse_nbt(biome_source),
            }),
        })
    enabled = List[String](["vanilla", "fabric", "file/" + PACK])
    rules = {key: String("false") for key in (
        "doMobSpawning", "doDaylightCycle", "doWeatherCycle", "doPatrolSpawning", "doTraderSpawning",
        "doFireTick", "commandBlockOutput", "logAdminCommands",
    )}
    rules.update(spawnRadius=String("0"), randomTickSpeed=String("0"))
    level = Compound({
        "LevelName": String(WORLD), "version": Int(19133), "DataVersion": Int(3465),
        "Version": parse_nbt('{Id:3465,Name:"1.20.1",Series:"main",Snapshot:0b}'),
        "WorldGenSettings": Compound({"seed": Long(20261126), "bonus_chest": Byte(0),
                                     "generate_features": Byte(0), "dimensions": dimensions}),
        "enabled_features": List[String](["minecraft:vanilla"]),
        "DataPacks": Compound({"Enabled": enabled, "Disabled": List[String](["bundle"])}),
        "GameType": Int(1), "Difficulty": Byte(0), "allowCommands": Byte(1), "initialized": Byte(1),
        "DragonFight": parse_nbt("{NeedsStateScanning:1b,DragonKilled:0b,PreviouslyKilled:0b}"),
        "LastPlayed": Long(int(time.time() * 1000)), "DayTime": Long(6000), "Time": Long(6000),
        "SpawnX": Int(32), "SpawnY": Int(80), "SpawnZ": Int(32), "GameRules": Compound(rules),
    })
    (folder / "datapacks").mkdir(parents=True)
    shutil.copyfile(datapack, folder / "datapacks" / PACK)
    nbt.File(Compound({"Data": level})).save(str(folder / "level.dat"), gzipped=True)


def pack_name(name):
    if Path(name).name != name or not name or name in {".", ".."}:
        raise ValueError(f"Invalid pack name {name!r}")
    return name


def copy_profile(profile, dest):
    manifest = {}
    for folder in ("config", "defaultconfigs"):
        if (profile / folder).is_dir():
            shutil.copytree(profile / folder, dest / folder,
                            ignore=shutil.ignore_patterns("*backup*", "*.bak", "*.old", "*.log", "*.lock"))
    options_path = profile / "options.txt"
    options = options_path.read_text("utf-8")
    packs = json.loads(re.search(r"^resourcePacks:(.+)$", options, re.M)[1])
    iris = profile / "config" / "iris.properties"
    shader_match = re.search(r"^shaderPack=(.*)$", iris.read_text("utf-8"), re.M) if iris.is_file() else None
    shader = pack_name(shader_match[1].strip()) if shader_match and shader_match[1].strip() else None
    sources = sorted((profile / "mods").glob("*.jar"))
    sources.extend(profile / "resourcepacks" / pack_name(pack[5:]) for pack in packs if pack.startswith("file/"))
    if shader:
        sources.append(profile / "shaderpacks" / shader)
        shader_settings = profile / "shaderpacks" / (shader + ".txt")
        if shader_settings.is_file():
            sources.append(shader_settings)
    for source in sources:
        if not source.exists() or not source.resolve().is_relative_to(profile):
            raise ValueError(f"Missing or redirected runtime input: {source}")
        files = sorted(p for p in source.rglob("*") if p.is_file()) if source.is_dir() else [source]
        for path in files:
            key = path.relative_to(profile)
            destination = dest / key
            destination.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(path, destination)
            expected = sha256(path)
            if sha256(destination) != expected:
                raise OSError(f"Copy verification failed: {key}")
            manifest[key.as_posix()] = expected
    (dest / "options.txt").write_text(options.replace("pauseOnLostFocus:true", "pauseOnLostFocus:false"), "utf-8")
    if iris.is_file():
        manifest["config/iris.properties"] = sha256(dest / "config" / "iris.properties")
    return {"origin": str(profile), "shader": shader, "resourcePackOrder": packs, "files": manifest,
            "sourceOptionsHash": sha256(options_path), "setupOptionsHash": sha256(dest / "options.txt")}


def launch_arguments(options, profile, install):
    game = install / "versions" / "1.20.1" / "1.20.1.jar"
    vanilla = json.loads(game.with_suffix(".json").read_text("utf-8"))
    profile_meta = json.loads((profile / "minecraftinstance.json").read_text("utf-8"))
    loader = profile_meta["baseModLoader"]
    if profile_meta["gameVersion"] != "1.20.1" or not loader["name"].startswith("fabric-"):
        raise ValueError("A Fabric Minecraft 1.20.1 CurseForge profile is required")

    def coordinate(name):
        group, artifact, version = name.split(":")
        return install / "libraries" / group.replace(".", "/") / artifact / version / f"{artifact}-{version}.jar"

    loader_jar = coordinate("net.fabricmc:fabric-loader:" + loader["forgeVersion"])
    with ZipFile(loader_jar) as archive:
        fabric = json.loads(archive.read("fabric-installer.json"))
    paths = []
    for entry in vanilla["libraries"]:
        allowed = not entry.get("rules")
        for rule in entry.get("rules", []):
            system = rule.get("os", {})
            if system.get("name", "windows") == "windows" and system.get("arch", "x64") == "x64":
                allowed = rule["action"] == "allow"
        if allowed:
            paths.append(install / "libraries" / entry["downloads"]["artifact"]["path"])
    for section in ("common", "client"):
        paths.extend(coordinate(lib["name"]) for lib in fabric["libraries"][section])
    paths.extend([loader_jar, coordinate("net.fabricmc:intermediary:1.20.1"), game])
    for path in [options.java, *paths]:
        if not path.is_file():
            raise FileNotFoundError(path)
    return [
        *options.jvm_arg, "-Dfile.encoding=UTF-8", "-Ddaedalon.bench=true",
        "-Dfabric.gameJarPath=" + game.as_posix(), "-classpath", os.pathsep.join(p.as_posix() for p in paths),
        fabric["mainClass"]["client"], "--gameDir", CLIENT.as_posix(), "--version", "1.20.1", "--assetsDir",
        (install / "assets").as_posix(), "--assetIndex", vanilla["assetIndex"]["id"],
        "--username", "DaedalonTest", "--uuid", "3a2793a8a903567ab1734f7d9e448bf9", "--accessToken", "0",
        "--userType", "legacy", "--width", str(options.width), "--height", str(options.height),
        "--quickPlaySingleplayer", WORLD,
    ]


def prepare(options):
    profile, install = options.profile.resolve(strict=True), options.install.resolve(strict=True)
    if CLIENT.resolve() != CLIENT or any(
        CLIENT.is_relative_to(p) or p.is_relative_to(CLIENT) for p in (profile, install)
    ):
        raise ValueError("Benchmark and input directories must be independent")
    if CLIENT.exists():
        raise FileExistsError(f"The benchmark client already exists: {CLIENT}")
    if not options.jvm_arg:
        options.jvm_arg = ["-Xms2G", "-Xmx12G"]
    if options.width <= 0 or options.height <= 0:
        raise ValueError("Framebuffer dimensions must be positive")
    with ZipFile(options.fixture) as archive:
        if "pack.mcmeta" not in archive.namelist():
            raise ValueError("The fixture must be a datapack ZIP")
    args = launch_arguments(options, profile, install)
    OUTPUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="provision-", dir=OUTPUT) as staging:
        clone = Path(staging) / "client"
        clone.mkdir()
        manifest = copy_profile(profile, clone)
        manifest.update(jvm=str(options.java.resolve(strict=True)), jvmArgs=options.jvm_arg,
                        requestedFramebuffer=[options.width, options.height], fixtureSha256=sha256(options.fixture))
        write_world(clone / "saves" / WORLD, options.fixture)
        (clone / MARKER).write_text(WORLD + "\n", "utf-8")
        (clone / "launch.args").write_text("\n".join(json.dumps(arg, ensure_ascii=False) for arg in args) + "\n", "utf-8")
        write_json(Path(staging) / "installation-manifest.json", manifest)
        clone.rename(CLIENT)
        (Path(staging) / "installation-manifest.json").replace(OUTPUT / "installation-manifest.json")


def uncap():
    require_disposable()
    ensure_game_closed()
    path = CLIENT / "options.txt"
    options = path.read_text("utf-8")
    for key, value in (("enableVsync", "false"), ("maxFps", "260")):
        options, count = re.subn(rf"^{key}:[^\r\n]*", key + ":" + value, options, flags=re.M)
        if count != 1:
            raise ValueError(f"Expected one value for {key}")
    path.write_text(options, "utf-8")
    write_json(OUTPUT / "uncapped-mode.json", {"enableVsync": False, "maxFps": 260, "optionsSha256": sha256(path)})


def launch():
    require_disposable()
    ensure_game_closed()
    world = CLIENT / "saves" / WORLD
    if not (world / "level.dat").is_file() or not (world / "datapacks" / PACK).is_file():
        raise FileNotFoundError("The benchmark world and its fixture datapack must exist")
    argfile = CLIENT / "launch.args"
    args = [json.loads(line) for line in argfile.read_text("utf-8").splitlines()]
    for key, expected in (("--gameDir", CLIENT.as_posix()), ("--quickPlaySingleplayer", WORLD)):
        if args.count(key) != 1 or args[args.index(key) + 1] != expected:
            raise ValueError(f"Invalid benchmark {key}")
    metadata = json.loads((OUTPUT / "installation-manifest.json").read_text("utf-8"))
    with (CLIENT / "production-game.log").open("wb", buffering=0) as log:
        proc = subprocess.Popen([metadata["jvm"], "@" + str(argfile)], cwd=CLIENT, stdout=log,
                                stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, creationflags=subprocess.CREATE_NO_WINDOW)
    (CLIENT / "child.pid").write_text(f"{proc.pid}\n", "utf-8")
    print(f"Started disposable client PID {proc.pid}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    setup = commands.add_parser("prepare", help="Create and hash-check the isolated client")
    for name in ("profile", "install", "java", "fixture"):
        setup.add_argument("--" + name, type=Path, required=True)
    setup.add_argument("--width", type=int, required=True)
    setup.add_argument("--height", type=int, required=True)
    setup.add_argument("--jvm-arg", action="append", help="Repeat e.g. --jvm-arg=-Xmx12G to match the reference runtime")
    commands.add_parser("uncap", help="Set identical unlimited-FPS timing conditions in the closed disposable client")
    commands.add_parser("launch", help="Start the isolated client and enter Daedalon Showcase")
    options = parser.parse_args()
    if os.name != "nt":
        parser.error("This packaged-client launcher supports Windows")
    if OUTPUT.resolve() != OUTPUT:
        parser.error("The benchmark directory must be inside the checkout")
    import msvcrt
    OUTPUT.mkdir(parents=True, exist_ok=True)
    with (OUTPUT / "operation.lock").open("a+b") as lock:
        lock.seek(0)
        try:
            msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
        except OSError:
            parser.error("Another benchmark setup or launch operation is active")
        if options.command == "prepare":
            prepare(options)
        elif options.command == "uncap":
            uncap()
        else:
            launch()


if __name__ == "__main__":
    main()
