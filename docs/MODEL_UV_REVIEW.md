# Daedalon model UV review

## Pege Fountain in 1.1.4

The new two-tier Pege uses the same axis-stabilized projection and six-block
span as Louterion. Baking the geometry again at twice its size preserves
the scale of the stone. The original single-bowl mesh remains in the source
archive. The measurements below describe that older version.

Run `python -B tools/generate_pege.py` to rebuild the shared runtime mesh
and both waterlines. Each ring meets the bowl and the stem at a common
height. Rebuild collision with `python -B tools/generate_decor_collision.py`
after changing the profile and check the stone bands in `LouterionBasinGeometry`.

## Combined review for 1.1.2

[Full measurements](evidence/uv-review/catalogue-1.1.2.csv) cover 115 packaged
meshes, 128 model/material pairs and 1,486,128 triangles. Run `./gradlew test --tests '*CatalogueUvReviewTest'`
to regenerate `build/reports/uv-review/catalogue.csv`. The test reads the staged
geometry through the OBJ parser and measures the baked texture coordinates.
A ratio of 4:1 means a square texel looks four times longer in one direction.
Area percentages weight triangles by their physical size.

| Surface | Change |
| --- | --- |
| [Sculptures](evidence/limit-sculptures.csv) | 23 statues and 13 busts use 260,190 triangles, down from 440,259. The 15 cut statues retain the original figure scale. At Large size their feet sit 0.23–0.52 blocks lower. Phaeton uses the later version without the wheel. The two horses keep their existing meshes. |
| Authored stone | The 19 sculptures with authored texture charts use the same positions, winding, normals and groups as the reviewed Limit files. The UVs can separate at sharp folds beside stretched faces. The solver balances texel shape, area and distance from the original mapping. Apollo fell from 4.4425% of its surface above 4:1 in the Limit input to 0.0014%. The highest remaining share on any figure was 0.0082% on Ares. |
| Lanterns | [Stone and metal](LANTERN_UV_MAPPING.md) follow the slope of each patch. All three designs use corrected coordinates for the thin [glass rims](LANTERN_GLAZING.md). The flame, front and back panes keep their original artwork. |
| Panels, corbels, capitals and held friezes | Neighbouring bevels share an axis when the whole patch can use it. On the 20 tested display meshes, 259 large jumps across nearly flat indexed edges fell to zero. This test uses the actual display sections and caps of each frieze. |
| Urns, finials and Pege | The projector keeps the continuous wrap and changes only patches containing a face above 4:1. The authored relief and Diota handles retain their separate mappings. None of the 75,104 triangles across these 17 meshes exceeded 4:1. Large jumps on smooth edges fell from 127 to 111. |
| [Glaux](GLAUX.md) | All six meshes share the same bronze origin and retain the lower/upper body join. Peak stretch is 2.25:1 or better. Large jumps on smooth edges fell from 174 to one. |

The edge check looks for a change of at least a quarter tile across surfaces
within five degrees on edges at least 5 cm long. A separate chart across
a seam can be intentional. The CSV includes every frieze component, even
pieces left out of the held display. Placed friezes and fitted capitals
project separately. All UVs stayed in the sample window. All 1,109 collapsed
mappings in this pass occur in the frieze component data, where 151
zero-area geometry triangles are counted separately. The count uses
a singular-value threshold and includes unused components. The earlier
collar and end-cap limitations below still apply. Extremely thin
triangles, including some on lantern mouldings, can show large ratios
from 32-bit rounding even when the theoretical projection is near 1:1. The checks run before atlas filtering and shader effects.

## Earlier catalogue review

The Exedra and Hedra seats now take one continuous patch of stone across the sitting surface. A move by one block along any axis picks a different part of the stone on benches, planters, statues, busts, urns and finials. Enlarging one of these decorations keeps the size of the texture detail. [Exedra before and after](evidence/uv-review/exedra-seat.png)

## Diagonal placement

