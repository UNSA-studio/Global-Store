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
 public record Entry(String id,Item item,long base,long max,boolean black,String source,ItemStack prototype) {
  public ItemStack stack(){return prototype.copy();}
 }
 private final Map<String,ItemStack> prototypes=new TreeMap<>();
 private final Map<String,List<String>> recipeWarnings=new HashMap<>();
 private net.minecraft.core.HolderLookup.Provider registries;
 private final Map<Item,List<String>> variants=new IdentityHashMap<>();
 private final Map<String,List<RecipeCosts.Route>> candidates=new HashMap<>();
 private final Map<String,String> encoded=new HashMap<>();
 public String encoded(String id){return encoded.getOrDefault(id,"");}
 private static String baseId(String id){int i=id.indexOf('#');return i<0?id:id.substring(0,i);}
 private static boolean has(Set<String> policy,String id){return policy.contains(id)||policy.contains(baseId(id));}
 private boolean blocked(String id){return has(excluded,id)||has(forceBlack,id);}
 String identity(ItemStack stack){
  if(stack.isEmpty())throw new IllegalArgumentException("空物品");
  String id=StackIdentity.key(stack,registries);
  if(id.length()>256)throw new IllegalArgumentException("商品标识过长");
  return id;
 }
 private String remember(ItemStack stack){
  String id=identity(stack);ItemStack old=prototypes.get(id);
  if(old!=null){
   if(!ItemStack.isSameItemSameComponents(old,stack))throw new IllegalArgumentException("物品原型冲突");
   return id;
  }
  if(id.contains("#")){
   String data=StackIdentity.save(stack,registries);
   if(data.length()>4096||!ItemStack.isSameItemSameComponents(stack,StackIdentity.parse(data,registries)))
    throw new IllegalArgumentException("组件无法完整往返或超过显示上限");
   encoded.put(id,data);
  }
  prototypes.put(id,stack.copyWithCount(1));variants.computeIfAbsent(stack.getItem(),x->new ArrayList<>()).add(id);
  return id;
 }
 String output(ItemStack stack){String id=remember(stack);recipeOutputs.add(id);return id;}
 Map<String,Integer> choices(Ingredient ingredient,int units){
  Map<String,Integer> choices=new TreeMap<>();Set<Item> visited=Collections.newSetFromMap(new IdentityHashMap<>());
  for(ItemStack option:ingredient.getItems()){
   if(option.isEmpty()||!visited.add(option.getItem()))continue;
   for(String id:variants.getOrDefault(option.getItem(),List.of())){
    if(!blocked(id)&&ingredient.test(prototypes.get(id)))choices.put(id,units);
   }
  }
  return choices;
 }
 void warning(String key,String reason){
  if(reason.length()>360)reason=reason.substring(0,360);
  diagnostics.add(reason);if(!key.isEmpty())recipeWarnings.computeIfAbsent(key,k->new ArrayList<>()).add(reason);
 }
 void route(RecipeCosts.Route route){
  if(blocked(route.result()))return;
  for(var slot:route.ingredients())if(slot.keySet().stream().allMatch(this::blocked))throw new IllegalArgumentException("所有原料候选被策略排除");
  edges.add(route);candidates.computeIfAbsent(route.result(),k->new ArrayList<>()).add(route);
 }
 public final Map<String,Entry> entries=new TreeMap<>();
 public final List<String> diagnostics=new ArrayList<>();
 private final Map<String,Long> costs=new HashMap<>();
 private final Map<String,String> origins=new HashMap<>();
 private final Set<String> natural=new HashSet<>(), forceMarket=new HashSet<>(), forceBlack=new HashSet<>(), excluded=new HashSet<>();
 private final Map<String,RecipeCosts.Route> chosen=new HashMap<>();

 private final List<RecipeCosts.Route> edges=new ArrayList<>();
 private final Set<String> recipeOutputs=new HashSet<>();
 private final Map<String,Long> fixed=new HashMap<>();
 public static String key(Item item){return BuiltInRegistries.ITEM.getKey(item).toString();}
 public static Catalog build(MinecraftServer server){Catalog c=new Catalog();c.initialize(server);return c;}
 private void initialize(MinecraftServer server) {
  registries=server.registryAccess();
  for(Item item:BuiltInRegistries.ITEM)if(item!=Items.AIR)remember(new ItemStack(item));
  Collections.addAll(forceBlack,"minecraft:bedrock","minecraft:barrier","minecraft:command_block","minecraft:chain_command_block","minecraft:repeating_command_block","minecraft:structure_block","minecraft:structure_void","minecraft:jigsaw","minecraft:light","minecraft:knowledge_book","minecraft:debug_stick","minecraft:end_portal_frame","minecraft:elytra","minecraft:golden_apple","minecraft:enchanted_golden_apple","minecraft:reinforced_deepslate","minecraft:spawner","minecraft:budding_amethyst");
  excluded.add("minecraft:air");
  // Primary resources have explicit anchors, with data-pack policy overrides.
  anchor("diamond",50000);anchor("emerald",5000);anchor("iron_ingot",4000);anchor("gold_ingot",10000);anchor("copper_ingot",1000);
  anchor("coal",1000);anchor("redstone",1000);anchor("lapis_lazuli",1000);anchor("quartz",2000);anchor("netherite_scrap",200000);anchor("ancient_debris",200000);
  anchor("raw_iron",3500);anchor("raw_gold",9000);anchor("raw_copper",900);anchor("amethyst_shard",1000);
  anchor("nether_star",500000);anchor("ender_pearl",5000);anchor("blaze_rod",10000);anchor("ghast_tear",30000);anchor("shulker_shell",50000);
  anchor("totem_of_undying",100000);anchor("heart_of_the_sea",100000);anchor("trident",100000);anchor("dragon_egg",1000000);
  // Price per bucket, not per mB. World policies override these anchors.
  fixed.put("fluid:minecraft:water",250L);fixed.put("fluid:minecraft:lava",1000L);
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
  new MachineRecipeIndex(server,this).collect();
  fixed.forEach((id,n)->{if(!blocked(id)){
   costs.put(id,n);origins.put(id,RecipeCosts.bulk(id)?"每 1000 单位锚定":"基础资源锚定");
  }});
  for(var entry:prototypes.entrySet()){
   String id=entry.getKey();if(blocked(id)||fixed.containsKey(id))continue;
   if(forceMarket.contains(id)||natural.contains(id)&&!recipeOutputs.contains(id)){
    costs.put(id,rootCost(entry.getValue().getItem(),id));origins.put(id,forceMarket.contains(id)?"数据包指定":"自然资源 / 战利品");
   }
  }
  for(int stage=0;stage<2;stage++){
   if(stage==1)for(String id:natural)if(prototypes.containsKey(id)&&!costs.containsKey(id)&&!blocked(id)){
    costs.put(id,rootCost(prototypes.get(id).getItem(),id));origins.put(id,"自然来源参考值（配方尚未解析）");
   }
   if(!RecipeCosts.solve(edges,costs,chosen,fixed.keySet()))warning("","复杂循环触发计算上限，部分估值未收敛");
  }
  chosen.forEach((id,r)->origins.put(id,r.machine()+" · 配方成本"));
  for(var r:edges)if(!costs.containsKey(r.result())){
   for(var slot:r.ingredients())if(RecipeCosts.cheapest(slot,costs)==null){
    warning(r.result(),r.machine()+" / "+r.recipe()+" 缺少成本："+String.join(" 或 ",slot.keySet().stream().limit(3).toList()));break;
   }
  }
  for(var known:prototypes.entrySet()){String id=known.getKey();ItemStack prototype=known.getValue();Item item=prototype.getItem();if(has(excluded,id)||prototype.isEmpty())continue;
   // TaCZ registry placeholders are not actual guns/ammunition. Only list concrete prototypes.
   if(id.startsWith("tacz:")&&!id.contains("#")&&variants.getOrDefault(item,List.of()).size()>1&&!recipeOutputs.contains(id)&&!fixed.containsKey(id))continue;
   boolean black=has(forceBlack,id)||!costs.containsKey(id);
   long base=black?0:costs.get(id);
   String source=black?(recipeOutputs.contains(id)?"存在配方但成本未解析，请查看明细":"特殊渠道（未检测到正常来源）"):origins.getOrDefault(id,"配方估值");
   entries.put(id,new Entry(id,item,base,black?0:Math.max(base,Math.min(Money.MAX/4096,base*3/2)),black,source,prototype.copy()));
  }
  report(server);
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

 private String describe(String id){
  if(RecipeCosts.bulk(id))return id;
  var stack=prototypes.get(id);if(stack==null)return id;
  try{return stack.getHoverName().getString();}catch(RuntimeException ex){return baseId(id);}
 }
 private static String units(String id,long n){return " ×"+n+(id.startsWith("fluid:")?" mB":id.startsWith("chemical:")?" 单位":"");}
 public List<String> explain(String id){
  List<String> lines=new ArrayList<>();Set<String> seen=new HashSet<>();Deque<String> todo=new ArrayDeque<>();todo.add(id);
  var alternatives=candidates.getOrDefault(id,List.of());lines.add("候选配方 "+alternatives.size()+" 条 · 采用最低可解成本");
  while(!todo.isEmpty()&&lines.size()<24){
   String key=todo.remove();if(!seen.add(key))continue;
   Long cost=costs.get(key);var recipe=chosen.get(key);
   String price=cost==null?"未解析":MarketBill.show(cost)+" CC"+(RecipeCosts.bulk(key)?" / 1000":"");
   lines.add(describe(key)+"  "+price);
   if(recipe==null){lines.add(origins.getOrDefault(key,"无可用成本锚点"));
    lines.addAll(recipeWarnings.getOrDefault(key,List.of()).stream().limit(3).toList());continue;}
   lines.add(recipe.machine()+" · "+recipe.recipe());
   lines.add("产出"+units(key,recipe.count())+" · 概率 "+java.math.BigDecimal.valueOf(recipe.probability(),4).stripTrailingZeros().toPlainString()+"% · 加工 "+MarketBill.show(recipe.heat())+" CC");
   if(!recipe.note().isBlank())lines.add(recipe.note());
   Map<String,Long> parts=new LinkedHashMap<>();
   for(var slot:recipe.ingredients()){
    var option=RecipeCosts.cheapest(slot,costs);if(option!=null)parts.merge(option.getKey(),option.getValue().longValue(),Long::sum);
   }
   for(var part:parts.entrySet()){
    String name=part.getKey();long total=RecipeCosts.weighted(name,costs.get(name),part.getValue());
    lines.add("  + "+describe(name)+units(name,part.getValue())+" = "+MarketBill.show(Math.ceilDiv(total,1000L))+" CC");todo.add(name);
   }
  }
  if(lines.size()>24||!todo.isEmpty()){lines=new ArrayList<>(lines.subList(0,Math.min(23,lines.size())));lines.add("更多原料见服务端配方报告");}
  return lines;
 }
 private void report(MinecraftServer server){
  var path=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("globalstore-recipes.txt");
  try(var out=java.nio.file.Files.newBufferedWriter(path)){
   out.write("Global Store · 配方数 "+edges.size()+" · 诊断 "+diagnostics.size()+" · 金额单位 milliCC\n");
   for(String warning:diagnostics)out.write("! "+warning+"\n");
   for(var r:edges){
    out.write((chosen.get(r.result())==r?"* ":"  ")+r.machine()+" / "+r.recipe()+" -> "+r.result()+" x"+r.count()+" @ "+r.probability()+"ppm; unit="+RecipeCosts.unit(r,costs)+"; fee="+r.heat()+"; "+r.note()+"\n");
    for(var slot:r.ingredients()){
     var pick=RecipeCosts.cheapest(slot,costs);out.write("    "+(pick==null?"? "+slot.keySet().stream().limit(5).toList():pick.getKey()+units(pick.getKey(),pick.getValue()))+"\n");
    }
   }
  }catch(java.io.IOException ex){GlobalStore.LOGGER.warn("Could not write recipe report",ex);}
 }
}
