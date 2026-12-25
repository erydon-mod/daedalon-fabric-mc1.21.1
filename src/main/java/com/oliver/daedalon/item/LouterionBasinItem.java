package com.oliver.daedalon.item;

import com.oliver.daedalon.block.LouterionBasinBlock;
import com.oliver.daedalon.block.TwoSizeDecorBlock;
import net.minecraft.component.type.BlockStateComponent;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;

/** The two basin sizes share a single registered item for each material. */
public final class LouterionBasinItem extends DecorBlockItem {
    public LouterionBasinItem(LouterionBasinBlock block, Settings settings) {
        super(block, settings);
    }

    public ItemStack largeStack() {
        ItemStack stack = getDefaultStack();
        stack.set(DataComponentTypes.BLOCK_STATE,
                BlockStateComponent.DEFAULT.with(LouterionBasinBlock.SIZE, TwoSizeDecorBlock.Size.LARGE));
        return stack;
    }

    public static boolean isLarge(ItemStack stack) {
        if (!(stack.getItem() instanceof LouterionBasinItem)) return false;
        var properties = stack.get(DataComponentTypes.BLOCK_STATE);
        return properties != null && properties.getValue(LouterionBasinBlock.SIZE) == TwoSizeDecorBlock.Size.LARGE;
    }

    @Override
    public Text getName(ItemStack stack) {
        Text name = super.getName(stack);
        return isLarge(stack) ? name.copy().append(" (")
                .append(Text.translatable("option.daedalon.capital.size.double")).append(")") : name;
    }
}