Independent carvings use the six offsets 0, 2, 4, 1, 5, 3. Look up one offset using X minus Y and another using Z, then add them modulo six. This changes only the horizontal starting point on the sheet. Mounted bases follow their finials. Material scale, item previews and connected surfaces keep their existing mapping. Placed carvings can show a different patch after the update.

Across a six-by-six grid, 12 of 36 neighbouring pairs now share a patch in each diagonal direction. Previously all 36 pairs in one direction matched and none in the other did. One of six lines in each direction can still repeat throughout. Straight runs use all six patches before repeating.

## What was checked

The review used the optimized catalogue at `fae620dd` as its baseline. All 75 optimized OBJ payloads matched the installed 1.0.10 JAR. The comparison replayed the production OBJ parser, fitted vertex positions and per-face UV selection on the baseline and corrected packages. The 115 distinct OBJ meshes cover 1,666,197 triangles across 128 model/material combinations. Among these, 151 triangles have essentially zero geometric area and were excluded from aspect-ratio calculations. All 5,202 blockstate files, 5,255 item model files and 40 block model files were traced through their parent or custom loader. The emblem uses a flat inventory sprite. Two invisible multipart helpers contain no faces. [Measurements for every mesh and material](evidence/uv-review/catalogue.csv)

Pixel aspect is the ratio of the longest to shortest stretch on a triangle, after converting both texture axes to square tile units. A ratio of 1 represents square pixels. Percentages refer to physical surface area. A separate shared-edge check catches the Exedra failure mode, where individually well-shaped pixels still meet the wrong part of the texture on the adjoining triangle. It compares five points along an edge, allows whole texture repeats, and distinguishes architectural joins, sharp cuts and placed-renderer overrides. [Measurements for adjacent faces](evidence/uv-review/shared-edges.csv)

Across 98 non-cylindrical meshes, 549,437 shared edges join faces within five degrees. Of the 202,051 edges at least 5 cm long, the number with a jump of at least a quarter tile fell from 5,860 to 5,065. Combined affected length fell from 878 m to 683 m. The edits cleared 883 flags and introduced 88 on other bench and plinth faces. None of the new flags are on upward-facing seat surfaces. Adjacent faces can legitimately use separate charts on a sculpted object. The cylindrical models had separate rim, relief and rear-seam checks.

## Corrections measured on the packaged meshes

| Surface | Result |
| --- | --- |
| Exedra seat | Broken shared seat edges fell from 224, 312 and 324 to zero on the 2, 3 and 4 m benches. The held mesh went from 56 to zero. The upward-facing surface uses the same physical grain scale at all three widths. |
| Hedra seat | The same check went from 52, 48 and 51 to zero across the three widths, and from 11 to zero on the held mesh. |
| Bathron, Stephanos and Triphyllon plinths | A consistent projection on shallow bevels clears diagonal jumps. Among shared edges at least 5 cm long, large jumps fell from 10 to zero, 13 to one, and 247 to six respectively. All three have zero residual jumps on tested edges within one degree of flat. |
| Monopteros domes | A continuous chart follows the curved outer roof above the eave. It clears 107, 105 and 112 large texture jumps across the 4, 6 and 8 m meshes with no new smooth-edge jumps above 0.01 native pixels. The roof's 95th-percentile pixel aspect is now 1.86, 1.65 and 1.55 respectively. The fascia and underside keep their existing mapping. |
| Six capital styles | On fitted carvings, at least 13,634 packaged triangles previously exceeded 4:1. The corrected projection bounds the aspect at 1.733:1 across the measured carving surfaces. The standalone carving also scales its UVs for Double size. The collar has a separate limitation described below. |
| Eight urns | Changing the number of repeats around each body reduces stretch without adding a seam on neighbouring smooth faces. On Lekythos, area over 4:1 fell from 24.06% to 1.75%. On Amphora it fell from 21.02% to 1.26%. Across all eight changes, the average colour jump at the rear cut also decreased in the native stones. |
| Stone Diota bronze handles | On the Large urn, 204 of 672 handle triangles could sample neighbouring atlas artwork. All 672 now sample within the handle sprite at each size. The whole-bronze and whole-silver variants use their own material throughout. |
| Finials and Pege | Flat caps now use the actual width and height of the selected texture window. The cap, body and mounting base each keep appropriate texture axes. Kynara's 34 leaves and Strobilos's 210 scales have individual charts. All 1,059 collapsed Kynara triangles recovered usable texture area. No relief triangle on either finial exceeds 2:1. |
| Fountain and planter contents | Water and soil repeat once per metre across the actual outline. Water no longer fans one enlarged sprite across a wider basin. Planter soil keeps 64 native pixels per metre at all three widths. Four world-position offsets select different patches. The water geometry is clipped once per outline and offset, then reused. |

