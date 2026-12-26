package com.unsa.gs.globalstore.economy;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
class MarketBillTest {
 @Test void recycleIsIndependent(){assertEquals(4500,MarketBill.recycle(10000));}
 @Test void sellOnce(){var b=MarketBill.of(10000,10,30,false);assertEquals(30000,b.tax());assertEquals(70000,b.net());}
 @Test void buyAndCarry(){var b=MarketBill.of(250,1,5,true);assertEquals(263,b.net());assertEquals(new MarketBill.Wallet(0,737),b.settle(1,0));}
 @Test void changeAccumulates(){var b=MarketBill.of(250,1,30,false);var w=new MarketBill.Wallet(0,0);for(int i=0;i<40;i++)w=b.settle(w.coins(),w.change());assertEquals(new MarketBill.Wallet(7,0),w);}
 @Test void neverGiveAwayItems(){assertThrows(IllegalArgumentException.class,()->MarketBill.of(1,1,30,false).settle(0,0));assertThrows(IllegalArgumentException.class,()->MarketBill.of(250,1,5,true).settle(0,262));}
 @Test void formatting(){assertEquals("<0.1",MarketBill.show(1));assertEquals("10.0",MarketBill.show(10000));assertEquals("0.3",MarketBill.show(250));}
 @Test void limits(){assertThrows(IllegalArgumentException.class,()->MarketBill.of(10,4097,5,true));assertThrows(IllegalArgumentException.class,()->MarketBill.of(10,1,100,true));assertThrows(IllegalArgumentException.class,()->MarketBill.of(1000,1,0,false).settle(Money.MAX,0));}
 @Test void quoteTracksTaxes(){assertNotEquals(MarketBill.key(100,5,30),MarketBill.key(100,6,30));}
}
