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
   StockMigration.release(d.model,b);if(ModConfigs.AI_STOCK.get()&&ModConfigs.STOCK_ENABLED.get()&&!companies.isEmpty())stock(d,b,companies,now);
   if(ModConfigs.AI_MARKET.get()&&ModConfigs.MARKET_ENABLED.get()&&!market.isEmpty())market(d,b,market,now);
  }d.setDirty();
 }
 private static boolean preferBuy(Bot b,Company c,long held){return switch(b.strategy){case "价值"->c.price<=c.fairValue;case "趋势"->c.price>=c.previous&&c.price<=StockMath.scale(c.fairValue,11500,10000);default->held<4;};}
 private static void stock(EconomyData d,Bot b,List<Company> list,long now){
  // Deterministic round-robin selection and strategy signals, not random price nudges or random fake orders.
  long cursor=b.stockCursor++;Company c=list.get(Math.floorMod((long)b.id.hashCode()+cursor,list.size()));
  if(b.cash<ModConfigs.AI_BUDGET.get()/10&&!b.stocks.isEmpty()){var owned=new ArrayList<>(b.stocks.keySet());owned.sort(String::compareTo);Company heldCompany=d.model.companies.get(owned.get(Math.floorMod(cursor,owned.size())));if(heldCompany!=null)c=heldCompany;}
  long held=b.stocks.getOrDefault(c.symbol,0L);boolean buy=preferBuy(b,c,held);if(b.cash<ModConfigs.AI_BUDGET.get()/10&&held>0)buy=false;
  int count=(int)Math.min(ModConfigs.AI_ORDER.get(),buy?c.available:held);if(buy)count=(int)Math.min(count,b.cash/Math.max(1,StockEngine.ask(c)));if(count<1)return;
  StockPricing.Quote quote=null;while(count>0&&quote==null){quote=executeStock(b,c,count,buy,StockEngine.rules(c));if(quote==null)count/=2;}if(quote==null)return;StockEngine.executed(c,quote);d.model.aiStockVolume+=quote.quantity();record(d,b,quote.quantity(),now);
 }
 public static boolean tradeStock(Bot b,Company c,long n,boolean buy){return n<=4096&&n>0&&executeStock(b,c,(int)n,buy,StockEngine.rules(c))!=null;}
 public static boolean tradeStock(Bot b,Company c,long n,boolean buy,int spread){return n<=4096&&n>0&&executeStock(b,c,(int)n,buy,new StockPricing.Rules(250,100,spread))!=null;}
 public static StockPricing.Quote executeStock(Bot b,Company c,int n,boolean buy,StockPricing.Rules rules){
  long held=b.stocks.getOrDefault(c.symbol,0L);if(n<1||n>4096||(!buy&&n>held)||buy&&n>c.available)return null;StockPricing.Quote quote=StockPricing.quote(c,n,buy,rules);if(buy&&quote.amount()>b.cash||!buy&&(quote.amount()>c.exchangeCash||b.cash>Money.MAX-quote.amount())||buy&&c.exchangeCash>Money.MAX-quote.amount())return null;
  StockPricing.apply(c,quote);b.cash+=buy?-quote.amount():quote.amount();if(buy)b.stocks.put(c.symbol,held+n);else if(held==n)b.stocks.remove(c.symbol);else b.stocks.put(c.symbol,held-n);return quote;
 }
 private static void market(EconomyData d,Bot b,List<Catalog.Entry> list,long now){
  var rng=ThreadLocalRandom.current();Catalog.Entry e=list.get(rng.nextInt(list.size()));if(!b.inventory.isEmpty()&&rng.nextBoolean()){String heldId=new ArrayList<>(b.inventory.keySet()).get(rng.nextInt(b.inventory.size()));Catalog.Entry heldEntry=d.catalog.entries.get(heldId);if(heldEntry!=null&&!heldEntry.black())e=heldEntry;}Market m=d.model.market.get(e.id());if(m==null)return;long held=b.inventory.getOrDefault(e.id(),0L);int n=1+rng.nextInt(ModConfigs.AI_ORDER.get());boolean buy=held==0||rng.nextBoolean();
  n=(int)Math.min(n,buy?m.stock:held);if(n<1||!buy&&m.stock>Money.MAX-n)return;
  MarketBill bill=MarketBill.of(buy?m.ask:e.base(),n,buy?ModConfigs.BUY_TAX.get():ModConfigs.SELL_TAX.get(),buy);
  MarketBill.Wallet wallet;
  try{wallet=bill.settle(b.cash,b.change);}catch(IllegalArgumentException ex){return;}
  b.cash=wallet.coins();b.change=wallet.change();long realized=bill.gross()/1000;
  m.stock+=buy?-n:n;if(!buy&&held==n)b.inventory.remove(e.id());else b.inventory.put(e.id(),held+(buy?n:-n));
CompanyOperations.record(d.model,e.id(),realized,n,buy,StockMath.scale(m.ask,10000,Math.max(1,e.base())),StockMath.scale(e.base(),n,1));m.dailyVolume+=n;m.netVolume+=buy?n:-n;int threshold=ModConfigs.BULK.get();if(Math.abs(m.netVolume)>=threshold){m.previous=m.ask;long change=Math.max(1,e.base()/100);m.ask=Math.max(e.base(),Math.min(e.max(),m.ask+(m.netVolume>0?change:-change)));m.netVolume%=threshold;}d.model.aiMarketVolume+=n;record(d,b,n,now);
 }
 private static void record(EconomyData d,Bot b,long n,long now){b.trades++;b.lastTrade=now;d.model.aiTrades++;d.model.aiVolume+=n;d.model.revision++;}
}
