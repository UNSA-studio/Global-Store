package com.unsa.gs.globalstore.gui;
import com.unsa.gs.globalstore.network.MarketView.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
public final class CandleChart {
 private static String number(long n){return n>=100000000?String.format(Locale.ROOT,"%.1f亿",n/1e8):n>=10000?String.format(Locale.ROOT,"%.1f万",n/1e4):Long.toString(n);}
 private static String time(long n){return DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(n).atZone(ZoneId.systemDefault()));}
 public static void render(GuiGraphics g,Font f,int x,int y,Row r,int mx,int my,boolean tooltips){
  g.fill(x,y,x+302,y+180,0xFF142330);g.drawString(f,"真实K线 · 红涨绿跌 · 成交量",x+7,y+7,0xFFA6BCC9,false);
  List<CandleView> bars=r.candles;if(bars==null||bars.isEmpty()){g.drawString(f,"暂无历史；等待服务端采样，不生成假走势",x+8,y+60,0xFFFFD185,false);return;}
  int n=bars.size(),px=x+8,py=y+27,pw=240,ph=104;long min=bars.stream().mapToLong(c->c.low).min().orElse(1),max=bars.stream().mapToLong(c->c.high).max().orElse(min+1),vol=bars.stream().mapToLong(c->c.volume).max().orElse(1);long padding=Math.max(1,(max-min)/12);double lo=Math.max(0,min-padding),hi=max+padding,range=Math.max(1,hi-lo);
  for(int i=0;i<4;i++){int gy=py+i*ph/3;g.fill(px,gy,px+pw,gy+1,0xFF294252);g.drawString(f,number((long)(hi-range*i/3)),px+pw+4,gy-3,0xFFA6BCC9,false);}
  int hovered=-1;for(int i=0;i<n;i++){CandleView b=bars.get(i);int cx=px+(int)((i+0.5)*pw/n);int highY=py+(int)((hi-b.high)/range*ph),lowY=py+(int)((hi-b.low)/range*ph),openY=py+(int)((hi-b.open)/range*ph),closeY=py+(int)((hi-b.close)/range*ph);int color=b.close>=b.open?0xFFFF7979:0xFF5EE0BF;int half=Math.max(1,Math.min(3,pw/n/3));g.fill(cx,highY,cx+1,lowY+1,color);g.fill(cx-half,Math.min(openY,closeY),cx+half+1,Math.max(Math.min(openY,closeY)+1,Math.max(openY,closeY)),color);int vh=(int)(b.volume*22.0/Math.max(1,vol));g.fill(cx-half,py+ph+28-vh,cx+half+1,py+ph+28,color);if(mx>=cx-pw/n/2&&mx<cx+Math.max(2,pw/n/2)&&my>=py&&my<py+ph+30)hovered=i;}
  g.drawString(f,time(bars.get(0).time),px,y+166,0xFFA6BCC9,false);g.drawString(f,time(bars.get(n-1).time),px+pw-30,y+166,0xFFA6BCC9,false);
  if(hovered>=0&&tooltips){CandleView b=bars.get(hovered);List<net.minecraft.util.FormattedCharSequence> lines=f.split(Component.literal(time(b.time)+"  开 "+b.open+" 高 "+b.high+"\n低 "+b.low+" 收 "+b.close+" CC\n成交 "+b.volume+" 股"),180);g.renderTooltip(f,lines,mx,my);}
 }
}
