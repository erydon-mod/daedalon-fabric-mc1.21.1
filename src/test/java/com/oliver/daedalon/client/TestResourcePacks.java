package com.oliver.daedalon.client;

import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackCompatibility;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackPosition;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.resource.featuretoggle.FeatureSet;
import net.minecraft.text.Text;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class TestResourcePacks {
    private TestResourcePacks() {}

    public static ResourcePackInfo info(String id) {
        return new ResourcePackInfo(id, Text.literal(id), ResourcePackSource.NONE, Optional.empty());
    }

    public static ResourcePackProfile profile(String id, Supplier<ResourcePack> factory, String description) {
        return new ResourcePackProfile(info(id), new ResourcePackProfile.PackFactory() {
            @Override public ResourcePack open(ResourcePackInfo info) {
                return factory.get();
            }

            @Override public ResourcePack openWithOverlays(ResourcePackInfo info, ResourcePackProfile.Metadata metadata) {
                return factory.get();
            }
        }, new ResourcePackProfile.Metadata(Text.literal(description), ResourcePackCompatibility.COMPATIBLE,
                FeatureSet.empty(), List.of()),
                new ResourcePackPosition(false, ResourcePackProfile.InsertionPosition.TOP, false));
    }
}
