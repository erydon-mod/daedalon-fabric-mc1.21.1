"""Capture matched gallery, flight and ordinary-scene frame times in a prepared test client."""
import argparse
import json
import os
from pathlib import Path
import statistics
import sys
import tempfile
import time


def publish_request(directory, identifier, action, scene=None, **parameters):
    if (directory / "results" / identifier).exists():
        raise ValueError(f"A result already exists for {identifier}")
    requests = directory / "requests"
    requests.mkdir(parents=True, exist_ok=True)
    payload = {**parameters, "id": identifier, "action": action}
    if scene is not None:
        payload["scene"] = scene
    descriptor, name = tempfile.mkstemp(dir=requests, prefix=".queue-", suffix=".tmp")
    try:
        with os.fdopen(descriptor, "w", encoding="utf-8") as stream:
            json.dump(payload, stream)
        os.link(name, requests / f"{identifier}.json")
    finally:
        Path(name).unlink(missing_ok=True)


def wait_for_result(directory, identifier, timeout):
    result = directory / "results" / identifier
    path = result / "status.json"
    previous_revision = None
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        try:
            metadata = path.stat()
            revision = (metadata.st_mtime_ns, metadata.st_size)
            # On Windows, an open destination can briefly block an atomic replacement.
            # Poll metadata and read each published revision once.
            if revision != previous_revision:
                status = json.loads(path.read_text(encoding="utf-8"))
                previous_revision = revision
                if status.get("state") == "COMPLETE":
                    return result
                if status.get("state") in {"INVALID", "TIMED_OUT", "FAILED"}:
                    raise ValueError(f"{identifier}: {status}")
        except FileNotFoundError:
            pass
        time.sleep(1)
    raise TimeoutError(f"No complete result for {identifier} within {timeout}s. Inspect {result}")


def run_series(args, recorder):
    instance = args.instance.resolve(strict=True)
    if not (instance / "DAEDALON_BENCHMARK_DISPOSABLE").is_file():
        raise ValueError("Disposable Daedalon benchmark marker is missing")
    helper = instance / "daedalon-benchmark"
    recorder_root = instance / "erydon-frame-recorder"
    recorder.check_id(args.id)
    recorder.check_id(f"{args.id}-control-fps-{args.runs}")
    directory = helper / "series" / args.id
    directory.mkdir(parents=True, exist_ok=False)
    summary_path = directory / "summary.json"
    summary = {"state": "RUNNING", "id": args.id, "repetitions": args.runs, "captures": []}

    def save():
        temporary = summary_path.with_suffix(".tmp")
        temporary.write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
        temporary.replace(summary_path)

    def perform_action(identifier, action, scene=None):
        publish_request(helper, identifier, action, scene)
        return wait_for_result(helper, identifier, 360)

    def capture_stationary(scene, repeat):
        pose_id = f"{args.id}-{scene}-pose-{repeat}"
        perform_action(pose_id, "pose", scene)
        identifier = f"{args.id}-{scene}-fps-{repeat}"
        recorder.queue(instance, identifier, warmup=10, duration=args.seconds, timeout=300)
        folder = wait_for_result(recorder_root, identifier, 315)
        stats = recorder.summarize(folder)
        snapshot = json.loads((folder / "runtime-before.json").read_text(encoding="utf-8"))
        stats.update(scene=scene, pose=pose_id, repetition=repeat, result=str(folder),
                     camera=snapshot["scene"]["camera"], framebuffer=snapshot["scene"]["framebuffer"],
                     vsync=snapshot["configuration"]["vsync"], fpsCap=snapshot["configuration"]["fpsCap"])
        return stats

    def record(stats):
        summary["captures"].append(stats)
        save()
        print(f'{stats["id"]}: {stats["averageFps"]:.2f} FPS, p99 {stats["p99FrameMs"]:.2f} ms', flush=True)

    save()
    try:
        for repeat in range(1, args.runs + 1):
            record(capture_stationary("heavy", repeat))
            identifier = f"{args.id}-flight-{repeat}"
            folder = perform_action(identifier, "flight")
            stats = recorder.summarize(folder)
            stats.update(scene="flight", repetition=repeat, result=str(folder))
            record(stats)
            record(capture_stationary("control", repeat))
        medians = {}
        for scene in ("heavy", "flight", "control"):
            runs = [item for item in summary["captures"] if item["scene"] == scene]
            if scene != "flight":
                for key in ("camera", "framebuffer", "vsync", "fpsCap"):
                    if any(run[key] != runs[0][key] for run in runs):
                        raise ValueError(f"{scene}: {key} changed between repetitions")
            medians[scene] = {key: statistics.median(run[key] for run in runs)
                              for key in ("averageFps", "p99FrameMs")}
        summary.update(state="COMPLETE", medians=medians)
    except (OSError, ValueError, KeyError, KeyboardInterrupt) as error:
        summary.update(state="INCOMPLETE", reason=str(error) or type(error).__name__)
        raise
    finally:
        save()
    print(summary_path)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--instance", type=Path, required=True)
    parser.add_argument("--id", required=True, help="Unique name for this series")
    parser.add_argument("--runs", type=int, default=3, choices=range(1, 11))
    parser.add_argument("--seconds", type=int, default=40, choices=range(1, 121), metavar="1..120",
                        help="Stationary capture duration (flight uses the fixed fixture route)")
    default_tools = Path(__file__).resolve().parents[2] / "erydon-public" / "tools"
    parser.add_argument("--recorder-tools", type=Path, default=default_tools,
                        help="Directory containing ERYDON's original frame_recorder.py")
    args = parser.parse_args()
    if not (args.recorder_tools / "frame_recorder.py").is_file():
        parser.error("Cannot find frame_recorder.py. Supply the ERYDON tools directory.")
    sys.path.insert(0, str(args.recorder_tools.resolve()))
    import frame_recorder
    try:
        run_series(args, frame_recorder)
    except (OSError, ValueError, KeyError) as error:
        parser.exit(1, str(error) + "\n")


if __name__ == "__main__":
    main()
