package com.oliver.daedalon.gametest;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.BlockStateComponent;
import net.minecraft.component.type.DebugStickStateComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Test fixtures for stack state, custom data and vanilla per-block debug selections. */
final class TestComponents {
    private TestComponents() {}

    static Map<String, String> state(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.BLOCK_STATE, BlockStateComponent.DEFAULT).properties();
    }

    static void state(ItemStack stack, String key, String value) {
        var properties = new HashMap<>(state(stack));
        properties.put(key, value);
        stack.set(DataComponentTypes.BLOCK_STATE, new BlockStateComponent(properties));
    }

    static NbtCompound data(ItemStack stack) {
        return stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
    }

    static void put(ItemStack stack, String key, String value) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, tag -> tag.putString(key, value));
    }

    static void put(ItemStack stack, String key, int value) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack, tag -> tag.putInt(key, value));
    }

    static void debug(ItemStack stack, String id, String property) {
        var block = Registries.BLOCK.get(Identifier.of(id));
        var selection = block.getStateManager().getProperty(property);
        if (selection == null) throw new AssertionError("Unknown debug property " + id + " / " + property);
        stack.apply(DataComponentTypes.DEBUG_STICK_STATE, DebugStickStateComponent.DEFAULT,
                entry -> entry.with(block.getRegistryEntry(), selection));
    }

    static String selected(ItemStack stack, String id) {
        var block = Registries.BLOCK.get(Identifier.of(id));
        return stack.getOrDefault(DataComponentTypes.DEBUG_STICK_STATE, DebugStickStateComponent.DEFAULT)
                .properties().get(block.getRegistryEntry()).getName();
    }
}
