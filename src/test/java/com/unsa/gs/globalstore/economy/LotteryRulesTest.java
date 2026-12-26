package com.unsa.gs.globalstore.economy;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class LotteryRulesTest {
 @Test void tiersHaveProgressivePricesAndLosses(){var tiers=LotteryRules.defaults();assertEquals(4,tiers.size());long cost=0,maximum=0;int loss=0;for(var t:tiers){assertTrue(t.cost()>cost);assertTrue(t.maxNet()>maximum);assertTrue(t.lossChance()>loss);cost=t.cost();maximum=t.maxNet();loss=t.lossChance();assertEquals(10000,t.prizes().stream().mapToInt(LotteryRules.Prize::chance).sum());}}
 @Test void probabilitiesMatchSettlementExhaustively(){for(var t:LotteryRules.defaults()){long losses=0;for(int roll=0;roll<10000;roll++){long result=t.net(roll,0);if(result<0)losses++;assertTrue(result>=-t.cost());assertTrue(result<=t.maxNet());}assertEquals(t.lossChance(),losses);}}
 @Test void highTiersPityStartsBeyondOneHundred(){var ts=LotteryRules.defaults();assertTrue(ts.get(1).pity()>100);assertTrue(ts.get(2).pity()>100);assertEquals(0,ts.get(3).pity());}
 @Test void maximumTierNeverGuaranteesAWin(){var top=LotteryRules.defaults().get(3);assertEquals(-top.cost(),top.net(9999,0));assertEquals(-top.cost(),top.net(9999,100000));}
 @Test void pityBelongsToEachPlayerAndTier(){var low=LotteryRules.defaults().get(0);Map<String,Integer> a=new HashMap<>(),b=new HashMap<>();a.put(low.id(),low.pity()-1);assertTrue(low.net(9999,a.get(low.id()))>0);assertTrue(low.net(9999,b.getOrDefault(low.id(),0))<0);var mid=LotteryRules.defaults().get(1);assertTrue(mid.net(9999,a.getOrDefault(mid.id(),0))<0);}
 @Test void oddsAreNotSilentlyInvalid(){assertThrows(IllegalArgumentException.class,()->new LotteryRules.Tier("bad","bad",10,0,List.of(new LotteryRules.Prize(1,1,false))));assertThrows(IllegalArgumentException.class,()->LotteryRules.defaults().get(0).net(10000,0));}
}
