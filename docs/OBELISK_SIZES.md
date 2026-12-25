# Obeliskos sizes

Obeliskos monuments offer exactly three sizes: Small is two blocks high,
Medium is three blocks high and Large is five blocks high. Medium remains the
default selection. Each choice keeps the approved proportional width; Large
is approximately 1.265 blocks wide. The debug stick cycles Small, Medium and
Large, with no separate Extra Large choice.

The five-block Large uses the same measured geometry and shared cached mesh
as the approved five-block review model. Its scaled triangles are clipped at
whole UV repeat boundaries before wrapping each resulting piece into the
original material window. This retains the established stone texel density
without sampling neighbouring atlas sprites. Positions, supplied normals and
vertex channels interpolate along the original triangles. All materials share
the result. Weak source keys let the old cache expire when its baked resource
models are released. Small and Medium use the established cached transform
path at the previously approved two- and three-block scales.

Only Large uses invisible `obeliskos_part` cells. The centred model occupies nine cells at the foot and one at each of the next four heights. The owner sits at the centre of the foot. Up to 12 invisible helpers give the rest of the model local interaction and collision. Helpers have no block entity or custom tick. Lighting queries never resolve an owner. Small and
Medium do not create helpers or scan for them during ordinary size changes.

The debug stick and sized items can enlarge a monument beside existing construction within world bounds. If the model overlaps a neighbouring block, the block and its contents stay in place. Debugging, picking and mining a helper act on its owner. A block placed into a helper cell can occupy that slot. Axiom selects only owned cells. Material and finish swaps retain the shared cells.
Partially occupied edge cells preserve native waterlogging and restore their
water sources when removed. Full solid cells remain dry.

The unpublished review value `extra_large` is accepted as an input alias for
`large` when reading blockstates or item NBT, then saves canonically as `large`.
It does not add a fourth enum value, debug choice or blockstate model selector.
Existing five-block review objects retain their size. Old helpers outside the tapered profile can be replaced directly and are cleared by a size or offset edit. Older one-, two- and three-block selections now follow the approved
Small/Medium/Large heights of two, three and five blocks respectively; cycle
an older three-block Large selection away from and back to Large to build its
taller interaction cells.

`ObeliskSizeMeshTest` checks the three choices, smaller cached transforms,
triangle area, bounded repeat UVs, native/64x texel density and interpolated
vertex data. The `ObeliskSizeGameTests` cover all 55 material variants,
three-choice state and legacy-alias decoding, local collision and selection,
overlapping construction, upper-cell targeting, material swaps, water cleanup, NBT
placement and ordinary block placement above the crown. Visual shader
acceptance remains separate from these source and runtime checks.
