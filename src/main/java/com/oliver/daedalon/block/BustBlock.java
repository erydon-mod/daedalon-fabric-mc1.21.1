package com.oliver.daedalon.block;

import net.minecraft.util.math.Direction;

/** Shared placed-state implementation for the classical bust collection. */
public final class BustBlock extends StatueBlock {
    public BustBlock(Settings settings, Style style) {
        super(settings, style.profile());
        // Busts place at the previously approved compact size, while their
        // Medium and Large states now scale normally when selected.
        setDefaultState(getDefaultState().with(SIZE, StatueSize.SMALL));
    }

    /** One immutable transform/collision profile shared by all 56 finishes. */
    public enum Style {
        APHRODITE("aphrodite", "Aphrodite", 0.4504320F, 0.6264431F),
        APOLLO("apollo", "Apollo", 0.4517038F, 0.6249626F),
        ARES("ares", "Ares", 0.4994324F, 0.5412111F),
        ARTEMIS("artemis", "Artemis", 0.5131261F, 0.5025154F),
        ATHENA("athena", "Athena", 0.5024868F, 0.6263738F),
        DEMETER("demeter", "Demeter", 0.5079903F, 0.5798224F),
        DIONYSUS("dionysus", "Dionysus", 0.3609965F, 0.6732582F),
        HEPHAESTUS("hephaestus", "Hephaestus", 0.4932719F, 0.4393166F),
        HERA("hera", "Hera", 0.5046978F, 0.6497283F),
        HERMES("hermes", "Hermes", 0.4655674F, 0.4573966F),
        HESTIA("hestia", "Hestia", 0.4594176F, 0.5000260F),
        POSEIDON("poseidon", "Poseidon", 0.4681214F, 0.5383594F),
        ZEUS("zeus", "Zeus", 0.5231352F, 0.7276151F);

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
            this.profile = createProfile(
                    // Hestia was normalized to north during preparation;
                    // the original twelve supplied busts face south.
                    subjectId.equals("hestia") ? Direction.NORTH : Direction.SOUTH,
                    modelSupportCenterX,
                    0.0F,
                    modelSupportCenterZ,
                    "bust_" + subjectId
            );
        }

        public String subjectId() {
            return subjectId;
        }

        public String resourceStem() {
            return "bust_" + subjectId;
        }

        public String displayName() {
            return displayName;
        }

        private Profile profile() {
            return profile;
        }
    }

}
