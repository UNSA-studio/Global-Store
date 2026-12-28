package com.unsa.gs.globalstore.gui;

import com.unsa.gs.globalstore.network.MarketView.CandleView;
import java.util.*;

public final class CandleSeries {
    private CandleSeries() {}
    public static List<CandleView> aggregate(List<CandleView> input, int seconds) {
        if(seconds<1)throw new IllegalArgumentException();
        TreeMap<Long,CandleView> out=new TreeMap<>();
        input.stream().sorted(Comparator.comparingLong(b->b.time)).forEach(b->{
            if(b.volume<=0||b.low<=0||b.high<Math.max(b.open,b.close)||b.low>Math.min(b.open,b.close))return;
            long time=Math.floorDiv(b.time,seconds*1000L)*seconds*1000L;
            CandleView bar=out.get(time);
            if(bar==null){bar=new CandleView();bar.time=time;bar.open=b.open;bar.high=b.high;bar.low=b.low;out.put(time,bar);}
            bar.high=Math.max(bar.high,b.high);bar.low=Math.min(bar.low,b.low);bar.close=b.close;bar.volume=Math.addExact(bar.volume,b.volume);
        });
        return new ArrayList<>(out.values());
    }
    public static int slot(long timestamp,long start,int seconds) {
        return Math.toIntExact(Math.floorDiv(timestamp-start,seconds*1000L));
    }
}
