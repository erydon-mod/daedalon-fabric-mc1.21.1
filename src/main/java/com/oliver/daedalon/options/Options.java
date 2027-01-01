package com.oliver.daedalon.options;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.BucketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import java.util.List;

/** Each mod owns its own channel and validates its own edits, including standalone installs. */
public final class Options implements ModInitializer {
    static final String ID = "daedalon";
    static final CustomPayload.Id<Edit> CHANNEL = new CustomPayload.Id<>(Identifier.of(ID, "block_options_v1"));
    static final int MAX_STEPS = 64;

    public static boolean primary(BlockState state, ItemStack stack) {
        return stack.isEmpty() || (!stack.isOf(state.getBlock().asItem()) && !stack.isOf(Items.DEBUG_STICK)
                && !(stack.getItem() instanceof BucketItem));
    }

    public static <T extends Comparable<T>> List<BlockState> values(BlockState state, Property<T> property) {
        return property.getValues().stream().map(v -> state.with(property, v)).toList();
    }

    static boolean owns(BlockState state) {
        return ID.equals(Registries.BLOCK.getId(state.getBlock()).getNamespace());
    }

    record Edit(BlockPos hit, BlockPos anchor, int expected, int[] path) implements CustomPayload {
        static final PacketCodec<PacketByteBuf, Edit> CODEC = PacketCodec.of(Edit::write, Edit::read);

        @Override public Id<Edit> getId() { return CHANNEL; }

        private void write(PacketByteBuf buf) {
            buf.writeBlockPos(hit).writeBlockPos(anchor).writeVarInt(expected);
            buf.writeVarInt(path.length);
            for (int state : path) buf.writeVarInt(state);
        }

        private static Edit read(PacketByteBuf buf) {
            BlockPos hit = buf.readBlockPos();
            BlockPos anchor = buf.readBlockPos();
            int expected = buf.readVarInt();
            int count = buf.readVarInt();
            if (count < 1 || count > MAX_STEPS || buf.readableBytes() < count || buf.readableBytes() > count * 5) {
                throw new io.netty.handler.codec.DecoderException("Invalid block options path size");
            }
            int[] path = new int[count];
            for (int i = 0; i < count; i++) path[i] = buf.readVarInt();
            if (buf.isReadable()) throw new io.netty.handler.codec.DecoderException("Trailing block options data");
            return new Edit(hit, anchor, expected, path);
        }
    }

    @Override public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(CHANNEL, Edit.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CHANNEL, (edit, context) -> {
            var player = context.player();
            if (!apply(player, player.getServerWorld(), edit.hit(), edit.anchor(), edit.expected(), edit.path()))
                player.sendMessage(Text.literal("Can't edit this block. Aim at it again in Creative.")
                        .styled(style -> style.withFont(Identifier.of(ID, "cinzel"))), true);
        });
    }

    private static boolean editable(ServerWorld world, ServerPlayerEntity player, BlockPos pos) {
        return !world.isOutOfHeightLimit(pos) && world.isChunkLoaded(pos)
                && world.getWorldBorder().contains(pos) && world.canPlayerModifyAt(player, pos);
    }

    static boolean apply(ServerPlayerEntity player, ServerWorld world, BlockPos hit, BlockPos anchor,
                         int expected, int[] path) {
        if (player.getServerWorld() != world || !player.isAlive() || !player.isCreative()
                || !player.canModifyBlocks() || player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(hit)) > 36
                || !editable(world, player, hit) || !editable(world, player, anchor)
                || !owns(world.getBlockState(hit)) || !anchor.equals(OptionPolicy.anchor(world, hit))) return false;
        BlockState start = world.getBlockState(anchor);
        if (!owns(start) || Block.getRawIdFromState(start) != expected) return false;
        // Replay allowed transitions on a draft. Only the final state reaches the world.
        BlockState current = start;
        for (int raw : path) {
            BlockState next = Block.getStateFromRawId(raw);
            if (!next.isOf(start.getBlock()) || Block.getRawIdFromState(next) != raw || next == current) return false;
            boolean allowed = false;
            for (Property<?> p : OptionPolicy.controls(world, anchor, current)) {
                if (OptionPolicy.choices(world, anchor, current, p).contains(next)) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) return false;
            current = next;
        }
        return current != start && OptionPolicy.apply(player, anchor, start, current);
    }
}
