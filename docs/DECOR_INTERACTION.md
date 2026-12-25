# Building with overlapping Daedalon decorations

Choose the size and offset you want at the decoration's control block. Its carving can extend into a neighbouring wall, slab or decoration. Occupied neighbours keep their blocks and contents. In either placement order, a decoration can still use an empty helper cell for ordinary interactions. The control block itself needs a valid placement position.

## Walking and selecting

Movement follows the stone, metal or glass surface, including where it crosses a block boundary. You can walk into hollow domes and between the supports of benches. Fountain rims and floors are solid. A filled basin or bowl also has a selectable water surface for bucket use.

Pege has two bowls in both sizes. Like Louterion, it starts Small and dry, fills when placed in source water and doubles in size with the debug stick. Use one water bucket on either bowl to fill both, or an empty bucket to drain them. Changing size keeps the water inside.

When you land on a projecting capital, fountain rim, lantern, obelisk or dome, the dust takes its material from the decoration that owns that surface.

Aim at the visible part you want. When a decoration and another block share a cell, Minecraft picks the nearest surface along the crosshair. An exact tie selects the block registered in that cell. A visible overhang can be selected and edited even when its control block is in a different cell. Missing or unloaded owners contribute no surface. Axiom's editor grid and selection masks remain separate from the normal Minecraft crosshair.

Statues and busts use the same simplified shape for aiming, movement and the outline. Small details such as hair and curls share a broader surface.

With Axiom Builder Tools, aim directly at the visible surface, including a lantern recessed into a vertical layer or a carving that projects into an empty cell. The tool targets the block that owns that piece. A nearer wall still blocks the pick. Lanterns keep ordinary box selection so you can select them alongside other blocks.

The client aims to show the shape of the piece under the crosshair with at most 50 boxes. On fountains, domes and other assemblies, that budget applies to the highlighted piece. Movement and picking still use the underlying shape, including doors, openings and selectable water.

## Shape sources

| Decorations | Physical shape |
| --- | --- |
| Statues, busts, urns, planters, furniture, finials, plinths, fountains, panels, friezes and corbels | Occupancy sampled from the placed OBJ mesh, using the block's size, pose and offset. Attached pieces and contents use their own placement transforms. |
| Obeliskos | A tapered mesh at two, three or five metres; the five-metre model is split at cell boundaries. |
| Capitals | The carving uses the same orientation, size and shaft fit as rendering. The shallow collar follows the rendered shaft outline and round upper ring. |
| Lanterns | Separate pier, hanging and wall meshes, with the appropriate chain and canopy. Wall-mounted lanterns follow the mounting surface. |
| Monopteros, Louterion and Pege | Measured shell sections preserve the open dome and basin interiors. Pege has a solid central stem through both water surfaces. |
| Glaux | The sculpted body and neutral head provide the common server hitbox. A block can share the upper body. The head can turn independently for each viewer. |

The shapes approximate detailed meshes with small boxes. Fine carving, chain links and grazing rays can differ slightly from the rendered surface. Existing block IDs, sizes and saved settings are preserved.

## Repeating the audit

Run the following from the Daedalon repository with its development toolchain.

```text
python tools/generate_decor_collision.py --check --audit
./gradlew --no-daemon check
./gradlew --no-daemon runGameTest
```

The mesh audit compares six directions against the OBJ triangles and writes per-mesh results under `build/reports`. The registry GameTest queries every registered Daedalon block state. Placed-world tests cover crossing decorations, occupied helper cells, retained container contents, hollow geometry, interaction and movement.
