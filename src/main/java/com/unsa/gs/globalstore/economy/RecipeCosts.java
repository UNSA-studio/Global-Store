package com.unsa.gs.globalstore.economy;

import java.math.BigInteger;
import java.util.*;

/** One slot = alternatives, different slots = cumulative costs. Fluids and chemicals are priced per 1,000 units. */
final class RecipeCosts {
    static final int SCALE = 1000;
    static final int CERTAIN = 1_000_000;
    static final long MAX_UNIT = Money.MAX / 8192;
    record Route(String recipe, String machine, long heat, String result, int count, int probability,
                 List<Map<String,Integer>> ingredients, String note) {
        Route {
            if (ingredients.isEmpty() || ingredients.stream().anyMatch(Map::isEmpty) || count <= 0 ||
                probability < 1 || probability > CERTAIN || heat < 0 || heat > MAX_UNIT)
                throw new IllegalArgumentException("数量、概率或原料不完整");
            for (var slot : ingredients) for (int n : slot.values()) if(n <= 0) throw new IllegalArgumentException("原料数量无效");
            ingredients = List.copyOf(ingredients);
        }
    }
    static int probability(double p) {
        if (!Double.isFinite(p) || p <= 0 || p > 1 || p * CERTAIN < 1) throw new IllegalArgumentException("主产物概率不可用");
        return (int)Math.round(p * CERTAIN);
    }
    static boolean bulk(String id) { return id.startsWith("fluid:") || id.startsWith("chemical:"); }
    static int scale(String id) { return bulk(id) ? SCALE : 1; }
    static long weighted(String id, long value, long count) {
        long factor = SCALE / scale(id);
        return value <= 0 || count <= 0 || value > Long.MAX_VALUE / factor / count ? Long.MAX_VALUE : value * factor * count;
    }
    static Map.Entry<String,Integer> cheapest(Map<String,Integer> slot, Map<String,Long> costs) {
        Map.Entry<String,Integer> best=null;
        long min=Long.MAX_VALUE;
        for (var option:slot.entrySet()) {
            long cost=weighted(option.getKey(),costs.getOrDefault(option.getKey(),0L),option.getValue());
            if (cost<min) {best=option;min=cost;}
        }
        return best;
    }
    static long unit(Route r, Map<String,Long> costs) {
        long sum=r.heat*SCALE;
        for(var slot:r.ingredients) {
            var item=cheapest(slot,costs);
            if(item==null)return 0;
            long extra=weighted(item.getKey(),costs.get(item.getKey()),item.getValue());
            if(extra>Long.MAX_VALUE-sum)return 0;
            sum+=extra;
        }
        long divisor=(long)r.count*(SCALE/scale(r.result));
        if (r.probability==CERTAIN) return Math.ceilDiv(sum,divisor);
        BigInteger d=BigInteger.valueOf(divisor).multiply(BigInteger.valueOf(r.probability));
        BigInteger expected=BigInteger.valueOf(sum).multiply(BigInteger.valueOf(CERTAIN)).add(d).subtract(BigInteger.ONE).divide(d);
        return expected.bitLength()>62?0:expected.longValue();
    }

    static boolean solve(List<Route> routes,Map<String,Long> costs,Map<String,Route> chosen,Set<String> pinned) {
        Map<String,List<Integer>> uses=new HashMap<>();
        Deque<Integer> queue=new ArrayDeque<>();BitSet queued=new BitSet();
        for(int i=0;i<routes.size();i++) {
            queue.add(i);queued.set(i);
            for(var slot:routes.get(i).ingredients)for(String id:slot.keySet())uses.computeIfAbsent(id,k->new ArrayList<>()).add(i);
        }
        long budget=512L*routes.size();
        while(!queue.isEmpty()&&budget-->0) {
            int index=queue.remove();queued.clear(index);Route r=routes.get(index);
            if(pinned.contains(r.result))continue;
            long n=unit(r,costs);
            if(n<=0||n>MAX_UNIT||n>=costs.getOrDefault(r.result,Long.MAX_VALUE))continue;
            costs.put(r.result,n);chosen.put(r.result,r);
            for(int next:uses.getOrDefault(r.result,List.of()))if(!queued.get(next)){queued.set(next);queue.add(next);}
        }
        return queue.isEmpty();
    }
}