package com.unsa.gs.globalstore.economy;
import com.google.gson.*;
import com.unsa.gs.globalstore.GlobalStore;
import java.io.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;

/** Server-only recipe/loot index. Prices are thousandths of CC; never client supplied. */
public final class Catalog {
 public record Entry(String id,Item item,long base,long max,boolean black,String source) {}
 private record Edge(String recipe,long heat,String result,int count,List<Map<String,Integer>> ingredients) {}
 public final Map<String,Entry> entries=new TreeMap<>();
 public final List<String> diagnostics=new ArrayList<>();
 private final Map<String,Long> costs=new HashMap<>();
 private final Map<String,String> origins=new HashMap<>();
 private final Set<String> natural=new HashSet<>(), forceMarket=new HashSet<>(), forceBlack=new HashSet<>(), excluded=new HashSet<>();
 private final Map<String,Edge> chosen=new HashMap<>();
 private final Map<String,Integer> routes=new HashMap<>();
 private final List<Edge> edges=new ArrayList<>();
 private final Set<String> recipeOutputs=new HashSet<>();
 private final Map<String,Long> fixed=new HashMap<>();
 public static String key(Item item){return BuiltInRegistries.ITEM.getKey(item).toString();}
 public static Catalog build(MinecraftServer server){Catalog c=new Catalog();c.initialize(server);return c;}
 private void initialize(MinecraftServer server) {
  Collections.addAll(forceBlack,"minecraft:bedrock","minecraft:barrier","minecraft:command_block","minecraft:chain_command_block","minecraft:repeating_command_block","minecraft:structure_block","minecraft:structure_void","minecraft:jigsaw","minecraft:light","minecraft:knowledge_book","minecraft:debug_stick","minecraft:end_portal_frame","minecraft:elytra","minecraft:golden_apple","minecraft:enchanted_golden_apple","minecraft:reinforced_deepslate","minecraft:spawner","minecraft:budding_amethyst");
  excluded.add("minecraft:air");
  // Primary resources have explicit anchors, with data-pack policy overrides.
  anchor("diamond",50000);anchor("emerald",5000);anchor("iron_ingot",4000);anchor("gold_ingot",10000);anchor("copper_ingot",1000);
  anchor("coal",1000);anchor("redstone",1000);anchor("lapis_lazuli",1000);anchor("quartz",2000);anchor("netherite_scrap",200000);anchor("ancient_debris",200000);
  anchor("raw_iron",3500);anchor("raw_gold",9000);anchor("raw_copper",900);anchor("amethyst_shard",1000);
  anchor("nether_star",500000);anchor("ender_pearl",5000);anchor("blaze_rod",10000);anchor("ghast_tear",30000);anchor("shulker_shell",50000);
  anchor("totem_of_undying",100000);anchor("heart_of_the_sea",100000);anchor("trident",100000);anchor("dragon_egg",1000000);
  loadPolicy(server);
  for(String folder:List.of("loot_table","worldgen/configured_feature")) {
   server.getResourceManager().listResources(folder,l->l.getPath().endsWith(".json")).forEach((id,res)->{
    try(Reader reader=res.openAsReader()){scanNatural(JsonParser.parseReader(reader),folder.equals("loot_table"));}
    catch(Exception ex){diagnostics.add("无法分析资源 "+id);}
   });
  }
  for(Item item:BuiltInRegistries.ITEM){
   String id=key(item);
   if(item instanceof com.unsa.gs.globalstore.core.coin.CoinItem)excluded.add(id);
   if(item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath("globalstore","market_items"))))forceMarket.add(id);
   if(item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath("globalstore","black_market_items"))))forceBlack.add(id);
   if(item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM,ResourceLocation.fromNamespaceAndPath("globalstore","excluded_items"))))excluded.add(id);
  }
  for(RecipeHolder<?> holder:server.getRecipeManager().getRecipes()){
   try {
    Recipe<?> recipe=holder.value();ItemStack out=recipe.getResultItem(server.registryAccess());
    if(out.isEmpty() || recipe.getIngredients().isEmpty()||!ItemStack.isSameItemSameComponents(out,new ItemStack(out.getItem()))){diagnostics.add("动态或组件配方 "+holder.id());continue;}
    List<Map<String,Integer>> ingredients=new ArrayList<>();boolean valid=true;
    for(Ingredient ing:recipe.getIngredients()){
     if(ing.isEmpty())continue;Map<String,Integer> options=new TreeMap<>();
     for(ItemStack match:ing.getItems())if(!match.isEmpty()&&ing.test(new ItemStack(match.getItem()))&&!excluded.contains(key(match.getItem())))options.merge(key(match.getItem()),Math.max(1,match.getCount()),Math::min);
     if(options.isEmpty()){valid=false;break;}ingredients.add(options);
    }
    if(valid && !ingredients.isEmpty()){long heat=recipe instanceof AbstractCookingRecipe cooking?Math.max(1,(long)cooking.getCookingTime()*1000/1600):0;
     routes.merge(key(out.getItem()),1,Integer::sum);edges.add(new Edge(holder.id().toString(),heat,key(out.getItem()),out.getCount(),ingredients));recipeOutputs.add(key(out.getItem()));}
    else diagnostics.add("配方需要适配器 "+holder.id());
   }catch(RuntimeException ex){diagnostics.add("配方无法导出 "+holder.id());}
  }
  for(Item item:BuiltInRegistries.ITEM){String id=key(item);
   if(!excluded.contains(id) && !forceBlack.contains(id) && ((natural.contains(id)&&!recipeOutputs.contains(id))||forceMarket.contains(id)||fixed.containsKey(id))){
    long base=fixed.getOrDefault(id,rootCost(item,id));costs.put(id,base);origins.put(id,fixed.containsKey(id)?"基础资源锚定":natural.contains(id)?"自然资源 / 战利品":"数据包指定");
   }
  }
  // Monotonic relaxation handles alternative ingredients and reversible compression without recursion/depth guesses.
  for(int stage=0;stage<2;stage++){
 if(stage==1)for(String id:natural){if(!costs.containsKey(id)&&!forceBlack.contains(id)&&!excluded.contains(id)){ResourceLocation loc=ResourceLocation.tryParse(id);if(loc!=null && BuiltInRegistries.ITEM.containsKey(loc)){costs.put(id,rootCost(BuiltInRegistries.ITEM.get(loc),id));origins.put(id,"自然来源基础资源估值");}}}
  // Only reconsider recipes whose inputs changed, including tag alternatives.
  Map<String,List<Integer>> uses=new HashMap<>();
  ArrayDeque<Integer> queue=new ArrayDeque<>();BitSet queued=new BitSet();
  for(int i=0;i<edges.size();i++){
   queue.add(i);queued.set(i);
   for(var slot:edges.get(i).ingredients)for(String id:slot.keySet())uses.computeIfAbsent(id,k->new ArrayList<>()).add(i);
  }
  long budget=512L*edges.size();
  while(!queue.isEmpty()&&budget-->0){
   int index=queue.remove();queued.clear(index);Edge e=edges.get(index);
   if(excluded.contains(e.result)||forceBlack.contains(e.result)||e.count<=0)continue;
   long sum=e.heat;
   for(var slot:e.ingredients){long cost=least(slot);if(cost>Money.MAX-sum){sum=-1;break;}sum+=cost;}
   if(sum<0)continue;
   long unit=(sum+e.count-1)/e.count;
   if(unit<=0||unit>Money.MAX/8192||unit>=costs.getOrDefault(e.result,Long.MAX_VALUE))continue;
   costs.put(e.result,unit);chosen.put(e.result,e);origins.put(e.result,"配方成本 / 每件产出");
   for(int next:uses.getOrDefault(e.result,List.of()))if(!queued.get(next)){queued.set(next);queue.add(next);}
  }
  if(!queue.isEmpty())diagnostics.add("复杂循环触发计算上限，部分估值未收敛");
  }
  for(Item item:BuiltInRegistries.ITEM){String id=key(item);if(excluded.contains(id))continue;
   boolean black=forceBlack.contains(id)||!costs.containsKey(id);
   long base=black?0:costs.get(id);
   entries.put(id,new Entry(id,item,base,black?0:Math.max(base,Math.min(Money.MAX/4096,base*3/2)),black,black?"特殊渠道（未检测到正常来源）":origins.getOrDefault(id,"配方估值")));
  }
  GlobalStore.LOGGER.info("Catalog: {} market, {} black, {} adapter warnings",entries.values().stream().filter(e->!e.black).count(),entries.values().stream().filter(Entry::black).count(),diagnostics.size());
 }
 private void anchor(String id,long n){fixed.put("minecraft:"+id,n);}
 private long rootCost(Item item,String id){
  String p=id.substring(id.indexOf(':')+1);
  if(p.endsWith("_log")||p.endsWith("_stem")||p.endsWith("_wood"))return 2000;
  if(p.contains("ore"))return 10000;
  if(p.contains("stone")||p.contains("dirt")||p.contains("sand")||p.contains("gravel")||p.equals("netherrack"))return 250;
  if(item instanceof BlockItem)return 1000;
  return switch(new ItemStack(item).getRarity()){case COMMON->2000;case UNCOMMON->10000;case RARE->50000;case EPIC->200000;};
 }
 private void scanNatural(JsonElement element,boolean loot){
  if(element.isJsonArray()){for(JsonElement child:element.getAsJsonArray())scanNatural(child,loot);return;}
  if(!element.isJsonObject())return;JsonObject o=element.getAsJsonObject();
  if(loot && o.has("type") && o.has("name") && o.get("name").isJsonPrimitive()){
   String type=o.get("type").getAsString(),name=o.get("name").getAsString();
   if(type.equals("minecraft:item"))natural.add(name);
   if(type.equals("minecraft:tag")){ResourceLocation tag=ResourceLocation.tryParse(name);if(tag!=null)for(Item item:BuiltInRegistries.ITEM)if(item.builtInRegistryHolder().is(TagKey.create(Registries.ITEM,tag)))natural.add(key(item));}
  }
  if(!loot && o.has("Name") && o.get("Name").isJsonPrimitive())natural.add(o.get("Name").getAsString());
  for(var child:o.entrySet())scanNatural(child.getValue(),loot);
 }
 private void loadPolicy(MinecraftServer server){
  try {var resource=server.getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("globalstore","economy_policy.json"));
   if(resource.isEmpty())return;try(Reader reader=resource.get().openAsReader()){JsonObject o=JsonParser.parseReader(reader).getAsJsonObject();
    for(String key:List.of("market","black","exclude"))if(o.has(key))for(JsonElement e:o.getAsJsonArray(key)){(key.equals("market")?forceMarket:key.equals("black")?forceBlack:excluded).add(e.getAsString());}
    if(o.has("baseMilliCC"))for(var e:o.getAsJsonObject("baseMilliCC").entrySet())fixed.put(e.getKey(),Math.max(1,Math.min(Money.MAX/8192,Money.checked(e.getValue().getAsLong()))));
   }
  }catch(Exception ex){throw new IllegalStateException("Invalid GlobalStore economy_policy.json",ex);}
 }

 private long least(Map<String,Integer> slot){long best=Long.MAX_VALUE;
  for(var option:slot.entrySet()){Long price=costs.get(option.getKey());if(price!=null&&price<=Money.MAX/option.getValue())best=Math.min(best,price*option.getValue());}return best;}
 public List<String> explain(String id){
  List<String> lines=new ArrayList<>();lines.add("候选配方 "+routes.getOrDefault(id,0)+" 条 · 估价单位 CC");
  ArrayDeque<String> todo=new ArrayDeque<>();Set<String> seen=new HashSet<>();todo.add(id);
  while(!todo.isEmpty()&&lines.size()<24){String key=todo.remove();if(!seen.add(key))continue;
   Edge e=chosen.get(key);String name=key+"  "+MarketBill.show(costs.get(key));
   if(e==null){lines.add(name+"  "+origins.get(key));continue;}
   lines.add(name+"  ← "+e.recipe+"  产出 ×"+e.count+(e.heat>0?"  热耗 "+MarketBill.show(e.heat):""));
   Map<String,Long> parts=new LinkedHashMap<>();
   for(var slot:e.ingredients){long best=least(slot);for(var o:slot.entrySet()){Long cost=costs.get(o.getKey());if(cost!=null&&cost<=Money.MAX/o.getValue()&&cost*o.getValue()==best){parts.merge(o.getKey(),(long)o.getValue(),Long::sum);break;}}}
   for(var part:parts.entrySet()){if(lines.size()>=24)break;lines.add("  + "+part.getKey()+" ×"+part.getValue());todo.add(part.getKey());}
  }if(!todo.isEmpty())lines.add("明细仅显示前24行");return lines;
 }
}
