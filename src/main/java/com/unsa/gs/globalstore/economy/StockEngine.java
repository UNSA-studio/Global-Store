package com.unsa.gs.globalstore.economy;
import com.unsa.gs.globalstore.config.ModConfigs;
import com.unsa.gs.globalstore.economy.EconomyData.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
public final class StockEngine {
 public static void initialize(EconomyData d){
  // Preserve original symbols, shares and prices on upgrades. Only their display names change.
  for(String[] alias:new String[][]{{"MSFT","微软"},{"AAPL","苹果"},{"NVDA","英伟达"},{"UNSA","UNSA工作室"}}){Company c=d.model.companies.get(alias[0]);if(c!=null&&(c.owner==null||c.owner.isEmpty())){c.name=alias[1];c.scale="large";c.sector="科技";}}
  String[][] seeds={{"SKYS","微软","large","软件"},{"QNEL","苹果","large","电子"},{"STCL","英伟达","large","算力"},{"YHIN","三星电子","large","工业"},{"HZEN","埃克森美孚","large","能源"},{"SLBK","摩根大通","large","金融"},
   {"MIDM","三一重工","medium","机械"},{"YFMD","恒瑞医药","medium","医药"},{"CFTX","中兴通讯","medium","通信"},{"XGWL","顺丰控股","medium","运输"},
   {"S001","小麦面包坊","small","食品"},{"S002","橡木家居","small","家具"},{"S003","河畔渔业","small","渔业"},{"S004","晨露农场","small","农业"},{"S005","萤火照明","small","照明"},{"S006","方块快递","small","运输"},{"S007","北山矿业","small","矿业"},{"S008","风铃文创","small","文创"},{"S009","云杉工坊","small","木工"},{"S010","绿洲水务","small","公用"},{"S011","红石维修","small","技术"},{"S012","微光纺织","small","纺织"}};
  int i=0;for(String[] seed:seeds){if(d.model.companies.containsKey(seed[0])){i++;continue;}if(i<4&&d.model.companies.containsKey(new String[]{"MSFT","AAPL","NVDA","UNSA"}[i])){i++;continue;}Company c=new Company();c.symbol=seed[0];c.name=seed[1];c.scale=seed[2];c.sector=seed[3];long base=seed[2].equals("large")?ModConfigs.LARGE_PRICE.get():seed[2].equals("medium")?Math.max(1000,ModConfigs.LARGE_PRICE.get()/5):ModConfigs.SMALL_PRICE.get();c.price=Math.max(1,base*(80+(i*17)%61)/100);c.previous=c.price;c.fairValue=c.price;c.total=seed[2].equals("large")?2000000:seed[2].equals("medium")?300000:50000;c.available=c.total;d.model.companies.put(c.symbol,c);i++;}
  refreshPresetNames(d.model.companies);
  d.model.stockSeedVersion=1;for(Company c:d.model.companies.values()){if(c.candles==null)c.candles=new ArrayList<>();if(c.fairValue<1)c.fairValue=c.price;observe(c,0,System.currentTimeMillis());}d.setDirty();
 }
 /** Only display labels migrate. Stable IDs, financial values and player-owned names are preserved. */
 public static void refreshPresetNames(Map<String,Company> companies){
  for(var entry:companies.entrySet()){Company c=entry.getValue();if(c.owner!=null&&!c.owner.isEmpty())continue;String name=switch(entry.getKey()){
   case "MSFT","SKYS"->"微软";case "AAPL","QNEL"->"苹果";case "NVDA","STCL"->"英伟达";case "UNSA"->"UNSA工作室";case "YHIN"->"三星电子";
   case "HZEN"->"埃克森美孚";case "SLBK"->"摩根大通";case "MIDM"->"三一重工";case "YFMD"->"恒瑞医药";case "CFTX"->"中兴通讯";case "XGWL"->"顺丰控股";default->null;
  };if(name!=null)c.name=name;}
 }
 public static long sellPrice(Company c){return sellPrice(c.price,ModConfigs.STOCK_SPREAD.get());}
 public static long sellPrice(long price,int spread){if(price<1||spread<0||spread>5000)throw new IllegalArgumentException();return Math.max(1,price*(10000L-spread)/10000);}
 public static void observe(Company c,long volume,long time){observe(c,volume,time,ModConfigs.CANDLE_SECONDS.get(),ModConfigs.CANDLE_HISTORY.get());}
 public static void observe(Company c,long volume,long time,int period,int limit){
  if(period<1||limit<1||volume<0)throw new IllegalArgumentException();if(c.candlePeriod!=0&&c.candlePeriod!=period)c.candles.clear();c.candlePeriod=period;
  long bucket=Math.floorDiv(time,period*1000L)*period*1000L;Candle bar=c.candles.isEmpty()?null:c.candles.get(c.candles.size()-1);
  if(bar==null||bar.time!=bucket){bar=new Candle();bar.time=bucket;bar.open=bar.high=bar.low=bar.close=c.price;c.candles.add(bar);}
  bar.high=Math.max(bar.high,c.price);bar.low=Math.min(bar.low,c.price);bar.close=c.price;bar.volume+=volume;while(c.candles.size()>limit)c.candles.remove(0);
 }
 public static void tick(EconomyData d,long now){
  if(now-d.lastStockTick<ModConfigs.STOCK_INTERVAL.get()*1000L)return;d.lastStockTick=now;if(!ModConfigs.STOCK_ENABLED.get())return;
  var rng=ThreadLocalRandom.current();for(Company c:d.model.companies.values()){c.previous=c.price;int volatility=c.scale.equals("large")?ModConfigs.LARGE_VOL.get():c.scale.equals("medium")?(ModConfigs.LARGE_VOL.get()+ModConfigs.SMALL_VOL.get())/2:ModConfigs.SMALL_VOL.get();
   long noise=rng.nextLong(-volatility,volatility+1);long pressure=Math.max(-200,Math.min(200,c.netOrders*10000/Math.max(100,c.total)));long reversion=Math.max(-30,Math.min(30,(c.fairValue-c.price)*10000/Math.max(1,c.fairValue)/20));
   long change=c.price*(noise+pressure+reversion)/10000;c.price=Math.max(1,Math.min(1000000000L,c.price+change));c.netOrders=0;observe(c,0,now);
  }d.model.revision++;d.setDirty();
 }
 public static void traded(Company c,long quantity,boolean buy){c.netOrders+=buy?quantity:-quantity;c.turnover+=quantity;observe(c,quantity,System.currentTimeMillis());}
}
