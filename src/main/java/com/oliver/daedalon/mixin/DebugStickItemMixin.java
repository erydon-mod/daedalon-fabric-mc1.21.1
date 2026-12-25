package com.oliver.daedalon.mixin;

import com.oliver.daedalon.Daedalon;
import com.oliver.daedalon.block.CapitalBlock;
import com.oliver.daedalon.block.AnthophorosBlock;
import com.oliver.daedalon.block.CapitalPartBlock;
import com.oliver.daedalon.block.FinialBlock;
import com.oliver.daedalon.block.FriezeBlock;
import com.oliver.daedalon.block.HedraBlock;
import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.MonopterosBlock;
import com.oliver.daedalon.block.MonopterosPartBlock;
import com.oliver.daedalon.block.ObeliskPartBlock;
import com.oliver.daedalon.block.SizedDecorBlock;
import com.oliver.daedalon.block.FountainBasinPartBlock;
import com.oliver.daedalon.block.FountainBowlModel;
import com.oliver.daedalon.block.PlinthBlock;
import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.block.LanternChainBlock;
import com.oliver.daedalon.block.LanternPartBlock;
import com.oliver.daedalon.block.LanternPlacement;
import com.oliver.daedalon.block.LouterionBasinBlock;
import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import com.oliver.daedalon.item.DaedalonDebugProperties;
import com.oliver.daedalon.item.DecorRotationControl;
import net.minecraft.component.type.DebugStickStateComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DebugStickItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.state.property.Property;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Makes Daedalon model controls consistent without changing vanilla blocks. */
// Run before ERYDON's older companion fallback so current Daedalon owns all of its controls.
@Mixin(value = DebugStickItem.class, priority = 800)
abstract class DebugStickItemMixin {
    private static final String BASIN_SIZE_CONTROL = "basin_size";
    private static final String RAISED_BASE_CONTROL = "raised_base";
    private static final String PLINTH_SIZE_CONTROL = "plinth_size";
    private static final String TIER_CONTROL = "tiers";
    private static final String WATERLOGGED_CONTROL = "waterlogged";
    private static final String FACING_CONTROL = "facing";

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void daedalon$useOrderedRememberedProperty(
            PlayerEntity player,
            BlockState state,
            WorldAccess world,
            BlockPos pos,
            boolean update,
            ItemStack stack,
            CallbackInfoReturnable<Boolean> callback
    ) {
        BlockState targetState = state;
        BlockPos targetPos = pos;
        if (state.getBlock() instanceof LanternPartBlock || state.getBlock() instanceof LanternChainBlock) {
            targetPos=LanternPlacement.resolveOwner(world,pos);
            if (targetPos==null) { callback.setReturnValue(false);return; }
            targetState=world.getBlockState(targetPos);
        }
        if (state.getBlock() instanceof CapitalPartBlock) {
            targetPos = CapitalPartBlock.resolveAnchorPos(world, pos, state);
            if (targetPos==null) { callback.setReturnValue(false); return; }
            targetState = world.getBlockState(targetPos);
            if (!(targetState.getBlock() instanceof CapitalBlock)
                    || targetState.get(CapitalBlock.SIZE) != CapitalBlock.Size.DOUBLE) {
                callback.setReturnValue(false);
                return;
            }
            CapitalPartBlock.repairOffsets(world,targetPos);
        }
        if (state.getBlock() instanceof FountainBasinPartBlock) {
            BlockPos anchorPos = FountainBasinPartBlock.resolveAnchorPos(world, pos, state);
            if (anchorPos == null) {
                callback.setReturnValue(false);
                return;
            }
            targetPos = anchorPos;
            targetState = world.getBlockState(anchorPos);
        }

        if (state.getBlock() instanceof MonopterosPartBlock) {
            BlockPos anchorPos = MonopterosPartBlock.resolveAnchorPos(world, pos, state);
            if (anchorPos == null) { callback.setReturnValue(false); return; }
            targetPos = anchorPos;
            targetState = world.getBlockState(anchorPos);
        }
        if (state.getBlock() instanceof ObeliskPartBlock) {
            BlockPos anchorPos = ObeliskPartBlock.resolveAnchorPos(world, pos, state);
            if (anchorPos == null) { callback.setReturnValue(false); return; }
            targetPos = anchorPos;
            targetState = world.getBlockState(anchorPos);
        }
        if (com.oliver.daedalon.glaux.GlauxRegistry.isGlaux(targetState)) {
            targetPos = com.oliver.daedalon.glaux.GlauxRegistry.basePos(world, targetPos);
            targetState = world.getBlockState(targetPos);
        }
        if (!Daedalon.MOD_ID.equals(Registries.BLOCK.getId(targetState.getBlock()).getNamespace())) {
            return;
        }
        if (!player.isCreativeLevelTwoOp()) {
            callback.setReturnValue(false);
            return;
        }

        if (targetState.getBlock() instanceof FountainBasinBlock basinBlock
                && world.getBlockEntity(targetPos) instanceof FountainBasinBlockEntity basin) {
            editFountain(
                    player,
                    stack,
                    update,
                    player.shouldCancelInteraction(),
                    world,
                    targetPos,
                    targetState,
                    basinBlock,
                    basin,
                    callback
            );
            return;
        }

        List<Property<?>> properties = DaedalonDebugProperties.ordered(targetState);
        String rememberedName = rememberedName(stack, targetState, state);
        Property<?> selected = DaedalonDebugProperties.selectControl(properties,
                DaedalonDebugProperties.remembered(properties, rememberedName), update, player.shouldCancelInteraction());
        if (selected == null) {
            sendMessage(player, Text.translatable(
                    "item.minecraft.debug_stick.empty",
                    Registries.BLOCK.getId(targetState.getBlock()).toString()
            ));
            callback.setReturnValue(false);
            return;
        }
        rememberProperty(stack, targetState, state, selected.getName());

        if (update) {
            boolean backwards = player.shouldCancelInteraction();
            BlockState updated;
            if (selected == FriezeBlock.MANUAL_CORNER) {
                updated = FriezeBlock.cycleManualCorner(world, targetPos, targetState, backwards);
            } else {
                updated = cycleState(targetState, selected, backwards);
                if (updated.getBlock() instanceof FriezeBlock) {
                    updated = FriezeBlock.refresh(world, targetPos, updated);
                }
            }
            if (targetState.getBlock() instanceof LanternBlock && !LanternBlock.canOccupy(world,targetPos,updated)) {
                callback.setReturnValue(true);
                return;
            }
            if (targetState.getBlock() instanceof FinialBlock finial
                    && selected == FinialBlock.SIZE
                    && !finial.canPlaceAt(updated,world,targetPos)) {
                callback.setReturnValue(true);
                return;
            }
            if (targetState.getBlock() instanceof CapitalBlock capital
                    && selected == CapitalBlock.SIZE
                    && !capital.canChangeSize(world,targetPos,updated)) {
                callback.setReturnValue(true);
                return;
            }
            if (targetState.getBlock() instanceof FountainBasinBlock basin
                    && (selected == FountainBasinBlock.SIZE || selected == FountainBasinBlock.RAISED_BASE)
                    && !basin.canChangeSize(world, targetPos, updated)) {
                callback.setReturnValue(true);
                return;
            }
            if (targetState.getBlock() instanceof LouterionBasinBlock basin
                    && selected == LouterionBasinBlock.SIZE && !basin.canPlaceAt(updated, world, targetPos)) {
                callback.setReturnValue(true);
                return;
            }
            if (targetState.getBlock() instanceof MonopterosBlock && !MonopterosBlock.canOccupy(world, targetPos, updated)) {
                callback.setReturnValue(true);
                return;
            }
            if (targetState.getBlock() instanceof SizedDecorBlock
                    && !SizedDecorBlock.canChangeSize(world, targetPos, updated)) {
                callback.setReturnValue(true);
                return;
            }
            world.setBlockState(targetPos, updated, updated.getBlock() instanceof FriezeBlock
                    || com.oliver.daedalon.glaux.GlauxRegistry.isGlaux(updated) ? 3 : 18);
            sendMessage(player, Text.translatable(
                    "item.minecraft.debug_stick.update",
                    displayPropertyName(updated, selected),
                    displayValueName(updated, selected)
            ));
        } else {
            sendMessage(player, Text.translatable(
                    "item.minecraft.debug_stick.select",
                    displayPropertyName(targetState, selected),
                    displayValueName(targetState, selected)
            ));
        }
        callback.setReturnValue(true);
    }

