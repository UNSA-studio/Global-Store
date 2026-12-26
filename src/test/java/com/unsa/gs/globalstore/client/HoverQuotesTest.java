package com.unsa.gs.globalstore.client;

import com.unsa.gs.globalstore.economy.ItemQuote;
import com.unsa.gs.globalstore.economy.MarketBill;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HoverQuotesTest {
    private final HoverQuotes cache = new HoverQuotes();
    private final ItemQuote price = new ItemQuote(ItemQuote.Kind.MARKET, 12500, 10000, 40, 5, 30, 0);

    @Test void framesDoNotGenerateRequestsAndQuotesRefresh() {
        long first = cache.request("one",0);
        assertTrue(first > 0);
        for (int i = 1; i <= 180; i++) assertEquals(0, cache.request("one", i));
        cache.accept(first,price,181);
        assertEquals(0,cache.request("one",1180));
        assertTrue(cache.request("one",1181)>first);
        assertSame(price,cache.get("one",1181));
        assertNull(cache.get("one",3181));
    }
    @Test void rapidHoverAndReorderedRepliesDoNotCrossItems() {
        long first = cache.request("one",0);
        assertEquals(0,cache.request("two",60));
        long second = cache.request("two",140);
        cache.accept(second,ItemQuote.status(ItemQuote.Kind.CLOSED),160);
        cache.accept(first,price,180);
        assertEquals(ItemQuote.Kind.CLOSED,cache.get("two",190).kind());
        assertSame(price,cache.get("one",190));
    }
    @Test void oldServerCannotPopulateNewServerCache() {
        long before=cache.request("one",0);
        cache.clear();
        long after=cache.request("one",1);
        assertNotEquals(before,after);
        cache.accept(before,price,2);
        assertNull(cache.get("one",3));
    }
    @Test void lostReplyRetriesAndLateReplyIsDropped() {
        long lost=cache.request("one",0);
        long retry=cache.request("one",3001);
        assertTrue(retry>lost);
        cache.accept(lost,price,3002);
        assertNull(cache.get("one",3002));
        cache.accept(retry,price,3003);
        assertSame(price,cache.get("one",3003));
    }
    @Test void baseAndAskAreNotInterchangeable() {
        assertEquals(13125,price.payment(1));
        assertEquals(7000,price.payout(1));
    }
    @Test void stackUsesOneTaxCalculationInsteadOfRoundedUnits() {
        ItemQuote small = new ItemQuote(ItemQuote.Kind.MARKET,250,133,64,5,30,0);
        assertEquals(16800,small.payment(64));
        assertEquals(MarketBill.of(133,64,30,false).net(),small.payout(64));
        assertNotEquals(64*small.payment(1),small.payment(64));
        assertNotEquals(64*small.payout(1),small.payout(64));
    }
}
