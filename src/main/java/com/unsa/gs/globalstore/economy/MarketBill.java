package com.unsa.gs.globalstore.economy;
import java.math.*;
public record MarketBill(long gross,long tax,long net,boolean buy){
 public record Wallet(long coins,int change){}
 public static MarketBill of(long unit,int count,int rate,boolean buy){
  if(unit<1||count<1||count>4096||rate<0||rate>99)throw new IllegalArgumentException("无效报价");
  long gross=Money.multiply(unit,count),tax=(gross*rate+99)/100;
  return new MarketBill(gross,tax,buy?gross+tax:gross-tax,buy);
 }
 public Wallet settle(long coins,int change){
  if(net<=0)throw new IllegalArgumentException("税后不足最小单位，请增加数量");
  long tail=change+(buy?-net:net),next=coins+Math.floorDiv(tail,1000);
  int rem=Math.floorMod(tail,1000);
  if(next<0)throw new IllegalArgumentException("余额不足");
  if(next==Money.MAX&&rem!=0)throw new IllegalArgumentException("钱包已满");
  return new Wallet(Money.checked(next),rem);
 }
 public static long recycle(long base){return Math.max(1,base*45/100);}
 public static String show(long milli){return milli>0&&milli<100?"<0.1":BigDecimal.valueOf(milli,3).setScale(1,RoundingMode.HALF_UP).toPlainString();}
 public static String balance(long coins,int change){return show(coins*1000+change);}
 public static String key(long price,int buy,int sell){return price+":"+buy+":"+sell;}
}
