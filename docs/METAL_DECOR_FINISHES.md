# Bronze and silver decorations

All 64 urn, statue, bust, finial, corbel and plinth families offer both bronze
and silver, including the standing and rearing horses. Three lantern designs
also offer these metals. The catalogue includes 56 Olympian selectors.
Existing block and item IDs are retained. Metal variants have no aged finish.

`DecorMetal` supplies the two shared finishes. Registrations, generated
blockstates, item models, self-drops, all current languages and material/search
tags follow the existing family paths. Each metal variant reuses its stone
family's parsed OBJ, immutable mesh, size/facing controls and texture layout;
there are no additional geometry files or per-material geometry bakes.

The native 16x textures are exact copies of ERYDON's
`textures/block/cover_bronze_gloss.png`, `cover_silver_gloss.png` and their
`_s.png` specular maps, under the Daedalon names `bronze` and `silver`.
Their opaque colours are bronze `(229,160,29)` and silver `(206,206,206)`.
Both specular maps are `(255,255,0,255)`, preserving authored metal smoothness.
The existing shared bronze sprite now uses that canonical ERYDON colour.
Full metal variants also override named OBJ components, so a silver Diota
urn has silver handles. Stone Diota urns retain their authored bronze handles.

Metal plinths are decorative. They retain their size, facing, offset and
waterlogging controls but cannot attach to a fountain. Fountain search tags,
aliases and assembly tooltips apply only to the existing stone/aged plinths.
Stone fountain behaviour and its internal bowl models are unchanged.
Existing bronze-only monuments, the Monopteros dome and the Anthophoros planter
retain their existing finishes; other families are outside this addition.

## Light on placed figures

Silver and bronze statues and busts keep the block light sampled at each
vertex after sizing, rotation and offset. This keeps a lamp beside the plinth
from raising the brightness of the entire figure to that of its base. Indigo
and Indium still apply their normal sky light and ambient occlusion. Stone
finishes, item icons and material maps are unchanged.

`DecorSurfaceLightingTest` checks the brightness at three heights. For a
visual check, place a large silver figure and a bronze one in a dark room.
Move a lamp from floor level to head height and check that the highlights
move with it. Repeat with the offset on and compare with a stone figure.

## White, black, bronze and silver carved architecture

The Corinthian, Ionic, Gothic and Byzantine friezes and all five wall/ceiling
panel designs offer plain White, Black, Bronze and Silver finishes. These
36 finish blocks reuse the existing geometry, sizes, placement controls,
corner sections and world texture phase. `ArchitecturalFinish` limits this finish set to the nine
carved families. The `DecorMetal` finishes are registered separately.
All original stone and aged IDs remain registered. Plain finishes have no aged
variants.

Native `white.png` is an exact copy of ERYDON's 16x `cover_white_matte.png`,
with opaque white `(255,255,255)` and no metal specular map. Native `black.png`
is an exact copy of ERYDON's 16x `cover_black_matte.png`, opaque black
`(0,0,0)` without a normal or metal specular map. Bronze uses the
existing shared bronze sprite. Silver uses the existing `(206,206,206)` sprite
and its shared `silver_s.png` metal map. All four finish sprites are shared
across the nine carved families. No per-material OBJ, runtime detector or
Collection-pack source changes are needed. Optional packs fall back to these
native sprites unless they explicitly override them.

White and Black are plain nonmetal finishes; bronze and silver enter the metal material tags.
Both block and item tags and all current translations include the new finishes.
ERYDON's namespace-based sprite lookup applies the established bronze and silver
alloy treatment. White and Black have zero metal coverage and keep their plain appearance;
ERYDON's Honed, Polished and Ganosis preference applies only to named fresh stones. Exact shader reflections require client
visual acceptance; source classification does not establish the rendered result.

An unpublished local draft in `cc6b840d` used gold for these five architectural
variants. The change is absent from remote and tag refs at the correction review,
and those IDs are absent from the publication migration record, so they are
corrected directly to silver. The generator removes only those five obsolete
blockstate/item/loot sets, the two unused gold sprites and the two gold tags.
All earlier stone, aged, bronze and silver IDs remain registered. The catalogue
contains 31 material groups: 27 stones, white, black, bronze and silver.

ERYDON's shared metal sprite lookup already accepts the `daedalon` namespace.
When ERYDON and a supported Complementary profile are installed, both metals
receive the shared alloy lighting and reflection treatment. The current
Collection 32x and 64x sources provide no overrides for these four sprites,
so they fall back to the native metal resources without pack edits.

## Verification

Run `python tools/generate_daedalon_assets.py --families all --check` and
`./gradlew --no-daemon check runGameTest` for a full release check, including
the JAR audit. Asset tests
check every requested finish, state schema, language, self-drop, search tag and
the exact copied texture bytes. Fabric server tests cover the 128 metal
decorations, ordinary placement controls, waterlogged plinth states and rejection
of metal fountain attachments, plus the 36 carved finishes and their material tags.

Client visual acceptance remains separate: inspect native textures and both
Collection packs, bronze/silver shading with ERYDON and supported Complementary,
inventory and Axiom previews, all sizes/facings, finial bases, and Diota handles
after a full restart. Server/source checks do not certify those appearances.
