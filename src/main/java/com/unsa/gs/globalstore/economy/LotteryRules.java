package com.unsa.gs.globalstore.economy;
import com.unsa.gs.globalstore.config.ModConfigs;
import java.util.*;
public final class LotteryRules {
 public static final String WARNING="小赌怡人心，大赌伤身！";
 public record Prize(int chance,int netBasisPoints,boolean jackpot) {}
 public record Tier(String id,String name,long cost,int pity,List<Prize> prizes) {
  public Tier {prizes=List.copyOf(prizes);if(cost<2||pity<0||prizes.stream().mapToInt(Prize::chance).sum()!=10000||prizes.stream().anyMatch(p->p.chance<=0||p.netBasisPoints < -10000))throw new IllegalArgumentException("Invalid lottery tier");}
  public long net(int roll,int failures){if(roll<0||roll>=10000||failures<0)throw new IllegalArgumentException("Invalid draw");if(pity>0&&failures>=pity-1)return Math.max(1,cost/2);int p=roll;for(Prize prize:prizes){if(p<prize.chance)return cost*prize.netBasisPoints/10000;p-=prize.chance;}throw new IllegalStateException();}
  public int lossChance(){return prizes.stream().filter(p->p.netBasisPoints<0).mapToInt(Prize::chance).sum();}
  public long maxNet(){return prizes.stream().mapToLong(p->cost*p.netBasisPoints/10000).max().orElse(0);}
 }
 public static List<Tier> tiers(){
  long low=ModConfigs.LOW_COST.get(),mid=Math.max(ModConfigs.MID_COST.get(),low*10),high=Math.max(ModConfigs.HIGH_COST.get(),mid*10),top=Math.max(ModConfigs.TOP_COST.get(),high*10);
  int jl=ModConfigs.LOW_JACKPOT.get(),jm=Math.max(ModConfigs.MID_JACKPOT.get(),jl*2),jh=Math.max(ModConfigs.HIGH_JACKPOT.get(),jm*2),jt=Math.max(ModConfigs.TOP_JACKPOT.get(),jh*2);
  return profiles(new long[]{low,mid,high,top},new int[]{ModConfigs.LOW_PITY.get(),ModConfigs.MID_PITY.get(),ModConfigs.HIGH_PITY.get(),0},new int[]{jl,jm,jh,jt});
 }
 public static List<Tier> defaults(){return profiles(FeatureDefaults.COSTS,FeatureDefaults.PITY,FeatureDefaults.JACKPOTS);}
 public static List<Tier> profiles(long[] cost,int[] pity,int[] jackpots){if(cost.length!=4||pity.length!=4||jackpots.length!=4)throw new IllegalArgumentException();long low=cost[0],mid=cost[1],high=cost[2],top=cost[3];int jl=jackpots[0],jm=jackpots[1],jh=jackpots[2],jt=jackpots[3];
  return List.of(
   new Tier("low","入门档",low,pity[0],List.of(new Prize(400,jl*10000,true),new Prize(1600,10000,false),new Prize(2000,5000,false),new Prize(1500,0,false),new Prize(2500,-5000,false),new Prize(2000,-10000,false))),
   new Tier("medium","中等档",mid,pity[1],List.of(new Prize(50,jm*10000,true),new Prize(450,40000,false),new Prize(2000,10000,false),new Prize(1500,0,false),new Prize(3000,-5000,false),new Prize(3000,-10000,false))),
   new Tier("high","高等档",high,pity[2],List.of(new Prize(5,jh*10000,true),new Prize(95,150000,false),new Prize(1400,20000,false),new Prize(1500,0,false),new Prize(2500,-5000,false),new Prize(4500,-10000,false))),
   new Tier("extreme","极高风险档",top,0,List.of(new Prize(1,jt*10000,true),new Prize(49,400000,false),new Prize(950,40000,false),new Prize(1000,0,false),new Prize(2000,-7500,false),new Prize(6000,-10000,false)))
  );
 }
 public static Tier find(String id){return tiers().stream().filter(t->t.id.equals(id)).findFirst().orElseThrow(()->new IllegalArgumentException("请选择有效抽奖档位"));}
}
