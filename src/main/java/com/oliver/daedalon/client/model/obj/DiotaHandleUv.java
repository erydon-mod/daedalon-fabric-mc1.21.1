package com.oliver.daedalon.client.model.obj;

import com.oliver.daedalon.block.UrnBlock;
import net.minecraft.util.Identifier;
import java.util.List;

/** All three sizes share a physical texture density on Diota's finite handle sprite. */
final class DiotaHandleUv {
    static final Identifier TEXTURE = new Identifier("daedalon", "block/urn_diota_bronze_handles");

    private DiotaHandleUv() {}

    static int tag(List<Identifier> resolvedTextures) {
        return resolvedTextures.indexOf(TEXTURE);
    }

    static float sample(float scaledUv, int pixels) {
        // The urn transform has already expanded the UV field with the geometry.
        // Reserve one full sprite for Large and keep bilinear samples inside it.
        return LanternSpriteUv.inset(scaledUv / UrnBlock.UrnSize.LARGE.scale(), pixels);
    }
}
