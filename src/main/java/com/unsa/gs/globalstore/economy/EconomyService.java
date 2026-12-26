package com.unsa.gs.globalstore.economy;
import com.unsa.gs.globalstore.GlobalStore;
import com.unsa.gs.globalstore.capability.AccountCapability;
import com.unsa.gs.globalstore.config.ModConfigs;
import com.unsa.gs.globalstore.core.coin.CoinItem;
import com.unsa.gs.globalstore.economy.EconomyData.*;
import com.unsa.gs.globalstore.network.*;
import com.unsa.gs.globalstore.network.MarketView.Row;
import com.unsa.gs.globalstore.network.MarketView.View;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
public final class EconomyService {
 public static final int PAGE_SIZE=8;
 public static final String[] TABS={"market","black","recycle","bank","lottery","stock"};
 private EconomyService(){}
 public static long now(){return System.currentTimeMillis();}
 public static Account account(EconomyData d,ServerPlayer p){
  Account a=d.model.accounts.computeIfAbsent(p.getUUID().toString(),k->new Account());
  if(!a.migrated){a.balance=Money.add(a.balance,p.getData(AccountCapability.PLAYER_ACCOUNT.get()).getBalance());a.migrated=true;d.setDirty();}
  return a;
 }
 public static void initialize(MinecraftServer server,boolean reload){
  EconomyData d=EconomyData.get(server);Catalog fresh=Catalog.build(server);d.catalog=fresh;
  for(Catalog.Entry e:fresh.entries.values())if(!e.black()){Market m=d.model.market.computeIfAbsent(e.id(),k->new Market());m.ask=Math.max(e.base(),Math.min(e.max(),m.ask==0?e.base():m.ask));if(m.previous==0)m.previous=m.ask;m.stock=Math.max(0,m.stock);}
  for(String[] seed:new String[][]{{"MSFT","微软"},{"AAPL","苹果"},{"NVDA","英伟达"},{"UNSA","UNSA 工作室"}})d.model.companies.computeIfAbsent(seed[0],k->{Company c=new Company();c.symbol=k;c.name=seed[1];return c;});
  daily(d);d.model.revision++;d.setDirty();
  if(reload)for(ServerPlayer p:server.getPlayerList().getPlayers())if(d.sessions.containsKey(p.getUUID()))send(p,d,"数据包已重载，商品分类与估价已更新",true);
 }
 private static void daily(EconomyData d){
  long today=Math.floorDiv(now(),86_400_000L);if(d.model.day==today)return;
  d.model.day=today;d.model.specials.clear();
  for(Market m:d.model.market.values()){m.dailyVolume=0;if(m.stock<64)m.stock=4096;}
  var rng=ThreadLocalRandom.current();
  if(rng.nextInt(100)<ModConfigs.SPECIAL_CHANCE.get()){
   List<Catalog.Entry> list=new ArrayList<>(d.catalog.entries.values().stream().filter(e->!e.black() && e.base()>=25000).sorted(Comparator.comparingLong(Catalog.Entry::base).reversed()).toList());
   if(!list.isEmpty()){list=new ArrayList<>(list.subList(0,Math.min(list.size(),Math.max(10,list.size()/3))));Collections.shuffle(list);int n=Math.min(list.size(),5+rng.nextInt(6));
    for(int i=0;i<n;i++){Catalog.Entry e=list.get(i);Special s=new Special();s.item=e.id();s.id=today+":"+i;s.price=Math.max(1,Money.cost(d.model.market.get(e.id()).ask,1)*rng.nextInt(20,40)/100);s.remaining=1;d.model.specials.add(s);}
   }
  }
  if(d.model.lastInterestDay>=0 && today>d.model.lastInterestDay){int bp=ModConfigs.INTEREST_BP.get();for(Account a:d.model.accounts.values())if(a.debt==0){long interest=(a.balance/10000)*bp+(a.balance%10000)*bp/10000;a.balance+=Math.min(Money.MAX-a.balance,interest);}}
  d.model.lastInterestDay=today;d.model.revision++;d.setDirty();
 }
 public static void tick(MinecraftServer server){
  EconomyData d=EconomyData.get(server);if(d.catalog==null)return;long now=now();if(now-d.lastTick<1000)return;d.lastTick=now;daily(d);
  if(now-d.lastStockTick>=30_000){d.lastStockTick=now;for(Company c:d.model.companies.values()){c.previous=c.price;long change=Math.max(1,c.price/100);c.price=Math.max(1,Math.min(1_000_000_000L,c.price+ThreadLocalRandom.current().nextLong(-change,change+1)));}d.model.revision++;d.setDirty();}
  d.sessions.entrySet().removeIf(e->now-e.getValue().touched>300_000);
  for(ServerPlayer p:server.getPlayerList().getPlayers())if(d.sessions.containsKey(p.getUUID()))send(p,d,"",true);
 }
 public static void handle(ServerPlayer p,GuiActionPacket q){
  EconomyData d=EconomyData.get(p.server);if(d.catalog==null)return;
  long time=now();Session s=d.sessions.get(p.getUUID());
  if(q.action().equals("open")){if(s!=null && time-s.lastQuery<500)return;s=new Session();d.sessions.put(p.getUUID(),s);s.lastQuery=time;s.touched=time;account(d,p);send(p,d,"",true);return;}
  if(s==null || !s.token.equals(q.token()) || time-s.touched>300_000)return;
  if(q.sequence()<=s.sequence)return; s.sequence=q.sequence(); s.touched=time;
  if(q.action().equals("close")){d.sessions.remove(p.getUUID());return;}
  if(q.action().equals("query")){if(time-s.lastQuery<100)return;s.lastQuery=time;if(!Arrays.asList(TABS).contains(q.target()))return;s.tab=q.target();s.page=(int)Math.max(0,Math.min(1_000_000,q.value()));s.search=q.extra().strip().toLowerCase(Locale.ROOT);send(p,d,"",true);return;}
  if(time-s.lastRequest<150){send(p,d,"操作太快，请稍候",false);return;}s.lastRequest=time;
  Account a=account(d,p);
  try{
   if(p.isSpectator() || !p.isAlive() || p.containerMenu!=p.inventoryMenu)throw new IllegalArgumentException("请先关闭其他容器并保持正常游戏状态");
   String result=switch(q.action()){
    case "buy" -> market(p,d,a,q.target(),quantity(q.value()),true,false);
    case "sell" -> market(p,d,a,q.target(),quantity(q.value()),false,false);
    case "recycle" -> market(p,d,a,q.target(),quantity(q.value()),false,true);
    case "black_buy" -> black(p,d,a,q.target(),quantity(q.value()));
    case "special_buy" -> special(p,d,a,q.target());
    case "mint" -> mint(p,d,a,q.target(),quantity(q.value()));
    case "credit" -> credit(a,quantity(q.value()));
    case "certify" -> certify(a);
    case "lottery" -> lottery(a,time);
    case "stock_buy" -> stock(d,a,q.target(),quantity(q.value()),true);
    case "stock_sell" -> stock(d,a,q.target(),quantity(q.value()),false);
    case "company" -> company(p,d,a,q.target(),q.extra(),q.value());
    default -> throw new IllegalArgumentException("不支持的操作");
   };d.model.revision++;d.setDirty();send(p,d,result,true);
  }catch(IllegalArgumentException|ArithmeticException ex){send(p,d,ex.getMessage()==null?"操作金额超出范围，未执行":ex.getMessage(),false);}
  catch(RuntimeException ex){GlobalStore.LOGGER.error("Economy action failed for {}: {}",p.getUUID(),q.action(),ex);send(p,d,"服务端拒绝操作，请联系管理员检查日志",false);}
 }
 private static int quantity(long n){if(n<1 || n>4096)throw new IllegalArgumentException("数量必须在1～4096之间");return (int)n;}
 private static Catalog.Entry entry(EconomyData d,String id){Catalog.Entry e=d.catalog.entries.get(id);if(e==null)throw new IllegalArgumentException("物品不存在或不参与交易");return e;}
 private static void eligible(Account a){if(a.credit<30)throw new IllegalArgumentException("信用分低于30，请先在银行恢复信用");if(a.debt>0)throw new IllegalArgumentException("请先存入硬币结清罚款欠额："+a.debt+" CC");}
 private static void funds(Account a,long n){Money.checked(n);if(n>a.balance)throw new IllegalArgumentException("余额不足，需要 "+n+" CC");}
 private static String market(ServerPlayer p,EconomyData d,Account a,String id,int n,boolean buy,boolean recycle){
  eligible(a);Catalog.Entry e=entry(d,id);if(e.black())throw new IllegalArgumentException("该物品属于黑市特殊渠道");Market m=d.model.market.get(id);
  long unit=buy?m.ask:Math.max(1,e.base()* (recycle?45:60)/100);
  long total=buy?Money.cost(unit,n):Money.proceeds(unit,n);if(total==0)throw new IllegalArgumentException("本次数量价值不足1 CC，请增加数量；未消耗物品");
  InventoryTrade plan=new InventoryTrade(p);
  if(buy){if(n>m.stock)throw new IllegalArgumentException("市场库存不足");funds(a,total);plan.give(new ItemStack(e.item()),n);}else {Money.add(a.balance,total);if(m.stock>Money.MAX-n)throw new IllegalArgumentException("市场库存已满");plan.remove(new ItemStack(e.item()),n);}
  checkFlow(d,a,id,n,buy,total);
  plan.commit();a.balance=buy?a.balance-total:a.balance+total;m.stock+=buy?-n:n;
  recordFlow(a,id,n,buy);m.dailyVolume+=n;m.netVolume+=buy?n:-n;
  int threshold=ModConfigs.BULK.get();if(Math.abs(m.netVolume)>=threshold){m.previous=m.ask;long step=Math.max(1,e.base()/100);m.ask=Math.max(e.base(),Math.min(e.max(),m.ask+(m.netVolume>0?step:-step)));m.netVolume%=threshold;}
  return (buy?"买入":recycle?"回收":"卖出")+"成功："+n+" 件，"+total+" CC";
 }
 private static void checkFlow(EconomyData d,Account a,String id,int n,boolean buy,long value){
  Flow f=a.flow.computeIfAbsent(id,k->new Flow());long time=now();if(f.start==0)f.start=time;long bulk=ModConfigs.BULK.get();
  if(f.restrictionUntil>time){
   if(n>=bulk && f.lastBulk>0 && time-f.lastBulk<Money.cooldown(f.strikes)){violation(d,a,f,value,"大额交易间隔未到");}
   long used=time-f.start<300_000?f.restrictedUnits:0;if(n<bulk && used+n>=bulk && f.lastBulk>0 && time-f.lastBulk<Money.cooldown(f.strikes))violation(d,a,f,value,"拆单达到受限大额额度，间隔未到");
  }
  long net=time-f.start<300_000?f.net:0;long projected=net+(buy?n:-n);
  if(Math.abs(projected)>=(long)ModConfigs.MANIPULATION.get()*bulk && Math.abs(projected)>Math.abs(net))violation(d,a,f,value,"五分钟单边交易冲击超过阈值");
 }
 private static void violation(EconomyData d,Account a,Flow f,long value,String reason){
  f.strikes=Math.min(289,f.strikes+1);long delay=Money.cooldown(f.strikes);f.restrictionUntil=now()+Math.max(delay,3_600_000L);f.lastBulk=now();
  long fine=Math.max(1,Math.min(1_000_000L,value/10+f.strikes*100L));long paid=Math.min(a.balance,fine);long debt=Money.add(a.debt,fine-paid);a.balance-=paid;a.debt=debt;a.credit=Math.max(0,a.credit-Math.min(30,3+f.strikes*2));d.setDirty();d.model.revision++;
  throw new IllegalArgumentException(reason+"；罚款 "+fine+" CC，大额间隔 "+(delay/60000)+" 分钟。交易未成交。");
 }
 private static void recordFlow(Account a,String id,int n,boolean buy){Flow f=a.flow.computeIfAbsent(id,k->new Flow());long time=now();if(time-f.start>=300_000){f.start=time;f.net=0;f.gross=0;f.restrictedUnits=0;}f.net+=buy?n:-n;f.gross+=n;if(f.restrictionUntil>time){f.restrictedUnits+=n;if(f.restrictedUnits>=ModConfigs.BULK.get()){f.lastBulk=time;f.restrictedUnits=0;}}}
 private static long blackPrice(EconomyData d,String id){return d.model.blackPrices.computeIfAbsent(id,k->{d.setDirty();double v=Math.pow(ThreadLocalRandom.current().nextDouble(),0.35);return Math.max(1L,(long)(v*100_000_000L));});}
 private static String black(ServerPlayer p,EconomyData d,Account a,String id,int n){
  eligible(a);Catalog.Entry e=entry(d,id);if(!e.black())throw new IllegalArgumentException("请在市场购买该物品");int bought=a.blackBought.getOrDefault(id,0);if(n>10-bought)throw new IllegalArgumentException("该物品每位玩家累计限购10件，重启和每日刷新不重置");long cost=Money.multiply(blackPrice(d,id),n);funds(a,cost);InventoryTrade plan=new InventoryTrade(p);plan.give(new ItemStack(e.item()),n);plan.commit();a.balance-=cost;a.blackBought.put(id,bought+n);return "黑市购买成功："+n+" 件，"+cost+" CC";
 }
 private static String special(ServerPlayer p,EconomyData d,Account a,String offer){
  eligible(a);Special s=d.model.specials.stream().filter(x->x.id.equals(offer)).findFirst().orElseThrow(()->new IllegalArgumentException("特价已过期"));if(s.remaining<1)throw new IllegalArgumentException("晚了一步，已被其他玩家抢购");Catalog.Entry e=entry(d,s.item);funds(a,s.price);InventoryTrade plan=new InventoryTrade(p);plan.give(new ItemStack(e.item()),1);plan.commit();a.balance-=s.price;s.remaining--;return "抢购成功："+s.price+" CC，全服库存已扣减";
 }
 public static String deposit(ServerPlayer p,ItemStack stack){
  EconomyData d=EconomyData.get(p.server);Account a=account(d,p);if(!(stack.getItem() instanceof CoinItem coin)||stack.isEmpty())throw new IllegalArgumentException("不是硬币");long amount=Money.multiply(coin.getCoinValue(),stack.getCount());long debtPayment=Math.min(a.debt,amount);long next=Money.add(a.balance,amount-debtPayment);stack.setCount(0);a.debt-=debtPayment;a.balance=next;d.setDirty();d.model.revision++;if(d.sessions.containsKey(p.getUUID()))send(p,d,"硬币存入成功："+amount+" CC",true);return "已存入 "+amount+" CC"+(debtPayment>0?"，其中结清罚款 "+debtPayment+" CC":"");
 }
 private static String mint(ServerPlayer p,EconomyData d,Account a,String id,int n){
  if(a.debt>0)throw new IllegalArgumentException("请先结清罚款");ResourceLocation key=ResourceLocation.tryParse(id);Item item=key==null?Items.AIR:BuiltInRegistries.ITEM.get(key);if(!(item instanceof CoinItem coin))throw new IllegalArgumentException("请选择有效面值");long cost=Money.multiply(coin.getCoinValue(),n);funds(a,cost);InventoryTrade plan=new InventoryTrade(p);plan.give(new ItemStack(item),n);plan.commit();a.balance-=cost;return "已铸造 "+n+" 枚，面值 "+coin.getCoinValue()+" CC，共 "+cost+" CC";
 }
 private static String credit(Account a,int requested){int n=Math.min(requested,100-a.credit);if(n==0)throw new IllegalArgumentException("信用分已满，不扣费");long cost=Money.multiply(n,1000);funds(a,cost);a.balance-=cost;a.credit+=n;return "信用恢复 "+n+" 点，花费 "+cost+" CC";}
 private static String certify(Account a){if(a.certified)throw new IllegalArgumentException("已认证，不重复收费");eligible(a);if(a.credit<90)throw new IllegalArgumentException("认证需要信用分90以上");funds(a,10000);a.balance-=10000;a.certified=true;return "合格证明已签发，现在可以创建公司";}
 private static String lottery(Account a,long time){eligible(a);if(time-a.lastLottery<1800)throw new IllegalArgumentException("正在开奖，请稍候");funds(a,10);long net=Money.lotteryNet(ThreadLocalRandom.current().nextInt(100),10,a.pity);long balance=net>=0?Money.add(a.balance,net):Money.subtract(a.balance,-net);a.balance=balance;a.pity=net>0?0:Math.min(9,a.pity+1);a.lastLottery=time;a.lastNet=net;return "开奖："+(net>0?"净赚 +":net<0?"净亏 ":"收支持平 ")+net+" CC";}
 private static String stock(EconomyData d,Account a,String symbol,int n,boolean buy){eligible(a);Company c=d.model.companies.get(symbol);if(c==null)throw new IllegalArgumentException("请选择有效公司，不是市场物品");long owned=a.holdings.getOrDefault(symbol,0L);
  if(buy){if(n>c.available)throw new IllegalArgumentException("可购股数不足");long cost=Money.multiply(c.price,n);funds(a,cost);a.balance-=cost;c.available-=n;a.holdings.put(symbol,owned+n);return "已买入 "+symbol+" ×"+n+"，成交 "+cost+" CC";}
  if(n>owned)throw new IllegalArgumentException("持股不足");long revenue=Money.multiply(Math.max(1,c.price*95/100),n);long balance=Money.add(a.balance,revenue);a.balance=balance;c.available+=n;if(owned==n)a.holdings.remove(symbol);else a.holdings.put(symbol,owned-n);return "已卖出 "+symbol+" ×"+n+"，到账 "+revenue+" CC（含5%交易价差）";
 }
 private static String company(ServerPlayer p,EconomyData d,Account a,String symbol,String name,long initial){eligible(a);if(!a.certified)throw new IllegalArgumentException("请先申请合格证明");if(!a.company.isEmpty())throw new IllegalArgumentException("每位玩家最多创建一家公司");symbol=symbol.toUpperCase(Locale.ROOT);if(!symbol.matches("[A-Z][A-Z0-9]{1,7}") || name.isBlank() || name.length()>24 || name.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("代码为2～8位英数，名称1～24字");if(d.model.companies.containsKey(symbol))throw new IllegalArgumentException("公司代码已存在");if(initial<1 || initial>1_000_000)throw new IllegalArgumentException("发行价范围1～1000000 CC");long capital=Money.multiply(initial,10000);funds(a,capital);Company c=new Company();c.symbol=symbol;c.name=name.strip();c.owner=p.getUUID().toString();c.price=initial;c.previous=initial;c.total=10000;c.available=0;a.balance-=capital;a.company=symbol;a.holdings.put(symbol,10000L);d.model.companies.put(symbol,c);return "公司已创建，发行10000股由你持有，实缴资本 "+capital+" CC";}
 private static Row row(Catalog.Entry e,EconomyData d,Account a){Row r=new Row();r.id=e.id();r.item=e.id();r.name=new ItemStack(e.item()).getHoverName().getString();r.kind=e.black()?"black":"market";r.source=e.source();r.min=e.base();r.max=e.max();
  if(e.black()){r.ask=blackPrice(d,e.id())*1000;r.stock=-1;r.owned=a.blackBought.getOrDefault(e.id(),0);r.remaining=(int)(10-r.owned);}else {Market m=d.model.market.get(e.id());r.ask=m.ask;r.bid=Math.max(1,e.base()*60/100);r.stock=m.stock;r.previous=m.previous;Flow f=a.flow.get(e.id());if(f!=null && f.restrictionUntil>now())r.cooldown=Math.max(0,Money.cooldown(f.strikes)-(now()-f.lastBulk));}return r;}
 public static void send(ServerPlayer p,EconomyData d,String message,boolean success){
  Session s=d.sessions.get(p.getUUID());if(s==null)return;Account a=account(d,p);View v=new View();v.token=s.token;v.tab=s.tab;v.search=s.search;v.sequence=s.sequence;v.balance=a.balance;v.debt=a.debt;v.credit=a.credit;v.pity=a.pity;v.certified=a.certified;v.company=a.company;v.lastNet=a.lastNet;v.revision=d.model.revision;v.message=message;v.success=success;
  List<Row> all=new ArrayList<>();
  if(s.tab.equals("market")||s.tab.equals("recycle")||s.tab.equals("black")){
   if(s.tab.equals("black"))for(Special offer:d.model.specials){Catalog.Entry e=d.catalog.entries.get(offer.item);if(e==null)continue;Row r=row(e,d,a);r.id=offer.id;r.kind="special";r.ask=offer.price*1000;r.remaining=offer.remaining;r.stock=offer.remaining;r.source="每日特价 · 全服共享一件 · 固定成交价";all.add(r);}
   for(Catalog.Entry e:d.catalog.entries.values())if(e.black()==s.tab.equals("black"))all.add(row(e,d,a));
  }else if(s.tab.equals("bank")){for(Item item:BuiltInRegistries.ITEM)if(item instanceof CoinItem coin){Row r=new Row();r.id=Catalog.key(item);r.item=r.id;r.kind="coin";r.name=new ItemStack(item).getHoverName().getString();r.ask=coin.getCoinValue()*1000;r.source="选择面值与枚数 · 余额铸币 · 存款仅潜行右键硬币";all.add(r);}}
  else if(s.tab.equals("stock")){for(Company c:d.model.companies.values()){Row r=new Row();r.id=c.symbol;r.kind="stock";r.name=c.name;r.ask=c.price*1000;r.bid=Math.max(1,c.price*95/100)*1000;r.previous=c.previous*1000;r.stock=c.available;r.owned=a.holdings.getOrDefault(c.symbol,0L);r.source="游戏内模拟行情 · 非真实证券价格 · 买卖不即时推动行情";all.add(r);}}
  if(!s.search.isBlank())all.removeIf(r->!(r.name+" "+r.id+" "+r.item).toLowerCase(Locale.ROOT).contains(s.search));
  v.total=all.size();v.pages=Math.max(1,(v.total+PAGE_SIZE-1)/PAGE_SIZE);s.page=Math.min(s.page,v.pages-1);v.page=s.page;int from=s.page*PAGE_SIZE;v.rows=new ArrayList<>(all.subList(from,Math.min(from+PAGE_SIZE,all.size())));
  PacketDistributor.sendToPlayer(p,new GuiResultPacket(EconomyData.JSON.toJson(v)));
 }
}
