package com.oliver.daedalon.glaux;

import net.minecraft.item.Item;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.List;

public final class GlauxItem extends BlockItem {
    public GlauxItem(GlauxBlock block,Settings settings){super(block,settings);}
    @Override public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Text> tooltip, TooltipType type){
        super.appendTooltip(stack, context, tooltip, type);
        tooltip.add(Text.translatable("tooltip.daedalon.glaux.description").formatted(Formatting.GRAY));
        tooltip.add(Text.translatable("tooltip.daedalon.glaux.speak").formatted(Formatting.DARK_GRAY));
    }
}
