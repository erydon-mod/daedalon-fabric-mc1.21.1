# Daedalon FPS benchmark

The benchmark uses a disposable Fabric 1.20.1 instance, the production mod JARs and a flat world called `Daedalon Showcase`. Its gallery includes the material variants and hidden assembly parts. The saved gallery, a fixed camera and a scripted flight make it possible to rerun the same workload after an optimization. A separate fixed view provides a control away from the gallery.

## Preparing the world

Generate the datapack and its block coordinates against the installed Daedalon JAR:

```powershell
python tools/generate_fps_fixture.py --jar "<installed Daedalon JAR>" --output build/performance-benchmark/fixture
```

Run `python tools/prepare_benchmark_client.py prepare --help` to see the input paths for the CurseForge profile, Minecraft installation, Java executable and datapack ZIP. Supply the real framebuffer dimensions and JVM settings of the reference profile. The provisioner creates the test client in `build/performance-benchmark/client`. A Gradle clean removes this directory. The setup requires Python 3.11+ with `nbtlib`.

Once the helper is installed, use `python tools/prepare_benchmark_client.py launch` to open the prepared world. On the first visit the datapack builds the gallery and checks the placed blocks. It writes its result to Minecraft storage `daedalon_bench:status`. The launcher uses an offline test identity. The single-player benchmark runs locally.

## Measuring a prepared instance

### Optional Complementary triangle checks

To test more Complementary versions in one instance, set
`experimentalTerrain=true` in its `config/erydon-complementary.properties`
and restart Minecraft. ERYDON reads the same setting for its independent
solid-terrain optimisation. The JVM argument
`-Derydon.experimental.complementaryTerrain=true` or `=false` takes precedence
over the file. With neither setting, only the previously reviewed shader
pairs use compact indices.

Daedalon can draw a packed triangle with three indices instead of six when
the duplicate vertex and empty triangle have no observable effect. It
checks the final linked solid and shadow shaders separately. Shadow programs
with voxel writes must retain the reviewed writer code and vertex alignment.
Player shadow writes, incompatible draw states and unknown programs use the
normal indices. Check the log for “Compact terrain indices active” in each
pass before attributing a timing change to this optimisation.

The source test `ComplementaryTriangleProofTest` accepts an optional
`DAEDALON_CU_STAGES` directory. Each subdirectory holds the post-Iris
`gbuffers_terrain.vsh` and `gbuffers_terrain.fsh` pair, optional ERYDON
`ordinary.fsh` and the available `shadow.vsh` and `shadow.fsh` pair.
Keep captured shaders outside the repository.

On 17 December 2026 the source checks passed on Unbound and Reimagined
r5.0 through r5.10.1 and two Unbound previews (r5.10_dev6 and r5.11_dev1).
Unbound r5.10.1 and r5.11_dev1 both used compact indices in the main and
shadow passes in a disposable 44-bust gallery. The short timing comparison
also enabled ERYDON's terrain optimisation. It cannot isolate Daedalon's
contribution. Retain the opt-in until a separate, repeatable comparison.

### Timed runs

Install the ERYDON Frame Recorder 1.1.2 and this project's standalone benchmark helper in the disposable instance. Build the helper with `gradlew.bat -PdaedalonBenchmark=true benchmarkClientJar` and copy `build/benchmark-tools/daedalon-benchmark-client-1.0.1.jar` into the clone's `mods` directory. Normal Daedalon mod builds exclude the helper. Keep the active mod list, shaders, resource-pack order, hardware, Java heap, resolution and visual settings matched across builds. Run `python tools/prepare_benchmark_client.py uncap` with the disposable client closed to turn VSync off and select Unlimited FPS for both builds.

With the named test world open, run the following from the Daedalon project:

```powershell
python tools/run_benchmark_series.py --instance build/performance-benchmark/client --id baseline-01
```

The script performs three repetitions. Each visits the gallery camera, measures a scripted flight, and visits the control camera. The original ERYDON recorder measures each stationary view. The helper drives and records the flight. A quick setup check can use `--runs 1 --seconds 5`. This shortens the stationary measurements only. Every run needs a fresh series ID.

Results are under `client/daedalon-benchmark/series/<id>/summary.json`. Each successful capture reports total frames divided by elapsed time, as well as its 99th-percentile frame interval. The summary includes the median across repetitions for each scene. Only completed captures are usable. A focus change, menu, resize or invalid route can invalidate a run. Keep the Minecraft window visible and focused during measurement. If the physical display is switched off, confirm the same framebuffer dimensions, focus and frame output before accepting data. Wait for other local workloads to settle and collect intensive profiling diagnostics in a separate run.

## Diagnosing shader program cost

Build the separate observer with `gradlew.bat -PdaedalonBenchmark=true benchmarkGpuDetailsJar`. For a diagnostic session, place `build/benchmark-tools/daedalon-gpu-details-1.0.1.jar` in the disposable instance and add `-Ddaedalon.bench.gpuDetails=true` to its Java arguments. The observer supports Frame Recorder 1.1.1 and 1.1.2 with Sodium 0.5.13 and Iris 1.7.6.

Position the camera at the heavy gallery or control, wait for the pose result to complete, then issue an ordinary Frame Recorder request with `--gpu-stages`. Repeat at the other pose. In each result, `gpu-stages.json` contains `daedalonGpuDetails`. Check the sample count, errors and drops before comparing stage medians. Each sampled frame lists source-named fullscreen draws, compute dispatches, Sodium passes, shadow mipmaps and entity work. The start offsets and elapsed times are GPU command-timeline nanoseconds. Parent and child spans overlap. CPU submission can also leave gaps between GPU commands.

## Verifying the saved gallery

After Minecraft flushes or closes the world, the independent verifier reads the actual block coordinates in its Anvil region files. Compare the gallery CSV, the packaged Daedalon blockstate IDs and the actual Fabric registry dump together:

```powershell
python tools/verify_benchmark_save.py "<world>" "<coverage.csv>" "<installed Daedalon JAR>" --registry "<client>/daedalon-benchmark/registry-ids.json" --output "<report.json>"
```

This verifier requires Python with `nbtlib`. It reports missing chunks, incorrect and missing blocks, and differences between the ID lists. Technical assembly parts count at their valid positions in a multi-block assembly. A successful block inventory is independent of visual or FPS validation.

## Comparing builds

Keep the baseline save and route fixed. Alternate baseline and candidate builds for final measurements, using a new result ID each time. Compare the gallery and flight against their own baselines, check the control, and report the frame-time tail alongside FPS. A 2× claim requires both primary scenes to double and the separate visual and behaviour checks to pass.

For close-up comparisons, run the following command against each packaged build. The helper records the actual block state at the catalogue position before capturing the sculpture, lit lantern, frieze, fountain, water and Glaux. Use a unique ID for each pass and repeat with the same shaders and camera settings.

```powershell
python tools/capture_benchmark_details.py --instance build/performance-benchmark/client --coverage build/performance-benchmark/fixture/coverage.csv --id detail-baseline-1
```
