package com.unsa.gs.globalstore.economy;
import com.unsa.gs.globalstore.GlobalStore;
import com.unsa.gs.globalstore.network.QuotePackets;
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
 public static final String[] TABS={"market","black","recycle","bank","lottery","stock","settings"};
 private EconomyService(){}
 public static long now(){return System.currentTimeMillis();}
 public static Account account(EconomyData d,ServerPlayer p){
  Account a=d.model.accounts.computeIfAbsent(p.getUUID().toString(),k->new Account());
  if(!a.migrated){a.balance=Money.add(a.balance,p.getData(AccountCapability.PLAYER_ACCOUNT.get()).getBalance());a.migrated=true;d.setDirty();}
   if(StockMigration.release(d.model,a)>0)d.setDirty();return a;
 }
 public static void initialize(MinecraftServer server,boolean reload){
  EconomyData d=EconomyData.get(server);Catalog fresh=Catalog.build(server);d.catalog=fresh;
  for(Catalog.Entry e:fresh.entries.values())if(!e.black()){Market m=d.model.market.computeIfAbsent(e.id(),k->new Market());m.ask=Math.max(e.base(),Math.min(e.max(),m.ask==0?e.base():m.ask));if(m.previous==0)m.previous=m.ask;m.stock=Math.max(0,m.stock);}
  if(d.model.companies.values().stream().anyMatch(c->c.financeVersion==0)){try{var folder=server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data");java.nio.file.Files.createDirectories(folder);var backup=folder.resolve("globalstore-stock-before-operating-model.json");if(!java.nio.file.Files.exists(backup))java.nio.file.Files.writeString(backup,EconomyData.JSON.toJson(d.model),java.nio.file.StandardOpenOption.CREATE_NEW);}catch(java.io.IOException ex){throw new IllegalStateException("股票迁移备份失败，未执行合股",ex);}}
  StockEngine.initialize(d);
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
  AiTraders.tick(d,now);StockEngine.tick(d,now);
  d.sessions.entrySet().removeIf(e->now-e.getValue().touched>300_000);
  for(ServerPlayer p:server.getPlayerList().getPlayers())if(d.sessions.containsKey(p.getUUID()))send(p,d,"",true);
 }
 // A hover must not create accounts, open a trading session or assign a new black-market price.
 public static void quote(ServerPlayer p, QuotePackets.Request request) {
  if (!p.connection.hasChannel(QuotePackets.Reply.TYPE)) return;
  EconomyData data=EconomyData.get(p.server);
  long now=net.minecraft.Util.getMillis();
  Long last=data.quoteRequests.get(p.getUUID());
  if (last!=null && now-last<75) return;
  data.quoteRequests.put(p.getUUID(),now);
  ItemQuote quote=lookup(data,request.item());
  PacketDistributor.sendToPlayer(p,new QuotePackets.Reply(request.serial(),quote));
 }

 private static ItemQuote lookup(EconomyData data,String id) {
  if (data.catalog==null) return ItemQuote.status(ItemQuote.Kind.UNPRICED);
  Catalog.Entry entry=data.catalog.entries.get(id);
  if (entry==null) return ItemQuote.status(ItemQuote.Kind.UNLISTED);
  boolean black=ModConfigs.BLACK_ENABLED.get();
  if (entry.black()) {
   if (!black) return ItemQuote.status(ItemQuote.Kind.CLOSED);
   long price=data.model.blackPrices.getOrDefault(id,0L);
   return new ItemQuote(ItemQuote.Kind.BLACK,price*1000,0,0,0,0,0);
  }
  long special=0;
  if (black) for (Special offer:data.model.specials) {
   if (offer.remaining>0 && id.equals(offer.item)) {special=offer.price*1000;break;}
  }
  if (!ModConfigs.MARKET_ENABLED.get()) return new ItemQuote(ItemQuote.Kind.CLOSED,0,0,0,0,0,special);
  Market market=data.model.market.get(id);
  if (market==null || market.ask<=0 || entry.base()<=0) return ItemQuote.status(ItemQuote.Kind.UNPRICED);
  return new ItemQuote(ItemQuote.Kind.MARKET,market.ask,entry.base(),market.stock,
      ModConfigs.BUY_TAX.get(),ModConfigs.SELL_TAX.get(),special);
 }

 public static void handle(ServerPlayer p,GuiActionPacket q){
  EconomyData d=EconomyData.get(p.server);if(d.catalog==null)return;
  long time=now();Session s=d.sessions.get(p.getUUID());
  if(q.action().equals("open")){if(s!=null && time-s.lastQuery<500)return;s=new Session();d.sessions.put(p.getUUID(),s);s.lastQuery=time;s.touched=time;account(d,p);send(p,d,"",true);return;}
  if(s==null || !s.token.equals(q.token()) || time-s.touched>300_000)return;
  if(q.sequence()<=s.sequence)return; s.sequence=q.sequence(); s.touched=time;
  if(q.action().equals("close")){d.sessions.remove(p.getUUID());return;}
  if(q.action().equals("query")){if(time-s.lastQuery<100)return;s.lastQuery=time;if(!Arrays.asList(TABS).contains(q.target()))return;s.tab=q.target();s.page=(int)Math.max(0,Math.min(1_000_000,q.value()));s.search=q.extra().strip().toLowerCase(Locale.ROOT);
   if(s.tab.equals("market")&&s.search.matches("[0-6][0-4]:.*")){s.filter=s.search.charAt(0)-48;s.sort=s.search.charAt(1)-48;s.search=s.search.substring(3).strip();}send(p,d,"",true);return;}
  if(time-s.lastRequest<150){send(p,d,"操作太快，请稍候",false);return;}s.lastRequest=time;
  Account a=account(d,p);
  try{
   if(p.isSpectator() || !p.isAlive() || p.containerMenu!=p.inventoryMenu)throw new IllegalArgumentException("请先关闭其他容器并保持正常游戏状态");
   String result=switch(q.action()){
    case "favorite" -> {
     String id=entry(d,q.target()).id();if(a.favorites.remove(id))yield "已取消收藏";
     if(a.favorites.size()>=256)throw new IllegalArgumentException("最多收藏256件商品");a.favorites.add(id);yield "已收藏";
    }
    case "buy" -> market(p,d,a,q.target(),quantity(q.value()),true,false,q.extra());
    case "sell" -> market(p,d,a,q.target(),quantity(q.value()),false,false,q.extra());
    case "recycle" -> market(p,d,a,q.target(),quantity(q.value()),false,true,q.extra());
    case "black_buy" -> black(p,d,a,q.target(),quantity(q.value()));
    case "special_buy" -> special(p,d,a,q.target());
    case "mint" -> mint(p,d,a,q.target(),quantity(q.value()));
    case "credit" -> credit(a,quantity(q.value()));
    case "certify" -> certify(a);
    case "lottery" -> lottery(a,time,q.target(),q.extra());
    case "setting" -> setting(p,d,q.target(),q.value());
    case "stock_buy" -> stock(d,a,q.target(),quantity(q.value()),true,q.extra());
    case "stock_sell" -> stock(d,a,q.target(),quantity(q.value()),false,q.extra());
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
 private static String market(ServerPlayer p,EconomyData d,Account a,String id,int n,boolean buy,boolean recycle,String key){
  if(!ModConfigs.MARKET_ENABLED.get())throw new IllegalArgumentException("市场交易已关闭");eligible(a);Catalog.Entry e=entry(d,id);if(e.black())throw new IllegalArgumentException("该物品属于黑市特殊渠道");Market m=d.model.market.get(id);
  int bt=ModConfigs.BUY_TAX.get(),st=ModConfigs.SELL_TAX.get();
  if(!recycle&&!MarketBill.key(buy?m.ask:e.base(),bt,st).equals(key))throw new IllegalArgumentException("报价或税率已变，未成交，请核对新价格");
  long unit=buy?m.ask:recycle?MarketBill.recycle(e.base()):e.base();
  MarketBill bill=MarketBill.of(unit,n,recycle?0:buy?bt:st,buy);
  var wallet=bill.settle(a.balance,a.change);long total=bill.gross()/1000;
  InventoryTrade plan=new InventoryTrade(p);
  if(buy){if(n>m.stock)throw new IllegalArgumentException("市场库存不足");plan.give(e.stack(),n);}else {if(m.stock>Money.MAX-n)throw new IllegalArgumentException("市场库存已满");plan.remove(e.stack(),n);}
  checkFlow(d,a,id,n,buy,total);
  plan.commit();a.balance=wallet.coins();a.change=wallet.change();m.stock+=buy?-n:n;
  recordFlow(a,id,n,buy);m.dailyVolume+=n;CompanyOperations.record(d.model,id,total,n,buy,StockMath.scale(m.ask,10000,Math.max(1,e.base())),StockMath.scale(e.base(),n,1));m.netVolume+=buy?n:-n;
  int threshold=ModConfigs.BULK.get();if(Math.abs(m.netVolume)>=threshold){m.previous=m.ask;long step=Math.max(1,e.base()/100);m.ask=Math.max(e.base(),Math.min(e.max(),m.ask+(m.netVolume>0?step:-step)));m.netVolume%=threshold;}
  String receipt=(buy?"买入":recycle?"回收":"卖出")+" ×"+n+"  金额 "+MarketBill.show(bill.gross())+"  税 "+MarketBill.show(bill.tax())+(buy?"  实付 ":"  实收 ")+MarketBill.show(bill.net())+" CC";
  a.receipts.add(0,java.time.Instant.ofEpochMilli(now()).toString().substring(0,16)+" UTC  "+id+"  "+receipt);
  if(a.receipts.size()>32)a.receipts.remove(32);return receipt;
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
  if(!ModConfigs.BLACK_ENABLED.get())throw new IllegalArgumentException("黑市交易已关闭");eligible(a);Catalog.Entry e=entry(d,id);if(!e.black())throw new IllegalArgumentException("请在市场购买该物品");int bought=a.blackBought.getOrDefault(id,0);if(n>10-bought)throw new IllegalArgumentException("该物品每位玩家累计限购10件，重启和每日刷新不重置");long cost=Money.multiply(blackPrice(d,id),n);funds(a,cost);InventoryTrade plan=new InventoryTrade(p);plan.give(e.stack(),n);plan.commit();a.balance-=cost;a.blackBought.put(id,bought+n);return "黑市购买成功："+n+" 件，"+cost+" CC";
 }
 private static String special(ServerPlayer p,EconomyData d,Account a,String offer){
  if(!ModConfigs.BLACK_ENABLED.get())throw new IllegalArgumentException("黑市与特价已关闭");eligible(a);Special s=d.model.specials.stream().filter(x->x.id.equals(offer)).findFirst().orElseThrow(()->new IllegalArgumentException("特价已过期"));if(s.remaining<1)throw new IllegalArgumentException("晚了一步，已被其他玩家抢购");Catalog.Entry e=entry(d,s.item);funds(a,s.price);InventoryTrade plan=new InventoryTrade(p);plan.give(e.stack(),1);plan.commit();a.balance-=s.price;s.remaining--;return "抢购成功："+s.price+" CC，全服库存已扣减";
 }
 public static String deposit(ServerPlayer p,ItemStack stack){
  EconomyData d=EconomyData.get(p.server);Account a=account(d,p);if(!(stack.getItem() instanceof CoinItem coin)||stack.isEmpty())throw new IllegalArgumentException("不是硬币");long amount=Money.multiply(coin.getCoinValue(),stack.getCount());long debtPayment=Math.min(a.debt,amount);long next=Money.add(a.balance,amount-debtPayment);stack.setCount(0);a.debt-=debtPayment;a.balance=next;d.setDirty();d.model.revision++;if(d.sessions.containsKey(p.getUUID()))send(p,d,"硬币存入成功："+amount+" CC",true);return "已存入 "+amount+" CC"+(debtPayment>0?"，其中结清罚款 "+debtPayment+" CC":"");
 }
 private static String mint(ServerPlayer p,EconomyData d,Account a,String id,int n){
  if(!ModConfigs.MINT_ENABLED.get())throw new IllegalArgumentException("铸币功能已关闭");if(a.debt>0)throw new IllegalArgumentException("请先结清罚款");ResourceLocation key=ResourceLocation.tryParse(id);Item item=key==null?Items.AIR:BuiltInRegistries.ITEM.get(key);if(!(item instanceof CoinItem coin))throw new IllegalArgumentException("请选择有效面值");long cost=Money.multiply(coin.getCoinValue(),n);funds(a,cost);InventoryTrade plan=new InventoryTrade(p);plan.give(new ItemStack(item),n);plan.commit();a.balance-=cost;return "已铸造 "+n+" 枚，面值 "+coin.getCoinValue()+" CC，共 "+cost+" CC";
 }
 private static String credit(Account a,int requested){int n=Math.min(requested,100-a.credit);if(n==0)throw new IllegalArgumentException("信用分已满，不扣费");long cost=Money.multiply(n,ModConfigs.CREDIT_COST.get());funds(a,cost);a.balance-=cost;a.credit+=n;return "信用恢复 "+n+" 点，花费 "+cost+" CC";}
 private static String certify(Account a){if(a.certified)throw new IllegalArgumentException("已认证，不重复收费");eligible(a);if(a.credit<90)throw new IllegalArgumentException("认证需要信用分90以上");funds(a,ModConfigs.CERT_COST.get());a.balance-=ModConfigs.CERT_COST.get();a.certified=true;return "合格证明已签发，现在可以创建公司";}
 private static String lottery(Account a,long time,String tierId,String quote){
  if(!ModConfigs.LOTTERY_ENABLED.get())throw new IllegalArgumentException("抽奖功能已关闭");eligible(a);LotteryRules.Tier tier=LotteryRules.find(tierId);
  if(!quote.equals(tier.id()+":"+tier.cost()))throw new IllegalArgumentException("档位价格已更新，请查看当前费用后重试");
  if(time-a.lastLottery<ModConfigs.LOTTERY_COOLDOWN.get()*1000L)throw new IllegalArgumentException("正在开奖，请稍候");
  long today=Math.floorDiv(time,86400000L);long spent=a.lotteryDay==today?a.lotterySpent:0;if(spent>ModConfigs.LOTTERY_DAILY.get()-tier.cost())throw new IllegalArgumentException("已达今日抽奖投入上限，请适度娱乐");funds(a,tier.cost());
  int failure=a.tierPity.getOrDefault(tier.id(),0);long net=tier.net(ThreadLocalRandom.current().nextInt(10000),failure);long balance=net>=0?Money.add(a.balance,net):Money.subtract(a.balance,-net);
  a.balance=balance;a.tierPity.put(tier.id(),tier.pity()==0?0:net>0?0:Math.min(tier.pity()-1,failure+1));a.lastLottery=time;a.lastNet=net;a.lastLotteryTier=tier.id();a.lotteryDay=today;a.lotterySpent=spent+tier.cost();
  return tier.name()+"开奖："+(net>0?"净赚 +":net<0?"净亏 ":"收支持平 ")+net+" CC。"+LotteryRules.WARNING;
 }
 private static String setting(ServerPlayer p,EconomyData d,String id,long n){if(!p.hasPermissions(2))throw new IllegalArgumentException("只有管理员可以修改服务端经济配置");var setting=ModConfigs.SETTINGS.get(id);if(setting==null)throw new IllegalArgumentException("设置项不存在");setting.set(n);for(Company c:d.model.companies.values()){c.quoteVersion++;c.price=StockPricing.mark(c.quoteAnchor,c.orderPosition,StockEngine.rules(c));}return setting.label+"已保存，立即生效";}
 private static String stock(EconomyData d,Account a,String symbol,int n,boolean buy,String token){
  if(!ModConfigs.STOCK_ENABLED.get())throw new IllegalArgumentException("股票交易已关闭");eligible(a);Company c=d.model.companies.get(symbol);if(c==null)throw new IllegalArgumentException("公司不存在");if(!token.equals(Long.toString(c.quoteVersion)))throw new IllegalArgumentException("报价已更新，请查看新报价后重试");
  long held=a.holdings.getOrDefault(symbol,0L);if(!buy&&held<n)throw new IllegalArgumentException("持股不足");StockPricing.Quote quote=StockPricing.quote(c,n,buy,StockEngine.rules(c));long balance=buy?Money.subtract(a.balance,quote.amount()):Money.add(a.balance,quote.amount());if(!buy&&c.exchangeCash<quote.amount())throw new IllegalArgumentException("做市资金不足，本单未执行；请减少数量");if(buy&&a.balance<quote.amount())throw new IllegalArgumentException("余额不足");
  StockPricing.apply(c,quote);a.balance=balance;if(buy)a.holdings.put(symbol,held+n);else if(held==n)a.holdings.remove(symbol);else a.holdings.put(symbol,held-n);StockEngine.executed(c,quote);return (buy?"已买入 ":"已卖出 ")+c.name+" "+n+"股，实际"+(buy?"支付 ":"到账 ")+quote.amount()+" CC（逐股计价，卖出含价差）";
 }
 private static String company(ServerPlayer p,EconomyData d,Account a,String symbol,String name,long initial){if(!ModConfigs.STOCK_ENABLED.get())throw new IllegalArgumentException("股票交易已关闭");eligible(a);if(!a.certified)throw new IllegalArgumentException("请先申请合格证明");if(!a.company.isEmpty())throw new IllegalArgumentException("每位玩家最多创建一家公司");symbol=symbol.toUpperCase(Locale.ROOT);if(!symbol.matches("[A-Z][A-Z0-9]{1,7}") || name.isBlank() || name.length()>24 || name.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("代码为2～8位英数，名称1～24字");if(d.model.companies.containsKey(symbol))throw new IllegalArgumentException("公司代码已存在");if(initial<1 || initial>1_000_000)throw new IllegalArgumentException("发行价范围1～1000000 CC");long capital=Money.multiply(initial,ModConfigs.COMPANY_SHARES.get());funds(a,capital);Company c=new Company();c.symbol=symbol;c.name=name.strip();c.owner=p.getUUID().toString();c.price=initial;c.previous=initial;c.total=ModConfigs.COMPANY_SHARES.get();c.available=0;c.fairValue=initial;c.scale="player";CompanyOperations.initialize(d.model,c,true);a.balance-=capital;a.company=symbol;a.holdings.put(symbol,(long)ModConfigs.COMPANY_SHARES.get());d.model.companies.put(symbol,c);return "公司已创建，发行"+ModConfigs.COMPANY_SHARES.get()+"股由你持有，实缴资本 "+capital+" CC";}
 private static Row row(Catalog.Entry e,EconomyData d,Account a){Row r=new Row();r.id=e.id();r.item=Catalog.key(e.item());r.name=e.stack().getHoverName().getString();r.kind=e.black()?"black":"market";r.source=e.source();r.min=e.base();r.max=e.max();
  if(e.black()){r.ask=blackPrice(d,e.id())*1000;r.stock=-1;r.owned=a.blackBought.getOrDefault(e.id(),0);r.remaining=(int)(10-r.owned);}else {Market m=d.model.market.get(e.id());r.ask=m.ask;r.bid=e.base();r.volume=m.dailyVolume;r.favorite=a.favorites.contains(e.id());r.stock=m.stock;r.previous=m.previous;Flow f=a.flow.get(e.id());if(f!=null && f.restrictionUntil>now())r.cooldown=Math.max(0,Money.cooldown(f.strikes)-(now()-f.lastBulk));}return r;}
 public static void send(ServerPlayer p,EconomyData d,String message,boolean success){
  Session s=d.sessions.get(p.getUUID());if(s==null)return;Account a=account(d,p);View v=new View();v.token=s.token;v.tab=s.tab;v.search=s.search;v.sequence=s.sequence;v.balance=a.balance;v.change=a.change;v.buyTax=ModConfigs.BUY_TAX.get();v.sellTax=ModConfigs.SELL_TAX.get();if(s.tab.equals("market"))v.receipts=a.receipts;v.debt=a.debt;v.credit=a.credit;v.pity=a.pity;v.certified=a.certified;v.company=a.company;v.lastNet=a.lastNet;v.revision=d.model.revision;v.message=message+(a.stockCashClaims>0?" 股票零股补偿待到账 "+a.stockCashClaims+" CC（钱包满额）":"");v.success=success;v.stockClaims=a.stockCashClaims;v.issueShares=ModConfigs.COMPANY_SHARES.get();v.admin=p.hasPermissions(2);v.aiEnabled=ModConfigs.AI_ENABLED.get();v.aiCount=ModConfigs.AI_COUNT.get();v.aiTrades=d.model.aiTrades;v.aiStockVolume=d.model.aiStockVolume;v.aiMarketVolume=d.model.aiMarketVolume;v.lotterySpent=a.lotteryDay==Math.floorDiv(now(),86400000L)?a.lotterySpent:0;v.lotteryCap=ModConfigs.LOTTERY_DAILY.get();
  List<Row> all=new ArrayList<>();
  if(s.tab.equals("market")||s.tab.equals("recycle")||s.tab.equals("black")){
   if(s.tab.equals("black"))for(Special offer:d.model.specials){Catalog.Entry e=d.catalog.entries.get(offer.item);if(e==null)continue;Row r=row(e,d,a);r.id=offer.id;r.kind="special";r.ask=offer.price*1000;r.remaining=offer.remaining;r.stock=offer.remaining;r.source="每日特价 · 全服共享一件 · 固定成交价";all.add(r);}
   for(Catalog.Entry e:d.catalog.entries.values())if(e.black()==s.tab.equals("black"))all.add(row(e,d,a));
  }else if(s.tab.equals("bank")){for(Item item:BuiltInRegistries.ITEM)if(item instanceof CoinItem coin){Row r=new Row();r.id=Catalog.key(item);r.item=r.id;r.kind="coin";r.name=new ItemStack(item).getHoverName().getString();r.ask=coin.getCoinValue()*1000;r.source="选择面值与枚数 · 余额铸币 · 存款仅潜行右键硬币";all.add(r);}}
  else if(s.tab.equals("stock")){for(Company c:d.model.companies.values()){Row r=new Row();r.candlePeriod=c.candlePeriod;r.chartTime=now();r.id=c.symbol;r.kind="stock";r.name=c.name;r.ask=StockEngine.ask(c)*1000;r.bid=StockEngine.bid(c)*1000;r.quote=Long.toString(c.quoteVersion);r.stockAnchor=c.quoteAnchor;r.stockPosition=c.orderPosition;var pr=StockEngine.rules(c);r.stockDepth=pr.depth();r.stockImpact=pr.impactBP();r.stockSpread=pr.spreadBP();r.previous=c.previous*1000;r.stock=c.available;r.owned=a.holdings.getOrDefault(c.symbol,0L);r.source=(c.scale.equals("large")?"大型公司":c.scale.equals("medium")?"中型公司":c.scale.equals("small")?"小型公司":"玩家公司")+" · "+c.sector+" · 游戏内模拟行情（非真实股价）";r.details.add("总股本 "+c.total+"，市值 "+Money.multiply(c.total,c.price)+" CC");r.details.add("成交量 "+c.turnover+" 股 · 红涨绿跌");r.details.add("基本估值 "+c.fairValue+" CC/股；净资产 "+CompanyOperations.netAssets(c)+" CC");r.details.add("第"+c.businessCycles+"期：营收 "+c.lastRevenue+" CC");r.details.add("材料 "+c.lastMaterialCost+"；工资 "+c.lastWages+"；利息 "+c.lastInterest+"；折旧 "+c.lastDepreciation);r.details.add("当期净利润 "+c.lastProfit+"；累计净利润 "+c.lifetimeProfit);r.details.add("经营现金 "+c.companyCash+"；经营负债 "+c.businessDebt);r.details.add("做市可用资金 "+c.exchangeCash+" CC（不是无限买盘）");r.details.add("供需取自真实订单；经营包含有限NPC客户模拟，不对应现实财报");if(c.migrationNote!=null&&!c.migrationNote.isBlank())r.details.add(c.migrationNote);r.details.add("K线周期 "+ModConfigs.CANDLE_SECONDS.get()+" 秒，只记录真实运行历史");for(Candle bar:c.candles.subList(Math.max(0,c.candles.size()-36),c.candles.size())){var cv=new com.unsa.gs.globalstore.network.MarketView.CandleView();cv.time=bar.time;cv.open=bar.open;cv.high=bar.high;cv.low=bar.low;cv.close=bar.close;cv.volume=bar.volume;r.candles.add(cv);}all.add(r);}}
  else if(s.tab.equals("lottery")){for(LotteryRules.Tier t:LotteryRules.tiers()){Row r=new Row();r.id=t.id();r.kind="lottery";r.name=t.name();r.ask=t.cost()*1000;r.max=t.maxNet();r.min=-t.cost();r.pity=t.pity();r.progress=a.tierPity.getOrDefault(t.id(),0);r.lossChance=t.lossChance();r.enabled=ModConfigs.LOTTERY_ENABLED.get();r.source=LotteryRules.WARNING;r.details.add("每注 "+t.cost()+" CC；最大净赚 "+t.maxNet()+"，最大净亏 "+t.cost());for(LotteryRules.Prize prize:t.prizes()){long net=t.cost()*prize.netBasisPoints()/10000;r.details.add(String.format(Locale.ROOT,"%.2f%% → ",prize.chance()/100.0)+(net>0?"净赚 +":net<0?"净亏 ":"持平 ")+net+" CC");}r.details.add(t.pity()==0?"本档无保底；连续亏损不提高中奖概率":"连续"+(t.pity()-1)+"次未净盈利后，第"+t.pity()+"次保证净赚半注；不弥补历史亏损");all.add(r);}}
  else if(s.tab.equals("settings")){for(var c:ModConfigs.SETTINGS.values()){Row r=new Row();r.id=c.id;r.kind="setting";r.name=c.label;r.source=c.description;r.min=c.min;r.max=c.max;r.ask=c.get();r.toggle=c.toggle;r.enabled=c.get()!=0;all.add(r);}}
  if(!s.search.isBlank())all.removeIf(r->!(r.name+" "+r.id+" "+r.item).toLowerCase(Locale.ROOT).contains(s.search));
  if(s.tab.equals("market")){
   Map<String,Integer> owned=new HashMap<>();
   for(int i=0;i<36;i++){
    ItemStack item=p.getInventory().getItem(i);
    if(!item.isEmpty())owned.merge(StackIdentity.key(item,p.registryAccess()),item.getCount(),Integer::sum);
   }
   for(Row row:all)row.owned=owned.getOrDefault(row.id,0);
   all.removeIf(row->switch(s.filter){case 1->!row.favorite;case 2->row.owned==0;case 3->row.stock==0;case 4->!row.id.startsWith("minecraft:");case 5->row.id.startsWith("minecraft:");case 6->!(d.catalog.entries.get(row.id).item() instanceof net.minecraft.world.item.BlockItem);default->false;});
   if(s.sort!=0)all.sort(java.util.Comparator.comparingLong(row->switch(s.sort){case 1->row.ask;case 2->-row.ask;case 3->-row.volume;default->-row.stock;}));
  }
  v.total=all.size();v.pages=Math.max(1,(v.total+PAGE_SIZE-1)/PAGE_SIZE);s.page=Math.min(s.page,v.pages-1);v.page=s.page;int from=s.page*PAGE_SIZE;v.rows=new ArrayList<>(all.subList(from,Math.min(from+PAGE_SIZE,all.size())));
  if(s.tab.equals("recycle"))for(Row row:v.rows){row.ask=MarketBill.recycle(row.bid);row.bid=0;}
  if(s.tab.equals("market"))for(Row row:v.rows){row.stack=d.catalog.entries.get(row.id).stack().getMaxStackSize();row.details.addAll(d.catalog.explain(row.id));}
  for(Row row:v.rows)if(d.catalog.entries.containsKey(row.id))row.stackData=d.catalog.encoded(row.id);
  PacketDistributor.sendToPlayer(p,new GuiResultPacket(EconomyData.JSON.toJson(v)));
 }
}
