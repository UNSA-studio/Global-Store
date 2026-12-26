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
 private static ModConfigSpec.IntValue number(String id){var d=SettingsSchema.get(id);var v=B.comment(d.label()+"。"+d.description()+" 默认="+d.defaultValue()+"；范围="+d.min()+"～"+d.max()).translation("globalstore.config."+id).defineInRange(id,(int)d.defaultValue(),(int)d.min(),(int)d.max());SETTINGS.put(id,new Setting(id,d.label(),d.description(),d.min(),d.max(),false,v));return v;}
 private static ModConfigSpec.BooleanValue toggle(String id){var d=SettingsSchema.get(id);var v=B.comment(d.label()+"。"+d.description()).translation("globalstore.config."+id).define(id,d.defaultValue()!=0);SETTINGS.put(id,new Setting(id,d.label(),d.description(),0,1,true,v));return v;}
 public static final ModConfigSpec.BooleanValue MARKET_ENABLED=toggle("marketEnabled");
 public static final ModConfigSpec.BooleanValue BLACK_ENABLED=toggle("blackMarketEnabled");
 public static final ModConfigSpec.BooleanValue MINT_ENABLED=toggle("mintEnabled");
 public static final ModConfigSpec.IntValue BULK=number("bulkTradeThreshold");
 public static final ModConfigSpec.IntValue MANIPULATION=number("manipulationBulkMultiples");
 public static final ModConfigSpec.IntValue SPECIAL_CHANCE=number("dailySpecialChance");
 public static final ModConfigSpec.IntValue INTEREST_BP=number("dailyInterestBasisPoints");
 public static final ModConfigSpec.IntValue CREDIT_COST=number("creditPointCost");
 public static final ModConfigSpec.IntValue CERT_COST=number("certificationCost");
 public static final ModConfigSpec.BooleanValue LOTTERY_ENABLED=toggle("lotteryEnabled");
 public static final ModConfigSpec.IntValue LOTTERY_COOLDOWN=number("lotteryCooldownSeconds");
 public static final ModConfigSpec.IntValue LOTTERY_DAILY=number("lotteryDailySpendCap");
 public static final ModConfigSpec.IntValue LOW_COST=number("lotteryLowCost");
 public static final ModConfigSpec.IntValue MID_COST=number("lotteryMediumCost");
 public static final ModConfigSpec.IntValue HIGH_COST=number("lotteryHighCost");
 public static final ModConfigSpec.IntValue TOP_COST=number("lotteryExtremeCost");
 public static final ModConfigSpec.IntValue LOW_PITY=number("lotteryLowPity");
 public static final ModConfigSpec.IntValue MID_PITY=number("lotteryMediumPity");
 public static final ModConfigSpec.IntValue HIGH_PITY=number("lotteryHighPity");
 public static final ModConfigSpec.IntValue LOW_JACKPOT=number("lotteryLowJackpot");
 public static final ModConfigSpec.IntValue MID_JACKPOT=number("lotteryMediumJackpot");
 public static final ModConfigSpec.IntValue HIGH_JACKPOT=number("lotteryHighJackpot");
 public static final ModConfigSpec.IntValue TOP_JACKPOT=number("lotteryExtremeJackpot");
 public static final ModConfigSpec.BooleanValue STOCK_ENABLED=toggle("stockEnabled");
 public static final ModConfigSpec.IntValue STOCK_SPREAD=number("stockSpreadBasisPoints");
 public static final ModConfigSpec.IntValue STOCK_INTERVAL=number("stockTickSeconds");
 public static final ModConfigSpec.IntValue CANDLE_SECONDS=number("candleSeconds");
 public static final ModConfigSpec.IntValue CANDLE_HISTORY=number("candleHistoryLimit");
 public static final ModConfigSpec.IntValue LARGE_PRICE=number("largeCompanyInitialPrice");
 public static final ModConfigSpec.IntValue SMALL_PRICE=number("smallCompanyInitialPrice");
 public static final ModConfigSpec.IntValue LARGE_VOL=number("largeStockVolatilityBP");
 public static final ModConfigSpec.IntValue SMALL_VOL=number("smallStockVolatilityBP");
 public static final ModConfigSpec.IntValue COMPANY_SHARES=number("companyIssueShares");
 public static final ModConfigSpec.BooleanValue AI_ENABLED=toggle("aiEnabled");
 public static final ModConfigSpec.IntValue AI_COUNT=number("aiTraderCount");
 public static final ModConfigSpec.IntValue AI_BUDGET=number("aiInitialBudgetCC");
 public static final ModConfigSpec.IntValue AI_INTERVAL=number("aiTradeSeconds");
 public static final ModConfigSpec.IntValue AI_ORDER=number("aiMaxOrderQuantity");
 public static final ModConfigSpec.BooleanValue AI_MARKET=toggle("aiMarketEnabled");
 public static final ModConfigSpec.BooleanValue AI_STOCK=toggle("aiStocksEnabled");
 public static final ModConfigSpec.IntValue BUSINESS_INTERVAL=number("businessIntervalSeconds");
 public static final ModConfigSpec.IntValue BUSINESS_REVENUE=number("businessSalesBasisPoints");
 public static final ModConfigSpec.IntValue BUSINESS_MATERIAL=number("businessMaterialBasisPoints");
 public static final ModConfigSpec.IntValue BUSINESS_WAGES=number("businessWageBasisPoints");
 public static final ModConfigSpec.IntValue BUSINESS_INTEREST=number("businessDebtInterestBP");
 public static final ModConfigSpec.IntValue BUSINESS_PE=number("businessEarningsMultiple");
 public static final ModConfigSpec.IntValue LARGE_TARGET=number("stockLegacyLargeTarget");
 public static final ModConfigSpec.IntValue MEDIUM_TARGET=number("stockLegacyMediumTarget");
 public static final ModConfigSpec.IntValue STOCK_DEPTH=number("stockOrderDepth");
 public static final ModConfigSpec.IntValue STOCK_IMPACT=number("stockOrderImpactBP");
 public static final ModConfigSpec.BooleanValue BUSINESS_CONSUMERS=toggle("businessConsumersEnabled");
 public static final ModConfigSpec.IntValue BUY_TAX=number("marketBuyTax");
 public static final ModConfigSpec.IntValue SELL_TAX=number("marketSellTax");
 public static final ModConfigSpec SPEC=B.build();
 public static void register(){ModList.get().getModContainerById(GlobalStore.MODID).ifPresent(c->c.registerConfig(ModConfig.Type.COMMON,SPEC));}
}
