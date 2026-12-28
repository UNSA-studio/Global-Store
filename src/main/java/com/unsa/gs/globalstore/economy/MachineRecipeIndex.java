package com.unsa.gs.globalstore.economy;

import com.google.gson.*;
import com.mojang.serialization.JsonOps;
import java.io.Reader;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import static com.unsa.gs.globalstore.economy.RecipeMaterials.*;

/** Read-only server recipe bridge. Never loads JEI/client classes or runs a recipe's assemble/roll method. */
final class MachineRecipeIndex implements MachineSources.Sink {
    private static final String CREATE="com.simibubi.create.content.processing.", MEK="mekanism.api.recipes.",
            IE="blusunrize.immersiveengineering.api.crafting.", AE="appeng.recipes.handlers.", TACZ="com.tacz.guns.crafting.GunSmithTableRecipe";
    private final MinecraftServer server;
    private final Catalog catalog;
    private final Map<ResourceLocation,RecipeHolder<?>> recipes=new TreeMap<>();
    private final Map<ResourceLocation,JsonObject> profiles=new TreeMap<>();
    private final Map<ResourceLocation,ItemStack> outputs=new HashMap<>();
    private final Set<ResourceLocation> failed=new HashSet<>();
    private final Map<String,Integer> ticks=new HashMap<>();
    private final Map<String,Long> fees=new HashMap<>();

