package com.unsa.gs.globalstore.gui;

import com.google.gson.Gson;
import com.unsa.gs.globalstore.economy.MarketBill;

import com.unsa.gs.globalstore.network.MarketView.Row;
import com.unsa.gs.globalstore.network.MarketView.View;
import com.unsa.gs.globalstore.network.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.Consumer;

/** Fixed-size native Minecraft interface. Lists and outcomes always come from the server. */
public final class MarketScreen extends Screen {
 private static final int W=380,H=270,BG=0xFF101B26,PANEL=0xFF172634,SOFT=0xFF203444,TEXT=0xFFE6F1F5,MUTED=0xFFA6BCC9,ACCENT=0xFF5EE0BF,GOLD=0xFFFFD185,RED=0xFFFF9494;
 private static final String[] IDS={"market","black","recycle","bank","lottery","stock","settings"},LABELS={"市场","黑市","回收","银行","抽奖","股票","设置"};
 private int left,top,tab=0,page=0;private String selected="",searchValue="",status="连接服务端…",token="";private boolean good=true,pending=false,modal=false,showResult=false,initial=true,chart=false,report=false;private long quoteRefreshAt;private int reportScroll;private String pendingAction="";private final ClientPreferences prefs=ClientPreferences.current();
 private long sequence,queryAt=0,requestAt=0,lotteryUntil=0,openedAt=0;
 private View view;private EditBox search,quantity,symbol,company,issue;
 private final List<Button> actions=new ArrayList<>();private Button previous,next;
 public MarketScreen(){super(Component.translatable("gui.globalstore.market"));}
 @Override protected void init(){left=(width-W)/2;top=(height-H)/2;build();if(initial){initial=false;openedAt=System.currentTimeMillis();send("open","",0,"",false);}else query();}
 private void button(String text,int x,int y,int w,Consumer<Button> fn){Button b=Button.builder(Component.literal(text),fn::accept).bounds(left+x,top+y,w,18).build();addRenderableWidget(b);}
 private void action(String text,int x,int y,int w,Consumer<Button> fn){Button b=Button.builder(Component.literal(text),fn::accept).bounds(left+x,top+y,w,18).build();actions.add(b);addRenderableWidget(b);}
 private EditBox input(String hint,int x,int y,int w,String value,int max){EditBox box=new EditBox(font,left+x,top+y,w,17,Component.literal(hint));box.setMaxLength(max);box.setHint(Component.literal(hint));box.setValue(value);addRenderableWidget(box);return box;}
 private void build(){
  String count=quantity==null?"1":quantity.getValue();clearWidgets();actions.clear();previous=next=null;
  left=(width-(tab==0?318:W))/2;top=(height-(tab==0?234:H))/2;
  if(tab==0){desk(count.length()>4?"1":count);return;}
  for(int i=0;i<IDS.length;i++){final int t=i;button(LABELS[i],8,43+i*26,47,b->{tab=t;sheet=0;filter=sort=0;page=0;selected="";modal=false;chart=false;report=false;searchValue="";view=null;status="读取"+LABELS[t]+"…";queryAt=0;build();query();});}
  if(chart||report){button("返回股票列表",242,227,119,b->{chart=false;report=false;build();});return;}
  if(modal){symbol=input("公司代码 2-8位",90,88,193,"",8);company=input("公司名称",90,118,193,"",24);issue=input("发行价 CC",90,148,193,"100",7);action("确认实缴并发行",90,186,120,b->{try{send("company",symbol.getValue(),Long.parseLong(issue.getValue()),company.getValue(),true);}catch(NumberFormatException ex){feedback("发行价请输入整数",false);}});button("返回",218,186,65,b->{modal=false;build();});return;}
  search=input("搜索名称 / 模组 / ID",65,43,167,searchValue,64);search.setResponder(s->{searchValue=s;page=0;selected="";queryAt=System.currentTimeMillis()+250;});
  previous=Button.builder(Component.literal("上一页"),b->{if(page>0){page--;selected="";query();}}).bounds(left+65,top+229,52,17).build();addRenderableWidget(previous);
  next=Button.builder(Component.literal("下一页"),b->{if(view!=null && page+1<view.pages){page++;selected="";query();}}).bounds(left+180,top+229,52,17).build();addRenderableWidget(next);
  quantity=input(tab==6?"设置值":"数量",246,142,114,count,tab==6?10:4);quantity.visible=tab!=4;quantity.active=tab!=4;search.visible=tab!=4;search.active=tab!=4;quantity.setFilter(s->s.isEmpty()||s.matches(tab==6?"[0-9]{1,10}":"[0-9]{1,4}"));
  switch(tab){
   case 0->{action("买入",246,170,55,b->trade("buy"));action("卖出",305,170,55,b->trade("sell"));}
   case 1->action("购买 / 抢购",246,170,114,b->{Row r=selected();if(r!=null)trade(r.kind.equals("special")?"special_buy":"black_buy");});
   case 2->action("确认回收",246,170,114,b->trade("recycle"));
   case 3->{action("铸造所选硬币",246,166,114,b->trade("mint"));action("信用 +1",246,189,55,b->send("credit","",1,"",true));action("信用 +10",305,189,55,b->send("credit","",10,"",true));action("申请合格证明",246,212,114,b->send("certify","",0,"",true));}
   case 4->action("确认本档下注",246,170,114,b->{Row r=selected();if(r==null){feedback("先选档位并查看费用与概率",false);return;}showResult=false;lotteryUntil=System.currentTimeMillis()+(prefs.animations?1600:0);send("lottery",r.id,0,r.id+":"+(r.ask/1000),true);});
   case 5->{action("买入股票",246,168,114,b->trade("stock_buy"));action("卖出股票",246,190,114,b->trade("stock_sell"));action("K线",246,212,54,b->{if(selected()==null){feedback("请先选公司",false);return;}chart=true;build();});action("公司财报",304,212,56,b->{if(selected()==null){feedback("请先选公司",false);return;}reportScroll=0;report=true;build();});button("创办公司",8,229,47,b->{modal=true;build();});}
   case 6->{action("切换 / 保存设置",246,170,114,b->{Row r=selected();if(r==null){feedback("先选择设置项",false);return;}if(view==null||!view.admin){feedback("只有管理员可修改经济参数；本地动效所有人可改",false);return;}try{send("setting",r.id,r.toggle?(r.ask==0?1:0):Long.parseLong(quantity.getValue()),"",true);}catch(NumberFormatException e){feedback("请填写范围内整数",false);}});button("动效",246,198,55,b->{prefs.animations=!prefs.animations;try{prefs.save();feedback("本地动效已"+(prefs.animations?"启用":"关闭"),true);}catch(IllegalArgumentException e){feedback(e.getMessage(),false);}});button("图表提示",305,198,55,b->{prefs.chartTooltips=!prefs.chartTooltips;try{prefs.save();feedback("图表提示已"+(prefs.chartTooltips?"启用":"关闭"),true);}catch(IllegalArgumentException e){feedback(e.getMessage(),false);}});
    button(tooltipToggle(),246,222,114,b->{
     prefs.marketTooltips=!prefs.marketTooltips;
     try {prefs.save();b.setMessage(Component.literal(tooltipToggle()));feedback(tooltipToggle(),true);}
     catch(IllegalArgumentException ex){prefs.marketTooltips=!prefs.marketTooltips;feedback(ex.getMessage(),false);}
    });
   }
  }
 }
 private Row selected(){if(view==null)return null;return view.rows.stream().filter(r->r.id.equals(selected)).findFirst().orElse(null);}
 private void trade(String action){Row row=selected();if(row==null){feedback("请先选择左侧条目",false);return;}try{int n=Integer.parseInt(quantity.getValue());if(n<1||n>4096)throw new NumberFormatException();send(action,row.id,n,action.startsWith("stock_")?row.quote:"",true);}catch(NumberFormatException ex){feedback("数量请输入1～4096的整数",false);}}
 private void send(String action,String target,long value,String extra,boolean mutation){if(mutation && pending)return;if(!action.equals("open") && token.isEmpty()){feedback("尚未连接，请稍候",false);return;}if(mutation){pendingAction=action;pending=true;requestAt=System.currentTimeMillis();status="服务端正在确认…";}PacketDistributor.sendToServer(new GuiActionPacket(token,++sequence,action,target,value,extra));}
 private void query(){if(!token.isEmpty())send("query",IDS[tab],page,tab==0?filter+""+sort+":"+searchValue:searchValue,false);}
 public void receive(String json){
  try{View v=new Gson().fromJson(json,View.class);if(v==null||v.rows==null||v.token==null)return;boolean first=token.isEmpty();token=v.token;sequence=Math.max(sequence,v.sequence);
   if(!v.tab.equals(IDS[tab])){if(!v.message.isEmpty()){feedback(v.message,v.success);pending=false;}if(first)query();return;}view=v;page=v.page;if(tab==0&&!v.rows.isEmpty()&&first)selected=v.rows.get(0).id;if(!selected.isEmpty() && selected()==null)selected="";
   if(!v.message.isEmpty()){feedback(v.message,v.success);pending=false;if(pendingAction.equals("lottery")){showResult=v.success;if(!v.success)lotteryUntil=0;}pendingAction="";if(modal&&v.success){modal=false;build();}}
   else if(first){status="选商品，核对税后金额再下单";}
  }catch(RuntimeException ex){feedback("无法解析服务端数据，请确认客户端与服务端版本一致",false);pending=false;}
 }
 private void feedback(String text,boolean ok){status=text;good=ok;}
 @Override public void tick(){long now=System.currentTimeMillis();if(tab==0&&sheet==0&&view!=null&&!pending&&queryAt==0&&now>=quoteRefreshAt){quoteRefreshAt=now+6000;query();}if(tab==5&&!token.isEmpty()&&!pending&&!modal&&now>=quoteRefreshAt){quoteRefreshAt=now+2000;query();}if(queryAt>0&&now>=queryAt){queryAt=0;query();}if(token.isEmpty()&&now-openedAt>5000){openedAt=now;send("open","",0,"",false);status="正在重新连接服务端…";}if(pending&&now-requestAt>8000){pending=false;feedback("响应超时，请检查服务端；不会自动重复扣款",false);query();}for(Button b:actions)b.active=!pending && (tab!=4||now>=lotteryUntil) && !token.isEmpty();if(previous!=null){previous.visible=tab!=4&&!modal&&!chart&&!report;previous.active=page>0;}if(next!=null){next.visible=tab!=4&&!modal&&!chart&&!report;next.active=view!=null&&page+1<view.pages;}}
 private void label(GuiGraphics g,String s,int x,int y,int color){g.drawString(font,s,left+x,top+y,color,false);}
 private String clip(String s,int width){if(s==null)return "";return font.width(s)>width?font.plainSubstrByWidth(s,Math.max(0,width-9))+"…":s;}
 private String price(long milli){return MarketBill.show(milli)+" CC";}
 private void wrapped(GuiGraphics g,String text,int x,int y,int w,int color){int row=0;for(var line:font.split(Component.literal(text),w)){g.drawString(font,line,left+x,top+y+row*11,color,false);row++;}}
 @Override public void render(GuiGraphics g,int mx,int my,float pt){
  if(tab==0){drawDesk(g,mx,my,pt);return;}
  g.fill(0,0,width,height,0xA010141C);g.fill(left+2,top+3,left+W+2,top+H+3,0x66000000);g.fill(left,top,left+W,top+H,BG);g.fill(left,top,left+3,top+H,ACCENT);
  label(g,"GLOBAL STORE",12,10,TEXT);label(g,tab==6&&view!=null?(view.aiEnabled?"AI "+view.aiCount+"名 · "+view.aiTrades+"笔成交":"AI 已关闭"):"全球交易终端",12,23,MUTED);
  String bal=view==null?"连接中":MarketBill.balance(view.balance,view.change)+" CC";g.drawString(font,bal,left+W-12-font.width(bal),top+12,GOLD,false);
  if(view!=null)g.drawString(font,"信用 "+view.credit+"  |  "+(view.certified?"已认证":"未认证"),left+W-12-font.width("信用 "+view.credit+"  |  "+(view.certified?"已认证":"未认证")),top+25,MUTED,false);
  g.fill(left+61,top+38,left+238,top+248,PANEL);g.fill(left+241,top+38,left+371,top+248,PANEL);
  for(int i=0;i<7;i++)if(i==tab)g.fill(left+6,top+41+i*26,left+8,top+63+i*26,ACCENT);
  if(report){g.fill(left+63,top+39,left+371,top+247,PANEL);Row r=selected();if(r!=null){label(g,clip(r.name+" · 经营财报（滚轮翻阅）",290),70,44,TEXT);java.util.List<net.minecraft.util.FormattedCharSequence> lines=new java.util.ArrayList<>();for(String line:r.details)lines.addAll(font.split(Component.literal(line),288));reportScroll=Math.max(0,Math.min(reportScroll,Math.max(0,lines.size()-15)));for(int i=reportScroll;i<Math.min(lines.size(),reportScroll+15);i++)g.drawString(font,lines.get(i),left+71,top+61+(i-reportScroll)*10,MUTED,false);}for(var widget:this.renderables)widget.render(g,mx,my,pt);renderStatus(g,mx,my);return;}
  if(chart){g.fill(left+63,top+39,left+371,top+247,PANEL);Row row=selected();if(row!=null){label(g,clip(row.name+" · "+row.id,292),69,43,TEXT);CandleChart.render(g,font,left+66,top+57,row,mx,my,prefs.chartTooltips);}for(var widget:this.renderables)widget.render(g,mx,my,pt);renderStatus(g,mx,my);return;}
  if(modal){g.fill(left+65,top+39,left+371,top+247,PANEL);label(g,"创建公司 / 实缴发行",89,49,TEXT);wrapped(g,"代码2～8位英数；股数为 "+(view==null?10000:view.issueShares)+"。实缴资本=发行价×股数，创建前请确认。",90,62,265,MUTED);for(var widget:this.renderables)widget.render(g,mx,my,pt);renderStatus(g,mx,my);return;}
  renderRows(g,mx,my);if(tab==4)renderLottery(g);else renderDetail(g);
  if(view!=null&&tab!=4)label(g,(page+1)+" / "+view.pages+" · "+view.total,120,233,MUTED);
  for(var widget:this.renderables)widget.render(g,mx,my,pt);renderStatus(g,mx,my);hoverIcon(g,mx,my,67,66,20);Row hover=selected();if(hover!=null&&mx>=left+245&&mx<left+366&&my>=top+65&&my<top+137){String text=hover.source+(hover.details.isEmpty()?"":"\n"+String.join("\n",hover.details));g.renderTooltip(font,font.split(Component.literal(text),260),mx,my);}
 }
 private String tooltipToggle(){return "悬浮市价："+(prefs.marketTooltips?"开":"关");}

