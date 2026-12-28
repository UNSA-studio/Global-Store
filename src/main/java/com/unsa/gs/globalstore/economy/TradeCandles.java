package com.unsa.gs.globalstore.economy;

import com.unsa.gs.globalstore.economy.EconomyData.*;

/** OHLCV of executions only. Missing buckets remain missing, never invented quote candles. */
public final class TradeCandles {
    private TradeCandles() {}

    static void prepare(Company c, int period, int limit) {
        if (period < 1 || limit < 1) throw new IllegalArgumentException("Invalid candle interval");
        if (c.tradeHistoryVersion != 1 || c.candlePeriod != 0 && c.candlePeriod != period) {
            c.archivedCandles.addAll(c.candles);
            while(c.archivedCandles.size()>240)c.archivedCandles.remove(0);
            c.candles.clear();
        }
        c.tradeHistoryVersion=1;
        c.candlePeriod=period;
        while(c.candles.size()>limit)c.candles.remove(0);
    }

    /** Empty bucket marker: keeps time continuity for the market clock, but carries zero volume so charts never plot it as a fill. */
    public static void mark(Company c, long price, long time, int period, int limit) {
        if (price < 1 || time < 0) throw new IllegalArgumentException("Invalid market mark");
        prepare(c, period, limit);
        long bucket = Math.floorDiv(time, period * 1000L) * period * 1000L;
        Candle bar = c.candles.isEmpty() ? null : c.candles.get(c.candles.size() - 1);
        if (bar != null && bar.time > bucket) throw new IllegalArgumentException("Out-of-order market mark");
        if (bar != null && bar.time == bucket) return; // keep execution OHLCV untouched
        bar = new Candle();
        bar.time = bucket; bar.open = bar.high = bar.low = bar.close = price; bar.volume = 0;
        c.candles.add(bar);
        while (c.candles.size() > limit) c.candles.remove(0);
    }
    public static void record(Company c, long open, long high, long low, long close, long volume, long time, int period, int limit) {
        if(volume<=0 || time<0 || low<=0 || low>Math.min(open,close) || high<Math.max(open,close))
            throw new IllegalArgumentException("Invalid execution candle");
        prepare(c,period,limit);
        long bucket=Math.floorDiv(time,period*1000L)*period*1000L;
        Candle bar=c.candles.isEmpty()?null:c.candles.get(c.candles.size()-1);
        if(bar!=null && bucket<bar.time)throw new IllegalArgumentException("Out-of-order execution");
        if(bar==null || bar.time<bucket){
            bar=new Candle();bar.time=bucket;bar.open=open;bar.high=high;bar.low=low;
            c.candles.add(bar);
        }
        bar.high=Math.max(bar.high,high);bar.low=Math.min(bar.low,low);bar.close=close;
        bar.volume=Math.addExact(bar.volume,volume);
        while(c.candles.size()>limit)c.candles.remove(0);
    }
}
