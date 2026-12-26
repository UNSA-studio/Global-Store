package com.unsa.gs.globalstore.config;
import java.util.*;
/** Pure configuration contracts: same defaults, Chinese help and bounds used by loader and tests. */
public final class SettingsSchema {
 public record Spec(String id,String label,String description,long defaultValue,long min,long max,boolean toggle) {
  public Spec {if(id.isBlank()||label.isBlank()||description.isBlank()||min>max||defaultValue<min||defaultValue>max)throw new IllegalArgumentException("Invalid configuration definition");}
  public void validate(long n){if(n<min||n>max)throw new IllegalArgumentException("设置范围："+min+"～"+max);}
 }
 private static final Map<String,Spec> VALUES=new LinkedHashMap<>();
 private static void number(String id,String label,String desc,long value,long min,long max){VALUES.put(id,new Spec(id,label,desc,value,min,max,false));}
 private static void toggle(String id,String label,String desc,boolean value){VALUES.put(id,new Spec(id,label,desc,value?1:0,0,1,true));}
 static {
  toggle("marketEnabled","市场交易","关闭后禁止市场买入、卖出和回收",true);
  toggle("blackMarketEnabled","黑市与每日特价","关闭后禁止特殊渠道交易",true);
  toggle("mintEnabled","银行铸币","关闭不影响潜行右键硬币存入",true);
  number("bulkTradeThreshold","大宗交易阈值","累计净成交达到数量才调整行情",1024,64,1000000);
  number("manipulationBulkMultiples","单边操纵阈值倍数","五分钟单边冲击达到大宗阈值倍数时处罚",4,2,100);
  number("dailySpecialChance","每日特价出现概率 %","每日可能释放5～10件全服共享特价",70,0,100);
  number("dailyInterestBasisPoints","日利率 万分比","按真实UTC日向无罚款欠款的银行余额付息，10=0.1%",10,0,100);
  number("creditPointCost","恢复每点信用费用 CC","满分不扣费，按实际恢复点数收费",1000,1,1000000);
  number("certificationCost","合格证明费用 CC","要求信用至少90，已认证不重复收费",10000,1,100000000);
  toggle("lotteryEnabled","分档抽奖","仅游戏币，不可充值或兑现；关闭后禁止下注",true);
  number("lotteryCooldownSeconds","开奖间隔 秒","服务端防重复扣款，不按客户端动画结算",2,2,600);
  number("lotteryDailySpendCap","每日抽奖投入上限 CC","各档合并按真实UTC日限制，0=禁止下注",1000000,0,1000000000);
  number("lotteryLowCost","入门档费用 CC","最低风险，亏损最多为本注费用",10,2,1000000);
  number("lotteryMediumCost","中等档费用 CC","实际费用不会低于入门档十倍",200,20,10000000);
  number("lotteryHighCost","高等档费用 CC","实际费用不会低于中等档十倍",5000,200,100000000);
  number("lotteryExtremeCost","极高风险档费用 CC","无保底，实际费用不会低于高等档十倍",100000,2000,1000000000);
  number("lotteryLowPity","入门档保底次数","本档连续未净盈利计数，独立存档",20,10,100000);
  number("lotteryMediumPity","中等档保底次数","至少100次，只保本档净盈利而非回收历史损失",120,100,100000);
  number("lotteryHighPity","高等档保底次数","至少100次；极高风险档永远无保底",180,100,100000);
  number("lotteryLowJackpot","入门档大奖净赚倍数","以本注费用为单位",5,2,100);
  number("lotteryMediumJackpot","中等档大奖净赚倍数","有效倍数自动不低于上一档两倍",30,4,1000);
  number("lotteryHighJackpot","高等档大奖净赚倍数","越高风险越高，大奖概率更低",200,8,10000);
  number("lotteryExtremeJackpot","极高风险档大奖净赚倍数","无保底，公开概率，不自动追加下注",1000,16,100000);
  toggle("stockEnabled","股票交易","关闭不清除持仓与历史K线",true);
  number("stockSpreadBasisPoints","股票卖出价差 万分比","500=5%，0=无价差",500,0,5000);
  number("stockTickSeconds","股票报价更新间隔 秒","真实采样，不是瞬间买入即抬价",10,2,300);
  number("candleSeconds","K线周期 秒","真实开高低收与成交量；更改后开启新周期",60,10,3600);
  number("candleHistoryLimit","保留K线根数","只保留真实采集历史，不伪造过去行情",120,20,240);
  number("largeCompanyInitialPrice","大型公司初始股价 CC","仅新预设公司使用，旧档通过独立合股迁移处理",1000000,1000,100000000);
  number("smallCompanyInitialPrice","小型公司初始股价 CC","仅新公司使用，小公司不保证上涨",150,1,1000000);
  number("largeStockVolatilityBP","大型报价跟随速度 万分比","基本估值变化时每轮最多跟随该幅度，不生成随机波动",30,1,500);
  number("smallStockVolatilityBP","小型报价跟随速度 万分比","跟随经营估值变化的速度，不生成随机波动",160,10,1000);
  number("companyIssueShares","玩家公司发行股数","创建时实缴资本=发行价×股数",10000,100,1000000);
  toggle("aiEnabled","AI交易系统","本地规则策略，不调用大模型；有资金、库存、持仓与成交记录",true);
  number("aiTraderCount","参与AI交易员数量","价值、趋势与再平衡策略；关闭不清空资产",12,1,64);
  number("aiInitialBudgetCC","每名新AI初始预算 CC","只在创建该AI时分配一次，重启不补钱",5000000,1000,1000000000);
  number("aiTradeSeconds","AI交易间隔 秒","按真实时间参与市场与股票，不抢限量特价",5,2,300);
  number("aiMaxOrderQuantity","AI单笔最大数量","受预算、库存与持仓限制",16,1,256);
  toggle("aiMarketEnabled","AI参与商品市场","有钱才能买、有物才可卖，受定价和大宗规则约束",true);
  toggle("aiStocksEnabled","AI参与股票市场","增减持股与成交量，净订单延后影响行情",true);
  number("businessIntervalSeconds","公司经营周期 秒","一次周期代表一个模拟经营日，离线不补算",60,10,3600);
  number("businessSalesBasisPoints","经营基础产能 万分比","按生产资产计销售目标，再受行业需求、现金和客户预算限制",2,1,100);
  number("businessMaterialBasisPoints","材料成本比例 万分比","原料行情升高会进一步提高材料成本",5500,0,20000);
  number("businessWageBasisPoints","工资费用比例 万分比","真实从公司现金转入有限消费者钱包",2500,0,10000);
  number("businessDebtInterestBP","经营负债周期利率 万分比","没有经营负债时不收利息",30,0,1000);
  number("businessEarningsMultiple","经营利润估值倍数","最近24期平均利润年化后计估值，估值溢价有上限",8,0,50);
  number("stockLegacyLargeTarget","大型公司合股目标报价 CC","旧股按比例合并，零股按旧价补偿，不凭空增加持仓价值",1000000,1000,100000000);
  number("stockLegacyMediumTarget","中型公司合股目标报价 CC","只在首次迁移时生效，不反复合股",100000,100,10000000);
  number("stockOrderDepth","股票基础订单深度","同样订单下大型股票深度高，小型股票更容易受订单影响",250,1,100000);
  number("stockOrderImpactBP","每单位深度订单影响 万分比","逐股计算成交成本，不允许整批按旧价格买入后抬价套现",100,1,10000);
  number("marketBuyTax","市场买入税率 %","普通市场按整单金额计税，单位为百分比",5,0,99);
  number("marketSellTax","市场卖出税率 %","普通市场按整单金额计税，单位为百分比",30,0,99);
  toggle("businessConsumersEnabled","有限NPC消费订单","消费者使用独立有限钱包；关闭后公司不再获得模拟销售收入",true);
 }
 public static final Map<String,Spec> ALL=Collections.unmodifiableMap(VALUES);
 public static Spec get(String id){Spec s=ALL.get(id);if(s==null)throw new IllegalArgumentException("Unknown setting");return s;}
}
