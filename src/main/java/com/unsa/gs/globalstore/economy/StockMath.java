package com.unsa.gs.globalstore.economy;
import java.math.BigInteger;
/** Exact bounded financial arithmetic; no floating point monetary balances. */
public final class StockMath {
 private StockMath(){}
 public static long scale(long amount,long numerator,long denominator){if(denominator<=0)throw new IllegalArgumentException();BigInteger n=BigInteger.valueOf(amount).multiply(BigInteger.valueOf(numerator)).divide(BigInteger.valueOf(denominator));return n.max(BigInteger.valueOf(-Money.MAX)).min(BigInteger.valueOf(Money.MAX)).longValueExact();}
 public static long positiveAdd(long a,long b){return Math.min(Money.MAX,Math.addExact(a,b));}
 public static long clamp(long n,long lo,long hi){return Math.max(lo,Math.min(hi,n));}
}
