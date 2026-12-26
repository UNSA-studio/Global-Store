package com.unsa.gs.globalstore.economy;

/** Public, read-only price fields. All prices use the market's milli-CC unit. */
public record ItemQuote(Kind kind, long ask, long base, long stock, int buyTax, int sellTax, long special) {
    public enum Kind { MARKET, BLACK, CLOSED, UNLISTED, UNPRICED }

    public static ItemQuote status(Kind kind) {
        return new ItemQuote(kind, 0, 0, 0, 0, 0, 0);
    }

    public long payment(int count) {
        return MarketBill.of(ask, count, buyTax, true).net();
    }

    public long payout(int count) {
        // The market buys back at the base, not the dynamic retail ask.
        return MarketBill.of(base, count, sellTax, false).net();
    }
}