    private static void editFountain(PlayerEntity player,
                                     ItemStack stack,
                                     boolean update,
                                     boolean backwards,
                                     WorldAccess world,
                                     BlockPos pos,
                                     BlockState basinState,
                                     FountainBasinBlock basinBlock,
                                     FountainBasinBlockEntity basin,
                                     CallbackInfoReturnable<Boolean> callback) {
        BlockState plinth = basin.plinthState();
        List<String> controls = DaedalonDebugProperties.fountainControls(plinth != null);
        String rememberedName = rememberedName(stack, basinState, basinState);
        rememberedName = rememberedFountainControl(rememberedName, plinth != null);
        String selected = DaedalonDebugProperties.selectControl(controls, rememberedName, update, backwards);
        rememberControl(stack, selected);

        if (update) {
            String updatedValue;
            boolean replaced;
            switch (selected) {
                case BASIN_SIZE_CONTROL -> {
                    BlockState updated = cycleState(
                            basinState,
                            FountainBasinBlock.SIZE,
                            backwards
                    );
                    if (!basinBlock.canChangeSize(world, pos, updated)) {
                        callback.setReturnValue(true);
                        return;
                    }
                    replaced = world.setBlockState(pos, updated, 18);
                    updatedValue = valueName(updated, FountainBasinBlock.SIZE);
                }
                case RAISED_BASE_CONTROL -> {
                    BlockState updated = cycleState(basinState, FountainBasinBlock.RAISED_BASE, backwards);
                    replaced = basinBlock.canChangeSize(world, pos, updated) && world.setBlockState(pos, updated, 18);
                    updatedValue = valueName(updated, FountainBasinBlock.RAISED_BASE);
                }
                case PLINTH_SIZE_CONTROL -> {
                    BlockState updated = cycleState(plinth, PlinthBlock.SIZE, backwards);
                    replaced = basin.replacePlinth(updated);
                    updatedValue = valueName(updated, PlinthBlock.SIZE);
                }
                case TIER_CONTROL -> {
                    FountainBowlModel.TierCount updated = DaedalonDebugProperties.cycle(
                            basin.allowedTierCounts(),
                            basin.tierCount(),
                            backwards
                    );
                    replaced = basin.replaceTierCount(updated);
                    updatedValue = updated.asString();
                }
                case WATERLOGGED_CONTROL -> {
                    BlockState updated = cycleState(
                            basinState,
                            FountainBasinBlock.WATERLOGGED,
                            backwards
                    );
                    replaced = basinBlock.canChangeSize(world, pos, updated)
                            && world.setBlockState(pos, updated, 18);
                    updatedValue = valueName(updated, FountainBasinBlock.WATERLOGGED);
                }
                case FACING_CONTROL -> {
                    BlockState updated = cycleState(plinth, PlinthBlock.FACING, backwards);
                    replaced = basin.replacePlinth(updated);
                    updatedValue = valueName(updated, PlinthBlock.FACING);
                }
                default -> {
                    callback.setReturnValue(false);
                    return;
                }
            }
            if (!replaced) {
                callback.setReturnValue(true);
                return;
            }
            sendMessage(player, Text.translatable(
                    "item.minecraft.debug_stick.update",
                    selected,
                    updatedValue
            ));
        } else {
            sendMessage(player, Text.translatable(
                    "item.minecraft.debug_stick.select",
                    selected,
                    fountainValueName(basinState, plinth, basin, selected)
            ));
        }
        callback.setReturnValue(true);
    }

