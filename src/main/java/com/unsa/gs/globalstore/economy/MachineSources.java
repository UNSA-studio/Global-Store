package com.unsa.gs.globalstore.economy;

import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;

/** Optional server-side extensions. Install during common setup, before the first data load.
 * A source can publish native holders OR normalized profiles for machines with private registries.
 * A reader is keyed by registered RecipeType, not by the datapack's recipe namespace.
 */
public final class MachineSources {
    private MachineSources() {}
    public interface Sink {
        void recipe(RecipeHolder<?> holder);
        void profile(ResourceLocation id, JsonObject profile);
    }
    @FunctionalInterface public interface Source {void collect(MinecraftServer server, Sink sink);}
    @FunctionalInterface public interface Reader {JsonObject read(MinecraftServer server, RecipeHolder<?> holder);}
    static final Map<ResourceLocation,Source> sources = new ConcurrentSkipListMap<>();
    static final Map<ResourceLocation,Reader> readers = new ConcurrentSkipListMap<>();
    public static void registerSource(ResourceLocation id, Source source) {
        if(sources.putIfAbsent(id,source)!=null)throw new IllegalStateException("Duplicate recipe source: "+id);
    }
    public static void registerReader(ResourceLocation type, Reader reader) {
        if(readers.putIfAbsent(type,reader)!=null)throw new IllegalStateException("Duplicate recipe reader: "+type);
    }
}