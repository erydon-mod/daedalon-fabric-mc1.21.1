package com.oliver.daedalon.options;

import com.oliver.daedalon.block.LanternBlock;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.test.GameTest;
import net.minecraft.util.math.BlockPos;
import net.minecraft.registry.Registries;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.block.Block;

/** Exercise the same server transition checks as a submitted Creative draft. */
public final class LinkedEditGameTest {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void lanternOwner(TestContext test) {
        var world = test.getWorld();
        var base = test.getAbsolutePos(new BlockPos(2, 2, 2));
        var part = base.up();
        var player = test.createMockCreativeServerPlayerInWorld();
        player.setPosition(base.getX() + 1.5, base.getY(), base.getZ() + 0.5);
        var lamp = Registries.BLOCK.get(Identifier.of("daedalon:glacium_aged_gothic_lantern"));
        var bright = lamp.getDefaultState();
        var low = LanternBlock.withLight(bright, LanternBlock.Light.LOW);
        world.setBlockState(base, bright, Block.NOTIFY_ALL);
        test.assertTrue(OptionPolicy.anchor(world, part).equals(base), "Missing lantern owner");
        int original = Block.getRawIdFromState(bright);
        int[] path = {Block.getRawIdFromState(low)};
        test.assertTrue(!Options.apply(player, world, part, part, original, path), "Incorrect owner was accepted");
        test.assertTrue(Options.apply(player, world, part, base, original, path), "Upper-cell edit was rejected");
        test.assertTrue(world.getBlockState(base) == low, "Owner did not retain the low setting");
        test.assertTrue(!Options.apply(player, world, part, base, original, path), "Stale edit was accepted");
        int[] restore = {original};
        test.assertTrue(Options.apply(player, world, part, base, Block.getRawIdFromState(low), restore), "Restore failed");
        test.assertTrue(world.getBlockState(base) == bright, "Saved lantern fields did not round-trip");
        test.complete();
    }
}
