package com.unsa.gs.globalstore.economy;
import com.unsa.gs.globalstore.economy.EconomyData.Company;
/** Finite-liquidity inventory curve. Every fill is priced, preventing batch pump/round-trip arbitrage. */
public final class StockPricing {
 public static final long MAX_PRICE=1000000000L;
 public record Rules(int depth,int impactBP,int spreadBP){public Rules{if(depth<1||impactBP<1||impactBP>10000||spreadBP<0||spreadBP>5000)throw new IllegalArgumentException();}}
 public record Quote(long amount,long afterPosition,long afterMark,long firstFill,long lastFill,long high,long low,long version,int quantity,boolean buy){}
 public static long mark(long anchor,long position,Rules rules){if(anchor<1||anchor>MAX_PRICE)throw new IllegalArgumentException("Invalid quote anchor");long impact=StockMath.clamp(StockMath.scale(position,rules.impactBP,rules.depth),-3000,3000);return StockMath.clamp(anchor+StockMath.scale(anchor,impact,10000),1,MAX_PRICE);}
 public static Quote quote(Company c,int n,boolean buy,Rules rules){
  if(n<1||n>4096||c.available<0||c.available>c.total)throw new IllegalArgumentException("无效的股票数量或股本");if(buy&&n>c.available)throw new IllegalArgumentException("可购股数不足");if(!buy&&n>c.total-c.available)throw new IllegalArgumentException("流通股不足");
  return preview(c.quoteAnchor>0?c.quoteAnchor:c.price,c.orderPosition,c.quoteVersion,n,buy,rules);
 }
 public static Quote preview(long anchor,long position,long version,int n,boolean buy,Rules rules){
  if(n<1||n>4096)throw new IllegalArgumentException("数量必须在1～4096之间");long total=0,first=0,last=0,high=0,low=Long.MAX_VALUE;
  for(int i=0;i<n;i++){long fill=mark(anchor,buy?position+i+1:position-i,rules);if(i==0)first=fill;last=fill;high=Math.max(high,fill);low=Math.min(low,fill);long cash=buy?fill:Math.max(1,StockMath.scale(fill,10000-rules.spreadBP,10000));total=Money.add(total,cash);}
  long next=position+(buy?n:-n);return new Quote(total,next,mark(anchor,next,rules),first,last,high,low,version,n,buy);
 }
 public static void apply(Company c,Quote q){if(c.quoteVersion!=q.version)throw new IllegalArgumentException("报价已变化，请刷新后重试");long cash=q.buy?Money.add(c.exchangeCash,q.amount):Money.subtract(c.exchangeCash,q.amount);c.exchangeCash=cash;c.available+=q.buy?-q.quantity:q.quantity;c.orderPosition=q.afterPosition;c.price=q.afterMark;c.quoteVersion++;c.netOrders+=q.buy?q.quantity:-q.quantity;c.turnover+=q.quantity;}
 public static long approach(long anchor,long target,int maxBP){if(anchor<1||target<1||maxBP<1)throw new IllegalArgumentException();long max=Math.max(1,StockMath.scale(anchor,maxBP,10000));return StockMath.clamp(anchor+StockMath.clamp(target-anchor,-max,max),1,MAX_PRICE);}
}