 // Match native inventory hover behaviour and leave the rest of the row clear for selection.
 private void hoverIcon(GuiGraphics g,int mx,int my,int x,int start,int stride){
  if(view==null||mx<left+x||mx>=left+x+16||my<top+start)return;
  int delta=my-top-start,index=delta/stride;
  if(index>=view.rows.size()||delta%stride>=16)return;
  String key=view.rows.get(index).item;
  if(key==null||key.isEmpty())return;
  ResourceLocation id=ResourceLocation.tryParse(key);
  if(id!=null){
   ItemStack stack=new ItemStack(BuiltInRegistries.ITEM.get(id));
   if(!stack.isEmpty())g.renderTooltip(font,stack,mx,my);
  }
 }
 private void renderRows(GuiGraphics g,int mx,int my){
  if(view==null){wrapped(g,"正在向服务端请求完整商品索引…",76,86,144,MUTED);return;}if(view.rows.isEmpty()){wrapped(g,searchValue.isEmpty()?"当前列表没有商品":"没有匹配结果，请修改搜索词",76,86,144,MUTED);return;}
  for(int i=0;i<view.rows.size();i++){Row r=view.rows.get(i);int y=65+i*20;boolean chosen=r.id.equals(selected),hover=mx>=left+65&&mx<left+232&&my>=top+y&&my<top+y+19;
   g.fill(left+65,top+y,left+232,top+y+19,chosen?0xFF284D53:hover?SOFT:PANEL);
   if(!r.item.isEmpty()){ResourceLocation id=ResourceLocation.tryParse(r.item);if(id!=null)g.renderItem(new ItemStack(BuiltInRegistries.ITEM.get(id)),left+67,top+y+1);}
   String name=r.name;if(!r.item.isEmpty())name=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.item))).getHoverName().getString();
   String sub=r.kind.equals("setting")?(r.toggle?(r.ask==1?"已开启":"已关闭"):"当前："+r.ask):r.kind.equals("lottery")?price(r.ask)+(r.pity==0?" · 无保底":" · "+r.pity+"次保底"):(r.kind.equals("special")?"特价 · ":"")+price(r.ask);
   label(g,clip(name,142),86,y+1,chosen?ACCENT:TEXT);label(g,clip(sub,142),86,y+10,r.kind.equals("special")||r.kind.equals("lottery")?GOLD:MUTED);
  }
 }
 private void renderDetail(GuiGraphics g){
  if(tab==4)return;Row r=selected();
  if(tab==6){label(g,"服务端经济设置",249,49,TEXT);label(g,view!=null&&view.admin?"管理员 · 修改即保存":"只读 · 需要管理员",249,63,MUTED);if(r!=null){wrapped(g,clip(r.name,100),249,79,112,GOLD);wrapped(g,"范围："+r.min+"～"+r.max,249,103,112,MUTED);}return;}
if(r==null){wrapped(g,"选择左侧条目",249,52,112,TEXT);wrapped(g,tab==3?"选面值 → 填枚数 → 铸币\n存入仅潜行右键硬币，不另设存款按钮。":"查看价格、来源和数量，再确认操作。",249,76,112,MUTED);return;}
  label(g,clip(r.name,112),249,49,TEXT);label(g,clip(r.id,112),249,62,MUTED);
  label(g,(tab==3?"面值 ":tab==2?"回收 ":"买入 ")+price(r.ask),249,78,GOLD);if(r.bid>0)label(g,"卖出 "+price(r.bid),249,92,ACCENT);
  String line=switch(r.kind){case "black"->"限购剩余 "+r.remaining+" / 10";case "coin"->"面值固定 · 不收手续费";case "special"->"全服剩余 "+r.remaining;case "stock"->"持仓 "+r.owned+" / 可购 "+r.stock;default->"库存 "+r.stock;};label(g,clip(line,112),249,108,MUTED);
  label(g,"数量 / 枚数 / 股数",249,128,MUTED);
  if(tab==0 || tab==1 || tab==2)wrapped(g,clip(r.source,95),249,199,112,MUTED);
  if(r.cooldown>0)label(g,"大额间隔 "+(r.cooldown+59999)/60000+" 分钟",249,234,RED);  if(tab==5&&r!=null&&quantity!=null){try{int n=Integer.parseInt(quantity.getValue());var rules=new com.unsa.gs.globalstore.economy.StockPricing.Rules(r.stockDepth,r.stockImpact,r.stockSpread);long cost=com.unsa.gs.globalstore.economy.StockPricing.preview(r.stockAnchor,r.stockPosition,0,n,true,rules).amount();label(g,clip("本单买入 "+cost+" CC",112),249,156,GOLD);}catch(IllegalArgumentException ex){}}

 }
 private void renderLottery(GuiGraphics g){
  g.fill(left+65,top+41,left+371,top+62,0xFF442C20);label(g,"小赌怡人心，大赌伤身！",73,46,GOLD);
  wrapped(g,"仅游戏币，禁止充值与兑现。保底只保证本次盈利，不弥补以前的亏损。",73,160,149,MUTED);
  if(view!=null){wrapped(g,"今日投入 "+view.lotterySpent+" / "+view.lotteryCap+" CC",73,202,148,GOLD);}
  Row r=selected();if(r==null){wrapped(g,"选择抽奖档位，先查看费用、中奖概率和保底规则。",249,76,112,TEXT);return;}
  label(g,r.name,249,68,TEXT);label(g,clip("费用 "+price(r.ask),112),249,86,GOLD);label(g,"亏损概率 "+String.format(Locale.ROOT,"%.1f%%",r.lossChance/100.0),249,105,RED);label(g,r.pity==0?"本档没有保底":"保底进度 "+r.progress+" / "+(r.pity-1),249,123,MUTED);
  boolean spinning=System.currentTimeMillis()<lotteryUntil;if(spinning)label(g,"服务端已受理，开奖中…",249,146,GOLD);else if(showResult&&view!=null)label(g,clip("本次 "+(view.lastNet>0?"+":"")+view.lastNet+" CC",112),249,146,view.lastNet>=0?ACCENT:RED);
  wrapped(g,"最高净赚 "+r.max+" CC；最大净亏 "+(-r.min)+" CC。",249,197,112,MUTED);
  if(r.id.equals("extreme"))label(g,"极高风险 · 不保证回本",249,231,RED);
 }
 private void renderStatus(GuiGraphics g,int mx,int my){g.fill(left+7,top+251,left+373,top+266,0xFF0B141E);String text=status;if(view!=null&&view.debt>0)text="罚款待结清 "+view.debt+" CC · "+text;label(g,clip(text,356),11,254,good?ACCENT:RED);if(mx>=left+7&&mx<left+373&&my>=top+251&&my<top+266)g.renderTooltip(font,Component.literal(text),mx,my);}
 @Override public boolean mouseClicked(double mx,double my,int button){if(tab==0){
   if(sheet==0&&view!=null&&button==0&&mx>=left+4&&mx<left+175&&my>=top+61&&my<top+205){int i=(int)(my-top-61)/18;if(i<view.rows.size()){selected=view.rows.get(i).id;quantity.setValue("1");return true;}}
   return super.mouseClicked(mx,my,button);
  }if(!modal&&!chart&&!report&&view!=null&&button==0&&mx>=left+65&&mx<left+232&&my>=top+65&&my<top+225){int i=(int)(my-top-65)/20;if(i<view.rows.size()){selected=view.rows.get(i).id;if(tab==6)quantity.setValue(Long.toString(view.rows.get(i).ask));return true;}}return super.mouseClicked(mx,my,button);}
 @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(tab==0){if(sheet!=0)offset=Math.max(0,offset+(sy<0?2:-2));else if(mx<left+176)turn(sy<0?1:-1);return true;}if(report){reportScroll=Math.max(0,reportScroll+(sy<0?1:-1));return true;}if(!modal&&!chart&&!report&&view!=null&&mx>=left+65&&mx<left+232&&my>=top+65&&my<top+225){int n=Math.max(0,Math.min(view.pages-1,page+(sy<0?1:-1)));if(n!=page){page=n;selected="";query();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
 @Override public void onClose(){if(!token.isEmpty())send("close","",0,"",false);super.onClose();}
 @Override public boolean isPauseScreen(){return false;}

 private static final int INK=0xFF30281E,PAPER=0xFFEAE0C8,COPPER=0xFF85441F,PINE=0xFF22463E;
 private static final String[] FILTERS={"全部","收藏","背包","有货","原版","模组","方块"},SORTS={"默认","低价","高价","热销","库存"};
 private int filter,sort,sheet,offset;private boolean buying=true;
 private Button order,fav;private String previewKey="";
 private Button key(String text,int x,int y,int w,int bg,Runnable click){
  Button button=new Button(left+x,top+y,w,16,Component.literal(text),b->click.run(),supplier->supplier.get()){
   @Override public void renderWidget(GuiGraphics g,int mx,int my,float pt){
    g.fill(getX(),getY(),getX()+getWidth(),getY()+16,active?bg:0xFF706B5E);
    if(isHoveredOrFocused())g.fill(getX(),getY()+14,getX()+getWidth(),getY()+16,0xFFFFBC67);
    String title=getMessage().getString();g.drawString(MarketScreen.this.font,title,getX()+(getWidth()-MarketScreen.this.font.width(title))/2,getY()+4,0xFFFFF6E2,false);
   }
  };return addRenderableWidget(button);
 }
 private void turn(int delta){if(view!=null&&page+delta>=0&&page+delta<view.pages){page+=delta;selected="";queryAt=System.currentTimeMillis()+130;}}
 private void openSheet(int i){sheet=i;offset=0;build();}
 private void desk(String count){
  for(int i=0;i<7;i++){int n=i;key(LABELS[i],3+i*32,3,31,i==0?COPPER:PINE,()->{if(pending)return;tab=n;page=sheet=filter=sort=0;selected=searchValue="";view=null;queryAt=System.currentTimeMillis()+140;build();});}
  key("账本",236,3,39,PINE,()->openSheet(2));key(sheet==0?"刷新":"返回",276,3,39,PINE,()->{if(sheet==0)query();else openSheet(0);});
  if(sheet!=0){key("上翻",215,211,47,PINE,()->offset=Math.max(0,offset-12));key("下翻",266,211,47,PINE,()->offset+=12);return;}
  search=input("名称 / ID",5,25,93,searchValue,60);search.setResponder(t->{searchValue=t;page=0;selected="";queryAt=System.currentTimeMillis()+260;});
  key(FILTERS[filter],101,25,35,PINE,()->{filter=(filter+1)%FILTERS.length;page=0;build();queryAt=System.currentTimeMillis()+150;});
  key(SORTS[sort],138,25,35,PINE,()->{sort=(sort+1)%SORTS.length;page=0;build();queryAt=System.currentTimeMillis()+150;});
  key("上页",5,206,38,PINE,()->turn(-1));key("下页",135,206,38,PINE,()->turn(1));
  key("买入",181,47,65,buying?COPPER:PINE,()->{buying=true;build();});key("卖出",248,47,65,!buying?COPPER:PINE,()->{buying=false;build();});
  quantity=input("件数",181,94,47,count,4);quantity.setFilter(t->t.matches("[0-9]{0,4}"));
  key("1",231,94,17,PINE,()->quantity.setValue("1"));key("一组",250,94,30,PINE,()->{if(selected()!=null)quantity.setValue(""+selected().stack);});
  key("最多",282,94,31,PINE,()->{Row row=selected();if(row==null)return;int n=(int)Math.min(4096,buying?row.stock:row.owned);if(buying){int lo=0;while(lo<n){int mid=(lo+n+1)/2;try{bill(row,mid).settle(view.balance,view.change);lo=mid;}catch(IllegalArgumentException ex){n=mid-1;}}}quantity.setValue(""+n);});
  order=key(buying?"确认买入":"确认卖出",181,168,132,COPPER,()->{Row row=selected();if(row!=null&&valid(row)&&previewKey.equals(row.id+":"+amount()+":"+MarketBill.key(buying?row.ask:row.bid,view.buyTax,view.sellTax)))send(buying?"buy":"sell",row.id,amount(),MarketBill.key(buying?row.ask:row.bid,view.buyTax,view.sellTax),true);});
  fav=key("收藏",181,188,64,PINE,()->{if(selected()!=null)send("favorite",selected,0,"",true);});key("估价明细",248,188,65,PINE,()->{if(selected()!=null)openSheet(1);});
 }
 private int amount(){try{return Integer.parseInt(quantity.getValue());}catch(NumberFormatException e){return 0;}}
 private MarketBill bill(Row row,int n){return MarketBill.of(buying?row.ask:row.bid,n,buying?view.buyTax:view.sellTax,buying);}
 private boolean valid(Row row){int n=amount();if(pending||queryAt!=0||n<1||n>4096||n>(buying?row.stock:row.owned))return false;
  try{bill(row,n).settle(view.balance,view.change);return true;}catch(IllegalArgumentException e){return false;}}
 private void right(GuiGraphics g,String t,int x,int y,int color){label(g,t,x-font.width(t),y,color);}
 private void drawDesk(GuiGraphics g,int mx,int my,float pt){
  g.fill(0,0,width,height,0xA514110E);g.fill(left,top,left+318,top+234,PAPER);g.fill(left,top,left+318,top+21,PINE);
  Row row=selected();
  if(sheet!=0){label(g,sheet==1?"估价明细 / 最低成本路径":"最近成交 / 32 笔",8,29,COPPER);
   List<net.minecraft.util.FormattedCharSequence> lines=new ArrayList<>();List<String> data=sheet==2&&view!=null?view.receipts:sheet==1&&row!=null?row.details:List.of();
   for(String line:data)lines.addAll(font.split(Component.literal(line),299));if(lines.isEmpty())label(g,"暂无记录",8,50,INK);offset=Math.min(offset,Math.max(0,lines.size()-14));
   for(int i=offset;i<Math.min(offset+14,lines.size());i++)g.drawString(font,lines.get(i),left+8,top+46+(i-offset)*11,INK,false);
  }else{
   g.fill(left+177,top+21,left+318,top+223,0xFFF9F2DE);label(g,"商品",8,48,INK);right(g,buying?"买入单价":"卖出原价",170,48,INK);
   if(view!=null){right(g,clip("余额 "+MarketBill.balance(view.balance,view.change)+" CC",131),312,29,PINE);
    for(int i=0;i<view.rows.size();i++){Row t=view.rows.get(i);int y=61+i*18;boolean focus=t==row;
     if(focus||mx>=left+4&&mx<left+175&&my>=top+y&&my<top+y+18)g.fill(left+4,top+y,left+174,top+y+18,focus?0xFFE2B57F:0xFFD7CCB4);
     ResourceLocation id=ResourceLocation.tryParse(t.item);String name=t.name;if(id!=null){ItemStack item=new ItemStack(BuiltInRegistries.ITEM.get(id));g.renderItem(item,left+6,top+y+1);name=item.getHoverName().getString();}
     String cost=MarketBill.show(buying?t.ask:t.bid);label(g,clip((t.favorite?"★":"")+name,Math.max(30,141-font.width(cost))),25,y+5,INK);right(g,cost,170,y+5,COPPER);
    }
    if(view.rows.isEmpty())label(g,"无匹配商品，试试切换分类",8,78,INK);label(g,(page+1)+" / "+view.pages,64,210,INK);
   }else label(g,"正在读取商品…",10,73,INK);
   previewKey=row==null?"":row.id+":"+amount()+":"+MarketBill.key(buying?row.ask:row.bid,view.buyTax,view.sellTax);order.active=row!=null&&valid(row);fav.active=row!=null&&!pending;
   if(row==null)label(g,"请点选左侧商品",182,73,INK);if(row!=null){fav.setMessage(Component.literal(row.favorite?"取消收藏":"收藏"));label(g,clip(row.name,130),182,68,INK);label(g,clip("库存 "+row.stock+"   可卖 "+row.owned,130),182,81,INK);
    if(amount()>0&&amount()<=4096){MarketBill b=bill(row,amount());label(g,"小计",182,116,INK);right(g,MarketBill.show(b.gross()),312,116,INK);label(g,"税 "+(buying?view.buyTax:view.sellTax)+"%",182,129,INK);right(g,MarketBill.show(b.tax()),312,129,INK);label(g,buying?"实付":"实收",182,149,COPPER);right(g,MarketBill.show(b.net())+" CC",312,149,COPPER);}
    label(g,clip(row.cooldown>0?"大额间隔 "+(row.cooldown+59999)/60000+" 分钟":!order.active&&!pending?"检查数量、余额和库存":"今日成交 "+row.volume+" 件",130),182,210,PINE);
   }
   label(g,clip(status,305),6,224,good?PINE:0xFFA72C19);
  }
  for(var widget:renderables)widget.render(g,mx,my,pt);
  if(sheet==0)hoverIcon(g,mx,my,6,62,18);
  if(sheet==0&&my>=top+223&&my<top+234)g.renderTooltip(font,font.split(Component.literal(status),240),mx,my);
 }
}