    private static String rememberedName(ItemStack stack, BlockState owner, BlockState clicked) {
        String remembered = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT)
                .copyNbt().getString(DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT);
        if (!remembered.isEmpty()) return remembered;
        var vanilla = stack.getOrDefault(DataComponentTypes.DEBUG_STICK_STATE, DebugStickStateComponent.DEFAULT);
        var property = vanilla.properties().get(owner.getRegistryEntry());
        if (property == null) property = vanilla.properties().get(clicked.getRegistryEntry());
        return property == null ? "" : property.getName();
    }

    private static void rememberControl(ItemStack stack, String name) {
        NbtComponent.set(DataComponentTypes.CUSTOM_DATA, stack,
                tag -> tag.putString(DaedalonDebugProperties.REMEMBERED_PROPERTY_NBT, name));
    }

    private static void rememberProperty(ItemStack stack, BlockState owner, BlockState clicked, String name) {
        rememberControl(stack, name);
        // The vanilla component can only serialize properties declared on its target block.
        var selection = stack.getOrDefault(DataComponentTypes.DEBUG_STICK_STATE, DebugStickStateComponent.DEFAULT);
        var ownerProperty = owner.getBlock().getStateManager().getProperty(name);
        var clickedProperty = clicked.getBlock().getStateManager().getProperty(name);
        if (ownerProperty != null) selection = selection.with(owner.getRegistryEntry(), ownerProperty);
        if (clickedProperty != null) selection = selection.with(clicked.getRegistryEntry(), clickedProperty);
        stack.set(DataComponentTypes.DEBUG_STICK_STATE, selection);
    }

    private static String rememberedFountainControl(String rememberedName, boolean hasPlinth) {
        if ("bowls".equals(rememberedName)) {
            return hasPlinth ? TIER_CONTROL : BASIN_SIZE_CONTROL;
        }
        if ("size".equals(rememberedName)) {
            return hasPlinth ? PLINTH_SIZE_CONTROL : BASIN_SIZE_CONTROL;
        }
        return rememberedName;
    }

    private static String fountainValueName(BlockState basinState,
                                            BlockState plinth,
                                            FountainBasinBlockEntity basin,
                                            String control) {
        return switch (control) {
            case BASIN_SIZE_CONTROL -> valueName(basinState, FountainBasinBlock.SIZE);
            case RAISED_BASE_CONTROL -> valueName(basinState, FountainBasinBlock.RAISED_BASE);
            case PLINTH_SIZE_CONTROL -> valueName(plinth, PlinthBlock.SIZE);
            case TIER_CONTROL -> basin.tierCount().asString();
            case WATERLOGGED_CONTROL -> valueName(
                    basinState,
                    FountainBasinBlock.WATERLOGGED
            );
            case FACING_CONTROL -> valueName(plinth, PlinthBlock.FACING);
            default -> "";
        };
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState cycleState(BlockState state, Property property, boolean backwards) {
        if(state.getBlock() instanceof LanternBlock && property==LanternBlock.LIGHT)
            return LanternBlock.withLight(state,DaedalonDebugProperties.cycle(DaedalonDebugProperties.orderedValues(LanternBlock.LIGHT),LanternBlock.light(state),backwards));
        if(state.getBlock() instanceof LanternBlock && property==LanternBlock.MOUNT)
            return LanternBlock.withMount(state,DaedalonDebugProperties.cycle(DaedalonDebugProperties.orderedValues(LanternBlock.MOUNT),state.get(LanternBlock.MOUNT),backwards));
        if(state.getBlock() instanceof HedraBlock && property==HedraBlock.ORIENTATION)
            return HedraBlock.withOrientation(state,DaedalonDebugProperties.cycle(DaedalonDebugProperties.orderedValues(HedraBlock.ORIENTATION),HedraBlock.orientation(state),backwards));
        if (property == Properties.HORIZONTAL_FACING && DecorRotationControl.appliesTo(state)) {
            return DecorRotationControl.cycle(state, backwards);
        }
        Comparable current = state.get(property);
        Comparable next = (Comparable) DaedalonDebugProperties.cycle(
                DaedalonDebugProperties.orderedValues(property),
                current,
                backwards
        );
        return state.with(property, next);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static String valueName(BlockState state, Property property) {
        if(state.getBlock() instanceof LanternBlock && property==LanternBlock.LIGHT) return LanternBlock.light(state).asString();
        if(state.getBlock() instanceof HedraBlock && property==HedraBlock.ORIENTATION) return HedraBlock.orientation(state).asString();
        return property.name(state.get(property));
    }

    private static Object displayPropertyName(BlockState state, Property<?> property) {
        if (state.getBlock() instanceof AnthophorosBlock && property == AnthophorosBlock.CONTENTS)
            return Text.translatable("property.daedalon.planter_contents");
        if (property == FriezeBlock.MANUAL_CORNER) return Text.translatable("property.daedalon.manual_corner");
        if(state.getBlock() instanceof LanternBlock && property==LanternBlock.LIGHT) return Text.translatable("property.daedalon.lantern_light");
        if(state.getBlock() instanceof LanternBlock && property==LanternBlock.MOUNT) return Text.translatable("property.daedalon.lantern_mount");
        if(state.getBlock() instanceof HedraBlock && property==HedraBlock.ORIENTATION) return Text.translatable("property.daedalon.orientation");
        if (property == Properties.HORIZONTAL_FACING && DecorRotationControl.appliesTo(state)) {
            return Text.translatable("property.daedalon.orientation");
        }
        if (state.getBlock() instanceof CapitalBlock) {
            if (property == CapitalBlock.SIZE) return Text.translatable("property.daedalon.capital_size");
            if (property.getName().equals("capital_orientation")) return Text.translatable("property.daedalon.capital_orientation");
        }
        return property.getName();
    }

    private static Object displayValueName(BlockState state, Property<?> property) {
        if (state.getBlock() instanceof AnthophorosBlock && property == AnthophorosBlock.CONTENTS)
            return Text.translatable("option.daedalon.planter.contents." + valueName(state, property));
        if (property == FriezeBlock.MANUAL_CORNER) {
            FriezeBlock.CornerMode mode = state.get(FriezeBlock.MANUAL_CORNER);
            String option = switch (mode) {
                case AUTOMATIC -> "automatic";
                case FIRST_FACE -> "first_face";
                case SECOND_FACE -> "second_face";
                case CORNER -> "corner";
            };
            if (mode != FriezeBlock.CornerMode.AUTOMATIC && state.get(FriezeBlock.JOIN) == FriezeBlock.Join.STRAIGHT) {
                option = "locked";
            }
            return Text.translatable("option.daedalon.manual_corner." + option);
        }
        if(state.getBlock() instanceof LanternBlock && property==LanternBlock.LIGHT) return Text.translatable("option.daedalon.lantern.light."+LanternBlock.light(state).asString());
        if(state.getBlock() instanceof LanternBlock && property==LanternBlock.MOUNT) return Text.translatable("option.daedalon.lantern.mount."+state.get(LanternBlock.MOUNT).asString());
        if(state.getBlock() instanceof HedraBlock && property==HedraBlock.ORIENTATION) return Text.translatable("option.daedalon.hedra.orientation."+valueName(state,property));
        if (property == Properties.HORIZONTAL_FACING && DecorRotationControl.appliesTo(state)) {
            return Text.translatable("option.daedalon.orientation." + DecorRotationControl.valueName(state));
        }
        if (state.getBlock() instanceof CapitalBlock) {
            if (property == CapitalBlock.SIZE) return Text.translatable("option.daedalon.capital.size." + valueName(state, property));
            if (property.getName().equals("capital_orientation")) return Text.translatable("option.daedalon.capital.orientation." + valueName(state, property));
        }
        return valueName(state, property);
    }

    private static void sendMessage(PlayerEntity player, Text message) {
        ((ServerPlayerEntity) player).sendMessageToClient(message, true);
    }
}
