package com.unsa.gs.globalstore.economy;

import java.lang.reflect.*;
import java.util.*;

/** Optional adapters: inspect published, counted input APIs without loading the mod on clients. */
final class RecipeMaterials {
    record Input(Object ingredient, int count) {}

    static void prepare(Object recipe, net.minecraft.core.HolderLookup.Provider registries) {
        if (!recipe.getClass().getName().equals("com.tacz.guns.crafting.GunSmithTableRecipe")) return;
        try { recipe.getClass().getMethod("init", net.minecraft.core.HolderLookup.Provider.class).invoke(recipe, registries); }
        catch (ReflectiveOperationException ex) { throw new IllegalArgumentException("TaCZ 配方初始化失败", ex); }
    }

    static Object optional(Object target, String method) {
        try { return target.getClass().getMethod(method).invoke(target); }
        catch (NoSuchMethodException ex) { return null; }
        catch (ReflectiveOperationException ex) { throw new IllegalArgumentException("适配器调用失败 " + method, ex); }
    }

    static List<Input> counted(Object recipe) {
        // TaCZ 1.21.1 exposes GunSmithTableIngredient through getInputs(), NOT getIngredients().
        Object inputs = optional(recipe, "getInputs");
        if (!(inputs instanceof Collection<?>)) inputs = optional(recipe, "getSizedIngredients");
        if (!(inputs instanceof Collection<?> list) || list.isEmpty()) return null;
        List<Input> out = new ArrayList<>();
        for (Object input : list) {
            Object ingredient = optional(input, "getIngredient");
            if (ingredient == null) ingredient = optional(input, "ingredient");
            Object number = optional(input, "getCount");
            if (number == null) number = optional(input, "count");
            if (ingredient == null || !(number instanceof Number n) || n.longValue() < 1 || n.longValue() > 1_000_000)
                throw new IllegalArgumentException("无法精确导出计数原料");
            out.add(new Input(ingredient, n.intValue()));
        }
        return out;
    }

}
