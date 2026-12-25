package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.FriezeBlock;
import com.oliver.daedalon.block.PlinthBlock;
import com.oliver.daedalon.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.text.TranslatableTextContent;

import java.util.HashSet;

public final class DecorTooltipGameTests {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void registeredItemsExplainTheirActualControls(TestContext context) {
        int checked = 0;
        for (Item item : Registries.ITEM) {
            var id = Registries.ITEM.getId(item);
            if (!id.getNamespace().equals("daedalon")) continue;
            for (var stack : ModItems.catalogueStacks(item)) {
                var keys = new HashSet<String>();
                for (var line : stack.getTooltip(Item.TooltipContext.DEFAULT, null, TooltipType.BASIC)) {
                    if (line.getContent() instanceof TranslatableTextContent text
                            && text.getKey().startsWith("tooltip.daedalon.")) {
                        context.assertTrue(keys.add(text.getKey()), "Duplicate hint on " + id);
                    }
                }
                context.assertTrue(!keys.isEmpty(), "Missing hints on " + id);
                if (item instanceof BlockItem blockItem) {
                    var block = blockItem.getBlock();
                    context.assertTrue(keys.contains("tooltip.daedalon.frieze.pattern")
                            == (block instanceof FriezeBlock frieze && frieze.style().sections() > 1),
                            "Incorrect pattern hint on " + id);
                    context.assertTrue(keys.contains("tooltip.daedalon.plinth.fountain_use")
                            == (block instanceof PlinthBlock plinth && plinth.supportsFountains()),
                            "Incorrect fountain hint on " + id);
                }
                checked++;
            }
        }
        context.assertTrue(checked > ModItems.catalogueItems().size(), "Missing variant stacks");
        context.complete();
    }
}