Offline comparisons use the respective model and texture routes. [Fitted Tuscan capital](evidence/uv-review/fitted-tuscan-capital.png) · [Lekythos urn](evidence/uv-review/urn-lekythos.png) · [Kynara and Strobilos finials](evidence/uv-review/finial-relief.png)

## Placement and size

| Family or material | Placed behaviour |
| --- | --- |
| Statues, busts, urns, benches, planters and finials | The owner's coordinates select one of six stone patches. Moving back restores the earlier grain. A single carving and its finial mount keep one origin. |
| Corbels, plinths, Obeliskos, basin bodies and attached bowls | The stone follows the owning placement. Physical UV scaling follows the supported size or fitted piece. Attached fountain parts use their basin owner. Fixed-size models such as Krene have only one placed scale. |
| Monopteros | Each diameter uses the same physical projection span. Median roof density is 0.576, 0.598 and 0.612 tiles per metre across the 4, 6 and 8 m roofs. Their height-to-width proportions differ slightly. |
| Panels, friezes and capitals | Panels retain their architectural placement convention. Placed friezes and fitted capital parts use their dedicated coordinate calculations across connected pieces. The source-bake row for a capital describes its standalone mesh. Attached carvings and collars were checked separately at both sizes and four shaft fits. |
| Lanterns, Glaux, glass and metal | Opaque lantern parts use a separate placed projection. Glass and flame retain their artwork on each pane or card. The Glaux bronze appearance remains stable through head rotation and detail changes. A uniformly coloured metal swatch can look identical at two positions. |
| Held and inventory models | Item rendering has no block position. It uses the fixed display origin. The custom frieze item uses one straight section and its two end caps. |

For sculptures, all 38 meshes were replayed across three sizes, eight turns and six texture origins. This covers 447,759 triangles, including both Hippos poses. The correction preserves the physical grain scale and keeps samples inside the sprite. The 13 busts and both Hippos poses have no surface area over 4:1. Different materials and types of decoration have their own intended tile density.

All 54 stone and aged colour textures give six distinct origins at native resolution and in each installed Collection pack, for all three texture-window sizes. The 64× pack was enabled in the inspected profile. The 32× pack was also checked directly from its installed ZIP. [Placement measurements for all 162 texture sheets](evidence/uv-review/position-textures.csv)

## Earlier findings and follow-up

- Before the Limit changes, Apollo had 3.75% of its original surface over 4:1. The combined review above covers the replacement mesh.
- Balanos (6.72% over 4:1), Konche (6.24%) and Pege (4.93%) have since received the patch correction above. The cuts around a leaf or scale can still change the direction of sharply veined stone.
- At the approved shaft contact, the Large square and Large Gothic collars each have eight short edges that run end-on to the texture projection and at least 24 collapsed side triangles. Giving those flutes a separate chart would move the grain at the shaft joint. [Capital fit and collar measurements](CAPITAL_COLUMN_TRANSITIONS.md)
- The frieze component bake contains 810 collapsed mapping triangles. Only three reach an actual item display, all on end caps, with a combined area of about 0.00000000123 m². Placed friezes reproject their components.

The comparison images are offline renders. The measurements cover geometry, texture sampling and the tested placement routes. Current in-game appearance with shaders, including wet surfaces and oblique viewing angles, still needs visual confirmation.
