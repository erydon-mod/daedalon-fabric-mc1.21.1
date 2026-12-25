# Capital orientation

All six Daedalon capital styles expose `capital_orientation` through the debug
stick. The names match ERYDON's column ends: Straight (`straight`, the existing
appearance) and Diagonal (`diagonal`, 45 degrees clockwise around Y).

The Greek Ionic carving is asymmetric, so it can face all four horizontal
directions. Placing one aims it towards the player. The debug stick cycles all
eight orientations in clockwise 45-degree steps. Sneaking reverses the cycle.
Existing saved orientations keep their original angles, and saves without the
property load as Straight.

Five styles have two orientations per material and Ionic has eight. Every
orientation reuses the baked model and OBJ through its unconditional blockstate
mapping. Shared transforms rotate positions and vertex normals around the
capital's vertical centre during chunk meshing.

Selection and collision use cached shapes for each orientation. Rotated quads
remain unculled against neighbouring blocks. Structure rotations and mirrors
update the Ionic facing and round trip.

`CapitalGameTests` places Ionic capitals in all four directions at both sizes.
It also checks debug-stick cycling, save serialization, cached shapes and
structure transformations across the six styles. `CapitalOrientationTransformTest`
checks positions, normals and culling for every turn. The shaft-fit audit
measures all eight Ionic orientations over Square and Gothic shafts at both sizes.
