package com.unsa.gs.globalstore.economy;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class MoneyTest {
 @Test void denominationsFitAndConserve(){for(long face:new long[]{1,100,100000,1000000000L,100000000000L}){long total=Money.multiply(face,64);assertEquals(0,Money.subtract(total,Money.multiply(face,64)));}}
 @Test void neverAcceptNegativeOrOverflow(){assertThrows(IllegalArgumentException.class,()->Money.add(-1,1));assertThrows(IllegalArgumentException.class,()->Money.subtract(0,1));assertThrows(IllegalArgumentException.class,()->Money.add(Money.MAX,1));assertThrows(RuntimeException.class,()->Money.multiply(Money.MAX,4096));}
 @Test void moneyRoundingNeverPaysMoreThanPurchase(){for(long price:new long[]{1,250,1000,50000,450000,100000000000000L})for(int n:new int[]{1,2,9,10,64,1024}){if(price<=Money.MAX/n)assertTrue(Money.proceeds(price,n)<=Money.cost(price,n));}}
 @Test void marketRoundTripCannotProfit(){long diamond=50000,block=diamond*9;for(int n:new int[]{1,9,64})assertTrue(Money.proceeds(diamond*60/100,n*9)<=Money.cost(block,n));}
 @Test void cooldownPersistsAndCaps(){assertEquals(300000,Money.cooldown(1));assertEquals(900000,Money.cooldown(2));assertEquals(1500000,Money.cooldown(3));assertEquals(172800000L,Money.cooldown(1000));}
 @Test void lotteryNetNotPayout(){assertEquals(10,Money.lotteryNet(0,10,0));assertEquals(5,Money.lotteryNet(10,10,0));assertEquals(0,Money.lotteryNet(30,10,0));assertEquals(-5,Money.lotteryNet(50,10,0));assertEquals(-10,Money.lotteryNet(70,10,0));}
 @Test void tenthDrawIsGuaranteedForThatPlayerOnly(){assertEquals(5,Money.lotteryNet(99,10,9));assertEquals(-10,Money.lotteryNet(99,10,0));assertEquals(-10,Money.lotteryNet(99,10,8));}
 @Test void rejectInvalidQuantities(){assertThrows(IllegalArgumentException.class,()->Money.cost(1,0));assertThrows(IllegalArgumentException.class,()->Money.proceeds(1,-1));assertThrows(IllegalArgumentException.class,()->Money.cost(1,4097));}
}
