# Settings style assets

Daedalon's settings use the shared ERYDON marble panel, dark Portorium controls
and bronze frame with Oliver's authorisation. The five GUI PNGs are exact copies
from the authoritative ERYDON source repository. Their filter metadata retains
the same settings with the LF line endings used by this repository; no textures were resized,
repainted or taken from resource-pack output. Oliver's ownership of the Portoro
source photograph and the family artwork is recorded in [BRANDING.md](../BRANDING.md).

[client-settings-style-assets.json](../config/client-settings-style-assets.json)
records the original repository paths, hashes, sizes and licences. Runtime
identifiers use only the `daedalon` namespace, so these screens remain usable
without ERYDON installed. The renderer shares a small subset of the family GUI
design; it does not copy the complete ERYDON settings framework.

Titles and controls use the unmodified Cinzel Regular font under SIL OFL 1.1.
Its full copyright and licence notice is retained under
[src/main/resources/assets/daedalon/font/OFL-1.1.txt](../src/main/resources/assets/daedalon/font/OFL-1.1.txt). Body copy uses
Minecraft's default font at its normal scale with additional line spacing.
Long paragraphs and controls scroll within the panel; footer actions stay fixed.
The slim scrollbar handle uses the shared family artwork and the same minimum
height and pointer travel as ERYDON. Each button captures its own texture sample
when its unscrolled layout is built, so scrolling moves the control without
changing its marble crop.

All settings pages show the animated ERYDON Daedalon plaque in the existing
header. The approved 156-frame sheet uses 256 x 91 frames at 20 fps. The
renderer skips the unused cells in its last row. The product name appears
as text if the texture is unavailable or the panel is too small.
The translated page title, narration and controls keep their existing positions
and behaviour. The sheet lives in the mod's own namespace and its identity
is recorded in `config/branding-assets.json`.
