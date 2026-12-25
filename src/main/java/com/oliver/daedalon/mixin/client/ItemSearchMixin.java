package com.oliver.daedalon.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.oliver.daedalon.client.search.DaedalonSearchVocabulary;
import com.oliver.daedalon.item.DecorBlockItem;
import net.minecraft.client.search.SearchManager;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

/** Registry-backed tooltip contexts are shared by Creative search and ordinary player tooltips in 1.21. */
@Mixin(SearchManager.class)
abstract class ItemSearchMixin {
    @ModifyReturnValue(method = "method_60365", at = @At("RETURN"))
    private static Stream<Text> daedalon$creativeSearch(Stream<Text> original, Item.TooltipContext context,
                                                       TooltipType type, ItemStack stack) {
        if (!type.isCreative()) return original;
        if (stack.getItem() instanceof DecorBlockItem decoration) {
            original = original.filter(line -> !decoration.isPlacementHint(line));
        }
        var terms = DaedalonSearchVocabulary.terms(stack);
        return terms.isEmpty() ? original : Stream.concat(original, terms.stream().map(Text::literal));
    }
}
