package com.unsa.gs.globalstore.config;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import com.unsa.gs.globalstore.GlobalStore;
import java.util.*;
public final class ModConfigs {
 private static final ModConfigSpec.Builder B=new ModConfigSpec.Builder();
 public static final Map<String,Setting> SETTINGS=new LinkedHashMap<>();
 public static final class Setting {
  public final String id,label,description;public final long min,max;public final boolean toggle;private final ModConfigSpec.ConfigValue<?> value;
  Setting(String id,String label,String description,long min,long max,boolean toggle,ModConfigSpec.ConfigValue<?> value){this.id=id;this.label=label;this.description=description;this.min=min;this.max=max;this.toggle=toggle;this.value=value;}
  public long get(){Object n=value.get();return n instanceof Boolean b?(b?1:0):((Number)n).longValue();}
  public synchronized void set(long n){if(n<min||n>max)throw new IllegalArgumentException("设置范围："+min+"～"+max);long old=get();setRaw(n);try{SPEC.save();}catch(RuntimeException e){setRaw(old);throw new IllegalArgumentException("配置保存失败，已恢复原值");}}
  @SuppressWarnings({"rawtypes","unchecked"}) private void setRaw(long n){ModConfigSpec.ConfigValue raw=value;if(toggle)raw.set(n!=0);else raw.set((int)n);}
 }
 private static ModConfigSpec.IntValue number(String id,String label,String description,int value,int min,int max){var v=B.comment(label+"。"+description+" 默认="+value+"；范围="+min+"～"+max).translation("globalstore.config."+id).defineInRange(id,value,min,max);SETTINGS.put(id,new Setting(id,label,description,min,max,false,v));return v;}
 private static ModConfigSpec.BooleanValue toggle(String id,String label,String description,boolean value){var v=B.comment(label+"。"+description).translation("globalstore.config."+id).define(id,value);SETTINGS.put(id,new Setting(id,label,description,0,1,true,v));return v;}
 public static final ModConfigSpec.BooleanValue MARKET_ENABLED=toggle("marketEnabled","市场交易","关闭后禁止市场买入、卖出和回收",true);
 public static final ModConfigSpec.BooleanValue BLACK_ENABLED=toggle("blackMarketEnabled","黑市与每日特价","关闭后禁止特殊渠道交易",true);
 public static final ModConfigSpec.BooleanValue MINT_ENABLED=toggle("mintEnabled","银行铸币","关闭不影响潜行右键硬币存入",true);
 public static final ModConfigSpec.IntValue BULK=number("bulkTradeThreshold","大宗交易阈值","累计净成交达到数量才调整行情",1024,64,1000000);
 public static final ModConfigSpec.IntValue MANIPULATION=number("manipulationBulkMultiples","单边操纵阈值倍数","五分钟单边冲击达到大宗阈值倍数时处罚",4,2,100);
 public static final ModConfigSpec.IntValue SPECIAL_CHANCE=number("dailySpecialChance","每日特价出现概率 %","每日可能释放5～10件全服共享特价",70,0,100);
 public static final ModConfigSpec.IntValue INTEREST_BP=number("dailyInterestBasisPoints","日利率 万分比","按真实UTC日向无罚款欠款的银行余额付息，10=0.1%",10,0,100);
 public static final ModConfigSpec.IntValue CREDIT_COST=number("creditPointCost","恢复每点信用费用 CC","满分不扣费，按实际恢复点数收费",1000,1,1000000);
 public static final ModConfigSpec.IntValue CERT_COST=number("certificationCost","合格证明费用 CC","要求信用至少90，已认证不重复收费",10000,1,100000000);
 public static final ModConfigSpec.BooleanValue LOTTERY_ENABLED=toggle("lotteryEnabled","分档抽奖","仅游戏币，不可充值或兑现；关闭后禁止下注",true);
 public static final ModConfigSpec.IntValue LOTTERY_COOLDOWN=number("lotteryCooldownSeconds","开奖间隔 秒","服务端防重复扣款，不按客户端动画结算",2,2,600);
 public static final ModConfigSpec.IntValue LOTTERY_DAILY=number("lotteryDailySpendCap","每日抽奖投入上限 CC","各档合并按真实UTC日限制，0=禁止下注",1000000,0,1000000000);
 public static final ModConfigSpec.IntValue LOW_COST=number("lotteryLowCost","入门档费用 CC","最低风险，亏损最多为本注费用",10,2,1000000);
 public static final ModConfigSpec.IntValue MID_COST=number("lotteryMediumCost","中等档费用 CC","实际费用不会低于入门档十倍",200,20,10000000);
 public static final ModConfigSpec.IntValue HIGH_COST=number("lotteryHighCost","高等档费用 CC","实际费用不会低于中等档十倍",5000,200,100000000);
 public static final ModConfigSpec.IntValue TOP_COST=number("lotteryExtremeCost","极高风险档费用 CC","无保底，实际费用不会低于高等档十倍",100000,2000,1000000000);
 public static final ModConfigSpec.IntValue LOW_PITY=number("lotteryLowPity","入门档保底次数","本档连续未净盈利计数，独立存档",20,10,100000);
 public static final ModConfigSpec.IntValue MID_PITY=number("lotteryMediumPity","中等档保底次数","至少100次，只保本档净盈利而非回收历史损失",120,100,100000);
 public static final ModConfigSpec.IntValue HIGH_PITY=number("lotteryHighPity","高等档保底次数","至少100次；极高风险档永远无保底",180,100,100000);
 public static final ModConfigSpec.IntValue LOW_JACKPOT=number("lotteryLowJackpot","入门档大奖净赚倍数","以本注费用为单位",5,2,100);
 public static final ModConfigSpec.IntValue MID_JACKPOT=number("lotteryMediumJackpot","中等档大奖净赚倍数","有效倍数自动不低于上一档两倍",30,4,1000);
 public static final ModConfigSpec.IntValue HIGH_JACKPOT=number("lotteryHighJackpot","高等档大奖净赚倍数","越高风险越高，大奖概率更低",200,8,10000);
 public static final ModConfigSpec.IntValue TOP_JACKPOT=number("lotteryExtremeJackpot","极高风险档大奖净赚倍数","无保底，公开概率，不自动追加下注",1000,16,100000);
 public static final ModConfigSpec.BooleanValue STOCK_ENABLED=toggle("stockEnabled","股票交易","关闭不清除持仓与历史K线",true);
 public static final ModConfigSpec.IntValue STOCK_SPREAD=number("stockSpreadBasisPoints","股票卖出价差 万分比","500=5%，0=无价差",500,0,5000);
 public static final ModConfigSpec.IntValue STOCK_INTERVAL=number("stockTickSeconds","股票报价更新间隔 秒","真实采样，不是瞬间买入即抬价",10,2,300);
 public static final ModConfigSpec.IntValue CANDLE_SECONDS=number("candleSeconds","K线周期 秒","真实开高低收与成交量；更改后开启新周期",60,10,3600);
 public static final ModConfigSpec.IntValue CANDLE_HISTORY=number("candleHistoryLimit","保留K线根数","只保留真实采集历史，不伪造过去行情",120,20,240);
 public static final ModConfigSpec.IntValue LARGE_PRICE=number("largeCompanyInitialPrice","大型公司初始股价 CC","仅新预设公司使用，不重估已有持仓",25000,1000,100000000);
 public static final ModConfigSpec.IntValue SMALL_PRICE=number("smallCompanyInitialPrice","小型公司初始股价 CC","仅新公司使用，小公司不保证上涨",150,1,1000000);
 public static final ModConfigSpec.IntValue LARGE_VOL=number("largeStockVolatilityBP","大型公司单轮波动 万分比","随机基本面噪声幅度",30,1,500);
 public static final ModConfigSpec.IntValue SMALL_VOL=number("smallStockVolatilityBP","小型公司单轮波动 万分比","通常比大公司波动更大",160,10,1000);
 public static final ModConfigSpec.IntValue COMPANY_SHARES=number("companyIssueShares","玩家公司发行股数","创建时实缴资本=发行价×股数",10000,100,1000000);
 public static final ModConfigSpec.BooleanValue AI_ENABLED=toggle("aiEnabled","AI交易系统","本地规则策略，不调用大模型；有资金、库存、持仓与成交记录",true);
 public static final ModConfigSpec.IntValue AI_COUNT=number("aiTraderCount","参与AI交易员数量","价值、趋势与再平衡策略；关闭不清空资产",12,1,64);
 public static final ModConfigSpec.IntValue AI_BUDGET=number("aiInitialBudgetCC","每名新AI初始预算 CC","只在创建该AI时分配一次，重启不补钱",5000000,1000,1000000000);
 public static final ModConfigSpec.IntValue AI_INTERVAL=number("aiTradeSeconds","AI交易间隔 秒","按真实时间参与市场与股票，不抢限量特价",5,2,300);
 public static final ModConfigSpec.IntValue AI_ORDER=number("aiMaxOrderQuantity","AI单笔最大数量","受预算、库存与持仓限制",16,1,256);
 public static final ModConfigSpec.BooleanValue AI_MARKET=toggle("aiMarketEnabled","AI参与商品市场","有钱才能买、有物才可卖，受定价和大宗规则约束",true);
 public static final ModConfigSpec.BooleanValue AI_STOCK=toggle("aiStocksEnabled","AI参与股票市场","增减持股与成交量，净订单延后影响行情",true);
 public static final ModConfigSpec SPEC=B.build();
 public static void register(){ModList.get().getModContainerById(GlobalStore.MODID).ifPresent(c->c.registerConfig(ModConfig.Type.COMMON,SPEC));}
}
