package com.oliver.daedalon.item;

import com.oliver.daedalon.block.*;
import net.minecraft.block.Block;
import net.minecraft.client.item.TooltipContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.world.World;

import java.util.List;

/** Share placement hints across materials without parsing IDs or translating during registration. */
public class DecorBlockItem extends BlockItem {
    private final Hints hints;

    public DecorBlockItem(Block block, Settings settings) {
        super(block, settings);
        hints = hintsFor(block);
    }

    @Override
    public void appendTooltip(ItemStack stack, World world, List<Text> tooltip, TooltipContext context) {
        super.appendTooltip(stack, world, tooltip, context);
        // Vanilla builds the Creative search index without a world. Keep generic instructions out of it.
        if (world == null && context.isCreative()) return;
        for (String key : hints.keys) {
            tooltip.add(Text.translatable(key).formatted(Formatting.GRAY));
        }
    }

    private static Hints hintsFor(Block block) {
        if (block instanceof StatueBlock) return Hints.SCULPTURE;
        if (block instanceof UrnBlock || block instanceof PlinthBlock) return Hints.OFFSET;
        if (block instanceof SizedDecorBlock) return Hints.OBELISK;
        if (block instanceof CorbelBlock) return Hints.CORBEL;
        if (block instanceof CapitalBlock) return Hints.CAPITAL;
        if (block instanceof EntasisColumnBlock) return Hints.ENTASIS;
        if (block instanceof FinialBlock) return Hints.FINIAL;
        if (block instanceof LouterionBasinBlock basin) {
            return basin.style() == FixedDecorBlock.Style.PEGE_FOUNTAIN ? Hints.PEGE : Hints.LOUTERION;
        }
        if (block instanceof FacingDecorBlock) return Hints.KRENE;
        if (block instanceof FountainBasinBlock) return Hints.FOUNTAIN;
        if (block instanceof MonopterosBlock) return Hints.DOME;
        if (block instanceof AnthophorosBlock) return Hints.PLANTER;
        if (block instanceof BenchBlock) return Hints.BENCH;
        if (block instanceof PanelBlock) return Hints.PANEL;
        if (block instanceof FriezeBlock frieze)
            return frieze.style().sections() > 1 ? Hints.REPEATING_FRIEZE : Hints.FRIEZE;
        // LanternBlock already supplies its own complete controls.
        return Hints.NONE;
    }

    private enum Hints {
        NONE,
        SCULPTURE("decor.offset", "decor.diagonal"),
        OFFSET("decor.offset"),
        OBELISK("obelisk.height", "decor.offset"),
        CORBEL("corbel"),
        CAPITAL("capital.place", "capital.resize"),
        ENTASIS("entasis"),
        FINIAL("finial", "decor.size"),
        LOUTERION("basin.bucket", "decor.size"),
        PEGE("pege", "decor.size"),
        KRENE("krene"),
        FOUNTAIN("basin.bucket", "fountain.build", "fountain.remove"),
        DOME("dome"),
        PLANTER("planter.fill", "planter.empty", "planter.width"),
        BENCH("bench"),
        PANEL("panel", "decor.size"),
        FRIEZE("frieze.join", "frieze.corner"),
        REPEATING_FRIEZE("frieze.join", "frieze.corner", "frieze.pattern");

        final String[] keys;

        Hints(String... keys) {
            this.keys = keys;
            for (int i = 0; i < keys.length; i++) keys[i] = "tooltip.daedalon." + keys[i];
        }
    }
}