    MachineRecipeIndex(MinecraftServer server,Catalog catalog){this.server=server;this.catalog=catalog;}
    @Override public void recipe(RecipeHolder<?> holder){recipes.putIfAbsent(holder.id(),holder);}
    @Override public void profile(ResourceLocation id,JsonObject value){profiles.put(id,value.deepCopy());}
    private void failure(Object id, String key, Exception ex){catalog.warning(key,id+"："+Objects.toString(ex.getMessage(),ex.getClass().getSimpleName()));}
    void collect(){
        server.getRecipeManager().getRecipes().forEach(this::recipe);
        MachineSources.sources.forEach((id,source)->{try{source.collect(server,this);}catch(RuntimeException ex){failure(id,"",ex);}});
        var resources=server.getResourceManager();
        resources.getResource(ResourceLocation.fromNamespaceAndPath("globalstore","economy_policy.json")).ifPresent(resource->{
            try(Reader in=resource.openAsReader()) {
                var policy=JsonParser.parseReader(in).getAsJsonObject();
                if(policy.has("chemicalTicks"))policy.getAsJsonObject("chemicalTicks").entrySet().forEach(k->ticks.put(k.getKey(),positive(k.getValue())));
                if(policy.has("machineFeeMilliCC"))policy.getAsJsonObject("machineFeeMilliCC").entrySet().forEach(k->fees.put(k.getKey(),(long)positive(k.getValue())));
            } catch(Exception e){throw new IllegalArgumentException("机器成本配置错误",e);}
        });
        resources.listResources("globalstore/machines",r->r.getPath().endsWith(".json")).forEach((id,res)->{
            try(Reader in=res.openAsReader()){
                var json=JsonParser.parseReader(in).getAsJsonObject();
                profile(json.has("replaces")?ResourceLocation.parse(json.get("replaces").getAsString()):id,json);
            }catch(Exception ex){failure(id,"",ex);}
        });
        // First pass only registers result prototypes. No full-registry scan inside an ingredient loop.
        recipes.forEach((id,holder)->{
            if(profiles.containsKey(id))return;
            try{
                Recipe<?> recipe=holder.value();
                var type=BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType());
                var reader=type==null?null:MachineSources.readers.get(type);
                if(reader!=null){profile(id,reader.read(server,holder));return;}
                if(is(recipe,TACZ))prepare(recipe,server.registryAccess());
                if(is(recipe,MEK+"ItemStackToChemicalRecipe"))return;
                ItemStack stack=recipe.getResultItem(server.registryAccess());
                if(stack!=null&&!stack.isEmpty()){
                    catalog.output(stack);outputs.put(id,stack.copy());
                }
            }catch(RuntimeException ex){failed.add(id);failure(id,"",ex);}
        });
        profiles.forEach((id,json)->{
            try{JsonObject out=json.getAsJsonObject("result");if(!out.has("fluid")&&!out.has("chemical"))catalog.output(stack(out));}
            catch(RuntimeException ex){failed.add(id);failure(id,"",ex);}
        });
        recipes.forEach((id,holder)->{
            if(failed.contains(id)||profiles.containsKey(id))return;
            Recipe<?> recipe=holder.value();ItemStack out=outputs.get(id);
            String machine=Objects.toString(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()),recipe.getClass().getSimpleName());
            Job job=new Job(id,machine);
            try{if(out!=null)job.itemResult(out);job.read(recipe);job.commit();}
            catch(RuntimeException ex){failure(machine+" / "+id,job.result,ex);}
        });
        profiles.forEach((id,json)->{
            if(failed.contains(id))return;
            Job job=new Job(id,"globalstore:profile");
            try{job.readProfile(json);job.commit();}catch(RuntimeException ex){failure(id,job.result,ex);}
        });
    }
    private static int positive(JsonElement e){return count(e.getAsBigDecimal().intValueExact());}
    private static int count(long n){if(n<1||n>Integer.MAX_VALUE)throw new IllegalArgumentException("原料或产出数量无效");return (int)n;}
    private ItemStack stack(JsonObject choice){
        JsonObject json=new JsonObject();json.add("id",choice.get("item"));
        if(choice.has("components"))json.add("components",choice.get("components"));
        return ItemStack.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE,server.registryAccess()),json).getOrThrow();
    }
    private static String bulk(JsonObject obj){String kind=obj.has("fluid")?"fluid":"chemical";return kind+":"+ResourceLocation.parse(obj.get(kind).getAsString());}
    private static String fluidKey(FluidStack stack){
        if(stack.isEmpty()||!stack.getComponentsPatch().isEmpty())throw new IllegalArgumentException("空流体或流体含特殊组件");
        return "fluid:"+BuiltInRegistries.FLUID.getKey(stack.getFluid());
    }
    private static String chemicalKey(Object stack){return "chemical:"+required(stack,"getTypeRegistryName");}
    private static List<?> values(Object value){
        if(value instanceof Collection<?> collection)return List.copyOf(collection);
        if(value instanceof Object[] array)return Arrays.asList(array);
        throw new IllegalArgumentException("配方原料集合格式不支持");
    }
    private static Object single(Object value){List<?> list=values(value);if(list.size()!=1)throw new IllegalArgumentException("产物随输入变化");return list.getFirst();}
    private static boolean is(Object value,String type){for(Class<?> c=value.getClass();c!=null;c=c.getSuperclass())if(c.getName().equals(type))return true;return false;}
    private static Object field(Object value,String name){try{return value.getClass().getField(name).get(value);}catch(ReflectiveOperationException e){throw new IllegalArgumentException("缺少公开字段 "+name,e);}}
    private static Object required(Object value,String name){Object result=optional(value,name);if(result==null)throw new IllegalArgumentException("缺少公开接口 "+name);return result;}
    private static long n(Object value,String name){return ((Number)required(value,name)).longValue();}
    private static boolean hasContents(Object value){return value!=null&&(!(value instanceof Collection<?> values)||!values.isEmpty());}

    private final class Job {
        final ResourceLocation id;
        String machine,result="",note="";
        int amount,chance=RecipeCosts.CERTAIN;
        long heat;
        final List<Map<String,Integer>> slots=new ArrayList<>();
        Job(ResourceLocation id,String machine){this.id=id;this.machine=machine;}
        void itemResult(ItemStack stack){result=catalog.output(stack);amount=count(stack.getCount());}
        void commit(){
            if(result.isBlank())throw new IllegalArgumentException("缺少静态主产物，需要配方适配器");
            long total=Math.addExact(heat,fees.getOrDefault(machine,0L));
            catalog.route(new RecipeCosts.Route(id.toString(),machine,total,result,amount,chance,slots,note));
        }
        void put(Map<String,Integer> choices){
            if(choices.isEmpty())throw new IllegalArgumentException("原料标签没有有效候选");
            slots.add(Collections.unmodifiableMap(choices));
        }
        void ingredient(Ingredient value,int units){put(catalog.choices(value,count(units)));}
        void sized(Object value){
            if(value instanceof Ingredient i)ingredient(i,1);
            else if(value instanceof SizedIngredient i)ingredient(i.ingredient(),i.count());
            else if(is(value,IE+"IngredientWithSize"))ingredient((Ingredient)required(value,"getBaseIngredient"),count(n(value,"getCount")));
            else if(is(value,MEK+"ingredients.ItemStackIngredient"))sized(required(value,"ingredient"));
            else if(value instanceof ItemStack stack)put(Map.of(catalog.identity(stack),count(stack.getCount())));
            else {
                Object inner=optional(value,"getIngredient");if(inner==null)inner=optional(value,"ingredient");
                Object size=optional(value,"getCount");if(size==null)size=optional(value,"count");
                if(!(inner instanceof Ingredient i)||!(size instanceof Number n))throw new IllegalArgumentException("未知计数原料 "+value.getClass().getSimpleName());
                ingredient(i,count(n.longValue()));
            }
        }
        void fluids(Object inputs,int multiplier){
            for(Object input:values(inputs)){
                Map<String,Integer> choices=new TreeMap<>();
                if(input instanceof SizedFluidIngredient fluid){for(var f:fluid.getFluids())choices.put(fluidKey(f),Math.multiplyExact(fluid.amount(),multiplier));}
                else if(input instanceof FluidStack fluid)choices.put(fluidKey(fluid),Math.multiplyExact(fluid.getAmount(),multiplier));
                else throw new IllegalArgumentException("未知流体消耗格式");
                put(choices);
            }
        }
        void read(Recipe<?> recipe){
            if(is(recipe,TACZ)){
                var inputs=counted(recipe);if(inputs==null)throw new IllegalArgumentException("TaCZ 工作台没有输入");
                for(var item:inputs)ingredient((Ingredient)item.ingredient(),item.count());note="TaCZ · 按工作台实际件数";return;
            }
            if(is(recipe,CREATE+"sequenced.SequencedAssemblyRecipe")){
                int loops=count(n(recipe,"getLoops"));ingredient((Ingredient)required(recipe,"getIngredient"),1);
                for(var step:values(required(recipe,"getSequence")))createInputs((Recipe<?>)required(step,"getRecipe"),loops,true);
                chance=RecipeCosts.probability(((Number)required(recipe,"getOutputChance")).doubleValue());
                note="序列装配 ×"+loops+"；中间件不重复计费，副产物不抵扣";return;
            }
            if(is(recipe,CREATE+"recipe.ProcessingRecipe")){
                createInputs(recipe,1,false);
                var items=values(required(recipe,"getRollableResults"));var fluids=values(required(recipe,"getFluidResults"));
                if(!items.isEmpty()){
                    Object first=items.getFirst();itemResult((ItemStack)required(first,"getStack"));
                    chance=RecipeCosts.probability(((Number)required(first,"getChance")).doubleValue());
                }else if(!fluids.isEmpty()){
                    FluidStack stack=(FluidStack)fluids.getFirst();result=fluidKey(stack);amount=count(stack.getAmount());
                }
                if(items.size()+fluids.size()>1)note+="副产物不抵扣；";
                Object heatLevel=optional(recipe,"getRequiredHeat");if(heatLevel!=null&&!heatLevel.toString().equalsIgnoreCase("none"))note+="热源 "+heatLevel+"；";
                return;
            }
            if(is(recipe,MEK+"ItemStackToChemicalRecipe")){
                sized(required(recipe,"getInput"));Object output=single(required(recipe,"getOutputDefinition"));
                result=chemicalKey(output);amount=count(n(output,"getAmount"));return;
            }
            if(is(recipe,MEK+"ItemStackChemicalToItemStackRecipe")){
                sized(required(recipe,"getItemInput"));Object chem=required(recipe,"getChemicalInput");
                int factor=1;
                if(Boolean.TRUE.equals(required(recipe,"perTickUsage"))){
                    factor=ticks.getOrDefault(machine,0);if(factor==0)throw new IllegalArgumentException("需在 chemicalTicks 配置每次加工耗时");
                    note="化学品按 "+factor+" tick 估算";
                }
                Map<String,Integer> options=new TreeMap<>();
                for(var stack:values(required(chem,"getRepresentations")))options.put(chemicalKey(stack),Math.multiplyExact(count(n(chem,"amount")),factor));
                put(options);itemResult((ItemStack)single(required(recipe,"getOutputDefinition")));return;
            }
            if(is(recipe,MEK+"CombinerRecipe")){
                sized(required(recipe,"getMainInput"));sized(required(recipe,"getExtraInput"));itemResult((ItemStack)single(required(recipe,"getOutputDefinition")));return;
            }
            if(is(recipe,MEK+"ItemStackToItemStackRecipe")){
                sized(required(recipe,"getInput"));itemResult((ItemStack)single(required(recipe,"getOutputDefinition")));return;
            }
            if(is(recipe,MEK+"SawmillRecipe")){
                sized(required(recipe,"getInput"));itemResult((ItemStack)single(required(recipe,"getMainOutputDefinition")));note="锯木机副产物不抵扣";return;
            }
            if(is(recipe,AE+"InscriberRecipe")){
                sized(required(recipe,"getMiddleInput"));String mode=((Enum<?>)required(recipe,"getProcessType")).name();
                if(mode.equals("PRESS")){
                    for(String method:List.of("getTopOptional","getBottomOptional")){Ingredient i=(Ingredient)required(recipe,method);if(!i.isEmpty())ingredient(i,1);}
                }else if(mode.equals("INSCRIBE"))note="上下压印模板可复用，不按耗材计价";
                else throw new IllegalArgumentException("未知压印模式");
                return;
            }
            if(is(recipe,AE+"ChargerRecipe")){sized(required(recipe,"getIngredient"));return;}
            if(is(recipe,IE+"AlloyRecipe")){sized(field(recipe,"input0"));sized(field(recipe,"input1"));return;}
            if(is(recipe,IE+"ArcFurnaceRecipe")){
                sized(field(recipe,"input"));for(var extra:values(field(recipe,"additives")))sized(extra);note="电弧炉副产物不抵扣";return;
            }
            if(is(recipe,IE+"MetalPressRecipe")||is(recipe,IE+"BlastFurnaceRecipe")||is(recipe,IE+"CrusherRecipe")){
                sized(field(recipe,"input"));note="不重复计入可复用模具；副产物不抵扣";return;
            }
            if(is(recipe,MEK+"MekanismRecipe")||recipe.getClass().getName().startsWith(IE))throw new IllegalArgumentException("该机器尚无完整成本适配器");
            generic(recipe);
        }
        void createInputs(Recipe<?> recipe,int factor,boolean step){
            var list=recipe.getIngredients();boolean keep=Boolean.TRUE.equals(optional(recipe,"shouldKeepHeldItem"));
            if(step&&list.isEmpty())throw new IllegalArgumentException("序列没有中间件");
            for(int i=step?1:0;i<list.size();i++){
                if(i==1&&keep){note+="保留手持物；";continue;}
                if(!list.get(i).isEmpty())ingredient(list.get(i),factor);
            }
            fluids(required(recipe,"getFluidIngredients"),factor);
        }
        void generic(Recipe<?> recipe){
            if(result.isBlank())throw new IllegalArgumentException("动态产物未提供静态结果");
            if(recipe instanceof AbstractCookingRecipe cooking)heat=Math.max(1,cooking.getCookingTime()*1000L/1600);
            if(recipe instanceof CraftingRecipe||recipe instanceof AbstractCookingRecipe||recipe instanceof StonecutterRecipe||recipe instanceof SmithingRecipe){
                for(Ingredient i:recipe.getIngredients())if(!i.isEmpty())ingredient(i,1);return;
            }
            for(String method:List.of("getChemicalInput","getChemicalInputs","getGasInput","getGasInputs","getRollableResults","getChance"))
                if(hasContents(optional(recipe,method)))throw new IllegalArgumentException("额外原料或概率未解析："+method);
            Object inputs=optional(recipe,"getSizedIngredients");if(inputs==null)inputs=optional(recipe,"getInputs");
            if(inputs==null)inputs=optional(recipe,"getItemInputs");
            if(inputs!=null){for(var input:values(inputs))sized(input);}
            else if(!recipe.getIngredients().isEmpty())for(Ingredient i:recipe.getIngredients()){if(!i.isEmpty())ingredient(i,1);}
            else {Object one=optional(recipe,"getInput");if(one!=null)sized(one);}
            Object fluids=optional(recipe,"getFluidIngredients");if(fluids==null)fluids=optional(recipe,"getFluidInputs");
            if(fluids!=null)fluids(fluids,1);else {Object one=optional(recipe,"getFluidInput");if(one!=null)fluids(List.of(one),1);}
            note="通用适配：按公开原料估算";
        }
        void readProfile(JsonObject profile){
            machine=ResourceLocation.parse(profile.get("machine").getAsString()).toString();
            JsonObject out=profile.getAsJsonObject("result");
            result=out.has("item")?catalog.output(stack(out)):bulk(out);amount=out.has("count")?positive(out.get("count")):1;
            if(out.has("chance"))chance=RecipeCosts.probability(out.get("chance").getAsDouble());
            if(profile.has("extraMilliCC"))heat=profile.get("extraMilliCC").getAsBigDecimal().longValueExact();
            if(heat<0)throw new IllegalArgumentException("额外成本不能为负数");
            for(var input:profile.getAsJsonArray("inputs")){
                var choices=new TreeMap<String,Integer>();
                Iterable<JsonElement> options=input.isJsonArray()?input.getAsJsonArray():List.of(input);
                for(JsonElement e:options){
                    var obj=e.getAsJsonObject();int units=obj.has("count")?positive(obj.get("count")):1;
                    if(obj.has("tag")){
                        var key=net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,ResourceLocation.parse(obj.get("tag").getAsString()));
                        catalog.choices(Ingredient.of(key),units).forEach((k,v)->choices.merge(k,v,Math::min));
                    }else choices.merge(obj.has("item")?catalog.identity(stack(obj)):bulk(obj),units,Math::min);
                }
                put(choices);
            }
            note="服务端扩展配方";
        }
    }
}
