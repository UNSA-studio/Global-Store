package com.unsa.gs.globalstore.economy;
import org.junit.jupiter.api.Test;
import com.unsa.gs.globalstore.economy.EconomyData.*;
import static org.junit.jupiter.api.Assertions.*;
class StockRulesTest {
 @Test void candlesRecordActualOhlcv(){Company c=new Company();c.price=100;StockEngine.observe(c,2,1000,60,120);c.price=120;StockEngine.observe(c,3,2000,60,120);c.price=90;StockEngine.observe(c,4,3000,60,120);assertEquals(1,c.candles.size());Candle b=c.candles.get(0);assertEquals(100,b.open);assertEquals(120,b.high);assertEquals(90,b.low);assertEquals(90,b.close);assertEquals(9,b.volume);StockEngine.observe(c,0,60000,60,120);assertEquals(2,c.candles.size());assertEquals(0,c.candles.get(1).volume);}
 @Test void noFabricatedPastCandlesAndHistoryIsBounded(){Company c=new Company();for(int i=0;i<10;i++)StockEngine.observe(c,0,i*60000L,60,3);assertEquals(3,c.candles.size());StockEngine.observe(c,0,99999999999L,60,3);assertEquals(3,c.candles.size());}
 @Test void candlePeriodChangesClearIncompatibleBars(){Company c=new Company();StockEngine.observe(c,0,0,60,20);StockEngine.observe(c,0,120000,120,20);assertEquals(1,c.candles.size());assertEquals(120,c.candlePeriod);}
 @Test void aiCannotCreateMoneyOrShortSell(){Company c=new Company();c.symbol="TEST";c.price=25000;c.total=c.available=100;Bot b=new Bot();b.cash=200000;long total=b.cash;assertFalse(AiTraders.tradeStock(b,c,9,true,500));assertEquals(total,b.cash);assertFalse(AiTraders.tradeStock(b,c,1,false,500));assertTrue(AiTraders.tradeStock(b,c,4,true,500));assertEquals(96,c.available);assertEquals(4L,b.stocks.get("TEST").longValue());assertEquals(total,b.cash+c.exchangeCash);assertTrue(AiTraders.tradeStock(b,c,4,false,500));assertTrue(b.cash<total);assertEquals(total,b.cash+c.exchangeCash);assertEquals(100,c.available);assertFalse(b.stocks.containsKey("TEST"));}
 @Test void allSpreadsStayBelowBuyPrice(){for(long p:new long[]{1,2,100,25000,1000000000})for(int bp:new int[]{0,10,500,5000})assertTrue(StockEngine.sellPrice(p,bp)<=p);}
}
