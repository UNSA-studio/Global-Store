package com.unsa.gs.globalstore.economy;
public final class Money {
    private Money() {}
    public static final long MAX = 9_000_000_000_000_000L;
    public static long checked(long n) { if(n<0 || n>MAX) throw new IllegalArgumentException("金额超出安全范围"); return n; }
    public static long add(long a,long b) { checked(a);checked(b);return checked(Math.addExact(a,b)); }
    public static long subtract(long a,long b) {checked(a);checked(b);if(b>a)throw new IllegalArgumentException("余额不足");return a-b;}
    public static long multiply(long a,long b) {checked(a);checked(b);return checked(Math.multiplyExact(a,b));}
    public static long cost(long micro,int quantity) { if(quantity<1 || quantity>4096)throw new IllegalArgumentException("数量应为1～4096"); return (multiply(micro,quantity)+999)/1000; }
    public static long proceeds(long micro,int quantity) {if(quantity<1 || quantity>4096)throw new IllegalArgumentException("数量应为1～4096");return multiply(micro,quantity)/1000;}
    public static long cooldown(int strikes) {return Math.min(2880L,5L+10L*Math.max(0,strikes-1))*60_000L;}
    public static long lotteryNet(int dice,long bet, int failures) {
        if(dice<0 || dice>=100 || bet<2 || bet>1_000_000) throw new IllegalArgumentException();
        if(failures>=9)return bet/2;
        if(dice<10)return bet; if(dice<30)return bet/2;if(dice<50)return 0; if(dice<70)return -bet/2;return -bet;
    }
}
