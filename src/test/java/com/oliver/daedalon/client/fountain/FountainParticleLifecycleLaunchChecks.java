package com.oliver.daedalon.client.fountain;

import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.thread.ThreadExecutor;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Isolated Fabric launch fixture. Exercises network callbacks against the real Minecraft client executor. */
public final class FountainParticleLifecycleLaunchChecks {
    private FountainParticleLifecycleLaunchChecks() {}

    public static void run() throws Exception {
        var client = allocate(MinecraftClient.class);
        var tasks = new ConcurrentLinkedQueue<Runnable>();
        field(ThreadExecutor.class, "tasks").set(client, tasks);
        field(MinecraftClient.class, "thread").set(client, Thread.currentThread());
        var singleton = field(MinecraftClient.class, "instance");
        var previous = singleton.get(null);
        var workers = Executors.newFixedThreadPool(4);
        try {
            singleton.set(null, client);
            var firstWorld = allocate(ClientWorld.class);
            var secondWorld = allocate(ClientWorld.class);
            var firstHandler = allocate(ClientPlayNetworkHandler.class);
            var secondHandler = allocate(ClientPlayNetworkHandler.class);
            var firstBasin = allocate(FountainBasinBlockEntity.class);
            var secondBasin = allocate(FountainBasinBlockEntity.class);
            client.player = allocate(ClientPlayerEntity.class);
            var connection = field(ClientPlayerEntity.class, "networkHandler");
            connection.set(client.player, firstHandler);
            client.world = firstWorld;
            FountainParticles.register();
            var load = ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.invoker();
            var unload = ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.invoker();
            var disconnect = ClientPlayConnectionEvents.DISCONNECT.invoker();
            load.onLoad(firstBasin, firstWorld);
            expect(firstWorld, 1);

            workers.submit(() -> {
                unload.onUnload(firstBasin, firstWorld);
                disconnect.onPlayDisconnect(firstHandler, client);
                load.onLoad(firstBasin, firstWorld);
            }).get();
            expect(firstWorld, 1);
            if (tasks.size() != 3) throw new AssertionError("Network events bypassed the client queue");
            client.world = secondWorld;
            connection.set(client.player, secondHandler);
            load.onLoad(secondBasin, secondWorld);
            client.runTasks(tasks::isEmpty);
            expect(secondWorld, 1);

            List<Future<?>> pending = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                var basin = allocate(FountainBasinBlockEntity.class);
                pending.add(workers.submit(() -> {
                    for (int j = 0; j < 500; j++) {
                        load.onLoad(basin, secondWorld);
                        unload.onUnload(basin, secondWorld);
                    }
                }));
            }
            for (var work : pending) {
                client.runTasks(work::isDone);
                work.get();
            }
            client.runTasks(tasks::isEmpty);
            expect(secondWorld, 1);
            workers.submit(() -> disconnect.onPlayDisconnect(secondHandler, client)).get();
            expect(secondWorld, 1);
            client.runTasks(tasks::isEmpty);
            expect(null, 0);
        } finally {
            workers.shutdownNow();
            singleton.set(null, previous);
        }
    }

    private static void expect(ClientWorld world, int count) throws Exception {
        var sources = (List<?>) field(FountainParticles.class, "SOURCES").get(null);
        if (field(FountainParticles.class, "world").get(null) != world || sources.size() != count) {
            throw new AssertionError("Unexpected fountain world or source count, expected " + count
                    + " and found " + sources.size());
        }
    }

    private static Field field(Class<?> owner, String name) throws ReflectiveOperationException {
        Field member = owner.getDeclaredField(name);
        member.setAccessible(true);
        return member;
    }

    private static <T> T allocate(Class<T> type) throws ReflectiveOperationException {
        var unsafe = (sun.misc.Unsafe) field(sun.misc.Unsafe.class, "theUnsafe").get(null);
        return type.cast(unsafe.allocateInstance(type));
    }
}
