package com.unsa.gs.globalstore.economy;
import com.unsa.gs.globalstore.config.ModConfigs;
import com.unsa.gs.globalstore.economy.EconomyData.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
/** Finite-budget rule-based traders. No external LLM, fake trades or unlimited holdings. */
public final class AiTraders {
 public static void tick(EconomyData d,long now){
  if(!ModConfigs.AI_ENABLED.get()||now-d.lastAiTick<ModConfigs.AI_INTERVAL.get()*1000L)return;d.lastAiTick=now;
  List<Company> companies=new ArrayList<>(d.model.companies.values());List<Catalog.Entry> market=new ArrayList<>(d.catalog.entries.values().stream().filter(e->!e.black()).toList());
  for(int i=0;i<ModConfigs.AI_COUNT.get();i++){String id="trader-"+i;int number=i;Bot b=d.model.bots.computeIfAbsent(id,k->{Bot n=new Bot();n.id=k;n.cash=ModConfigs.AI_BUDGET.get();n.strategy=new String[]{"价值","趋势","再平衡"}[number%3];return n;});
   if(ModConfigs.AI_STOCK.get()&&ModConfigs.STOCK_ENABLED.get()&&!companies.isEmpty())stock(d,b,companies,now);
   if(ModConfigs.AI_MARKET.get()&&ModConfigs.MARKET_ENABLED.get()&&!market.isEmpty())market(d,b,market,now);
  }d.setDirty();
 }
 private static boolean preferBuy(Bot b,Company c,long held){return switch(b.strategy){case "价值"->c.price<=c.fairValue||held==0;case "趋势"->c.price>=c.previous;default->held<16;};}
 private static void stock(EconomyData d,Bot b,List<Company> list,long now){
  var rng=ThreadLocalRandom.current();Company c=list.get(rng.nextInt(list.size()));long held=b.stocks.getOrDefault(c.symbol,0L);int count=1+rng.nextInt(ModConfigs.AI_ORDER.get());boolean buy=preferBuy(b,c,held);
  if(rng.nextInt(5)==0)buy=!buy;
  long n=buy?Math.min(count,Math.min(c.available,b.cash/c.price)):Math.min(count,held);if(n<1)return;
  if(!tradeStock(b,c,n,buy))return;
  StockEngine.traded(c,n,buy);d.model.aiStockVolume+=n;record(d,b,n,now);
 }
 public static boolean tradeStock(Bot b,Company c,long n,boolean buy){return tradeStock(b,c,n,buy,ModConfigs.STOCK_SPREAD.get());}
 public static boolean tradeStock(Bot b,Company c,long n,boolean buy,int spread){
  if(n<1||n>4096||c.price<1)return false;long held=b.stocks.getOrDefault(c.symbol,0L);
  if(buy){long cost=Money.multiply(c.price,n);if(n>c.available||cost>b.cash)return false;b.cash-=cost;c.available-=n;b.stocks.put(c.symbol,held+n);}
  else{if(n>held)return false;long revenue=Money.multiply(StockEngine.sellPrice(c.price,spread),n);if(b.cash>Money.MAX-revenue)return false;b.cash+=revenue;c.available+=n;if(held==n)b.stocks.remove(c.symbol);else b.stocks.put(c.symbol,held-n);}
  return true;
 }
 private static void market(EconomyData d,Bot b,List<Catalog.Entry> list,long now){
  var rng=ThreadLocalRandom.current();Catalog.Entry e=list.get(rng.nextInt(list.size()));if(!b.inventory.isEmpty()&&rng.nextBoolean()){String heldId=new ArrayList<>(b.inventory.keySet()).get(rng.nextInt(b.inventory.size()));Catalog.Entry heldEntry=d.catalog.entries.get(heldId);if(heldEntry!=null&&!heldEntry.black())e=heldEntry;}Market m=d.model.market.get(e.id());if(m==null)return;long held=b.inventory.getOrDefault(e.id(),0L);int n=1+rng.nextInt(ModConfigs.AI_ORDER.get());boolean buy=held==0||rng.nextBoolean();
  if(buy){n=(int)Math.min(n,m.stock);if(n<1)return;long cost=Money.cost(m.ask,n);if(cost>b.cash)return;b.cash-=cost;m.stock-=n;b.inventory.put(e.id(),held+n);}else{n=(int)Math.min(n,held);if(n<1)return;long revenue=Money.proceeds(Math.max(1,e.base()*60/100),n);if(revenue<1||b.cash>Money.MAX-revenue||m.stock>Money.MAX-n)return;b.cash+=revenue;m.stock+=n;if(held==n)b.inventory.remove(e.id());else b.inventory.put(e.id(),held-n);}
  m.dailyVolume+=n;m.netVolume+=buy?n:-n;int threshold=ModConfigs.BULK.get();if(Math.abs(m.netVolume)>=threshold){m.previous=m.ask;long change=Math.max(1,e.base()/100);m.ask=Math.max(e.base(),Math.min(e.max(),m.ask+(m.netVolume>0?change:-change)));m.netVolume%=threshold;}d.model.aiMarketVolume+=n;record(d,b,n,now);
 }
 private static void record(EconomyData d,Bot b,long n,long now){b.trades++;b.lastTrade=now;d.model.aiTrades++;d.model.aiVolume+=n;d.model.revision++;}
}
