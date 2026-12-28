package com.unsa.gs.globalstore.network;
import java.util.*;
public final class MarketView {
 public static class Row {public String id,item="",stackData="",name,kind,source;public long ask,bid,stock,previous,min,max,owned,cooldown;public boolean favorite;public long volume;public int stack;public long stockAnchor,stockPosition;public int stockDepth,stockImpact,stockSpread;public String quote="";public int remaining,pity,lossChance,progress;public boolean toggle,enabled;public int candlePeriod;public long chartTime;public List<CandleView> candles=new ArrayList<>();public List<String> details=new ArrayList<>();}
 public static class CandleView {public long time,open,high,low,close,volume;}
 public static class View {public String token,tab,search,message="",company="";public boolean success,certified,admin,aiEnabled;public long aiTrades,aiStockVolume,aiMarketVolume,lotterySpent,lotteryCap;public int buyTax,sellTax,change;public List<String> receipts=new ArrayList<>();public int aiCount,issueShares;public long stockClaims;public int page,pages,total,credit,pity;public long sequence,balance,debt,revision,lastNet;public List<Row> rows=new ArrayList<>();}
}
