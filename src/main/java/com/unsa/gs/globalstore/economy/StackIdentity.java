package com.unsa.gs.globalstore.economy;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.ItemStack;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Trade identity is a complete one-item component prototype, not merely its registry item. */
public final class StackIdentity {
    private StackIdentity() {}

    static String canonical(JsonElement value) {return normalize(value).toString();}
    private static JsonElement normalize(JsonElement value) {
        if(value.isJsonObject()) {
            var sorted=new JsonObject();var obj=value.getAsJsonObject();
            for(String key:new TreeSet<>(obj.keySet())) sorted.add(key,normalize(obj.get(key)));
            return sorted;
        }
        if(value.isJsonArray()) {
            var array=new JsonArray();for(var v:value.getAsJsonArray())array.add(normalize(v));return array;
        }
        return value;
    }
    public static String key(ItemStack stack, HolderLookup.Provider registries) {
        String base = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if (ItemStack.isSameItemSameComponents(stack, new ItemStack(stack.getItem()))) return base;
        JsonElement encoded = ItemStack.CODEC.encodeStart(RegistryOps.create(JsonOps.INSTANCE, registries), stack.copyWithCount(1)).getOrThrow();
        return base + "#" + UUID.nameUUIDFromBytes(canonical(encoded).getBytes(StandardCharsets.UTF_8));
    }

    public static String save(ItemStack stack, HolderLookup.Provider registries) {
        return stack.copyWithCount(1).save(registries).toString();
    }

    public static ItemStack parse(String text, HolderLookup.Provider registries) {
        try { return ItemStack.parse(registries, TagParser.parseTag(text)).orElse(ItemStack.EMPTY); }
        catch (Exception ex) { return ItemStack.EMPTY; }
    }
}
