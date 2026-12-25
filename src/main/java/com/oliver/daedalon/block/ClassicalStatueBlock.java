package com.oliver.daedalon.block;

import net.minecraft.util.math.Direction;

/** Shared implementation for the approved classical statue batch. */
public final class ClassicalStatueBlock extends StatueBlock {
    public ClassicalStatueBlock(Settings settings, Style style) {
        super(settings, style.profile());
    }

    /**
     * One immutable transform/collision profile per source mesh. Every one of
     * the 56 finish blocks for a style shares this profile and its caches.
     */
    public enum Style {
        APHRODITE("aphrodite", "Aphrodite", 0.4995540F, 0.5005747F),
        APOLLO("apollo", "Apollo", 0.4903606F, 0.5008318F),
        ARES("ares", "Ares", 0.5035566F, 0.5014059F),
        ARTEMIS("artemis", "Artemis", 0.4305499F, 0.5000127F),
        ATHENA("athena", "Athena", 0.4912987F, 0.4983405F),
        DEMETER("demeter", "Demeter", 0.5018236F, 0.5001627F),
        DIONYSUS("dionysus", "Dionysus", 0.5139823F, 0.5066575F),
        HELIOS("helios", "Helios", 0.4815317F, 0.4792906F),
        HEPHAESTUS("hephaestus", "Hephaestus", 0.4657148F, 0.4759253F),
        HERA("hera", "Hera", 0.5584710F, 0.4272777F),
        HERMES("hermes", "Hermes", 0.4564426F, 0.5000000F),
        HESTIA("hestia", "Hestia", 0.5000000F, 0.5365697F),
        PHAETON("phaeton", "Phaeton", 0.5228676F, 0.4213985F),
        POSEIDON("poseidon", "Poseidon", 0.5000000F, 0.4996455F),
        BELLEROPHON("bellerophon", "Bellerophon", 0.3263116F, 0.3909245F),
        HERACLES("heracles", "Heracles", 0.5059714F, 0.4982676F),
        ORPHEUS("orpheus", "Orpheus", 0.4681082F, 0.4438790F),
        PERSEUS("perseus", "Perseus", 0.5080887F, 0.4336147F),
        THESEUS("theseus", "Theseus", 0.4921261F, 0.5012243F),
        LION_COUCHANT("lion_couchant", "Lion Couchant", 0.5024245F, 0.7138324F),
        LION_STATANT("lion_statant", "Lion Statant", 0.5001667F, 0.5368949F),
        HORSE_STANDING("horse_standing", "Hippos Hestos", 0.299160844F, 0.656552750F),
        HORSE_REARING("horse_rearing", "Hippos Orthos", 0.500000000F, 0.105901665F);

        private final String subjectId;
        private final String displayName;
        private final Profile profile;

        Style(
                String subjectId,
                String displayName,
                float modelSupportCenterX,
                float modelSupportCenterZ
        ) {
            this.subjectId = subjectId;
            this.displayName = displayName;
            this.profile = createStyleProfile(
                    subjectId,
                    modelSupportCenterX,
                    modelSupportCenterZ
            );
        }

        public String subjectId() {
            return subjectId;
        }

        public String displayName() {
            return displayName;
        }

        private Profile profile() {
            return profile;
        }
    }

    private static Profile createStyleProfile(
            String subjectId,
            float modelSupportCenterX,
            float modelSupportCenterZ
    ) {
        // The original Meshy batch faces south. These three later additions
        // were rigidly normalized to north during preparation; retain both
        // source conventions and let the shared profile align the placed front.
        Direction sourceFacing = switch (subjectId) {
            case "hermes", "hephaestus", "hestia" -> Direction.NORTH;
            default -> Direction.SOUTH;
        };
        return createProfile(
                sourceFacing,
                modelSupportCenterX,
                0.0F,
                modelSupportCenterZ,
                subjectId + "_statue"
        );
    }

}
