# Daedalon model work

For every new OBJ model, follow `docs/ADDING_OBJ_MODELS.md`. Reuse the shared
mesh, statue-profile, material-variant, generator, and test paths; do not create
per-material geometry or hand-copy generated assets. Add and validate one new
model as a pilot before activating the next batch.

## Model ownership

Oliver confirmed that the models he supplies for Daedalon, including future
models, are his own Meshy creations and may be included in the public Daedalon
repository. Record that provenance without asking for the same confirmation
again, unless he identifies a different source or conflicting evidence appears.
Preserve existing third-party licences and attribution notices; this confirmation
does not reclassify separately credited third-party assets.

## Mod versions and test JARs

Use exactly three numeric parts (`n.n.x`) for all mod versions, including tests. Never add a fourth number. Normally increment only the third (patch) number for a new version. Bump the patch once per push of new mod commits unless the owner specifies otherwise. A bump already included in that work counts.

For requested builds on the owner’s PC, use the local Collection guide for paths and checks. Routine validation and CI leave the live profile alone.

1. Check the remapped JAR’s ID, version, Minecraft target and dependencies. Archive every verified new JAR in `Erydon Files/JARs/Deadalon`. Preserve the outgoing JAR there before replacement. Verify each copy by SHA-256 and never overwrite a different build.
2. Install compatible test builds in CurseForge `1.21.1 profile mods folder` by default with Minecraft closed, unless the owner requests a build only or another destination. Preserve other mods, worlds, settings and packs.
3. For installs, confirm exactly one active copy. Verify the archive and any installed copy against the build’s SHA-256. Then remove this task’s staging files and duplicate JARs in `build/libs`. Keep dependencies and unrelated outputs.
