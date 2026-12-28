package com.unsa.gs.globalstore.economy;
import com.google.gson.Gson;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
public final class EconomyData extends SavedData {
    public static final Gson JSON=new Gson();
    public Model model=new Model();
    public final Map<UUID,Session> sessions=new HashMap<>();
    final Map<UUID,Long> quoteRequests=new HashMap<>();
    public Catalog catalog;
    public long lastTick,lastStockTick,lastAiTick;
    public static EconomyData get(MinecraftServer server) {
        if(!server.isSameThread())throw new IllegalStateException("Economy access must be on the server thread");
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(EconomyData::new,EconomyData::load,null),"globalstore_economy");
    }
    public static EconomyData load(CompoundTag tag,HolderLookup.Provider lookup) {
        EconomyData data=new EconomyData();
        if(tag.contains("json") || tag.contains("payload")) {
            try {data.model=JSON.fromJson(tag.contains("payload")?new String(tag.getByteArray("payload"),java.nio.charset.StandardCharsets.UTF_8):tag.getString("json"),Model.class); data.validate();}
            catch(RuntimeException ex) {throw new IllegalStateException("GlobalStore economy data is damaged; refusing to reset balances. Restore a backup of globalstore_economy.dat.",ex);}
        }
        return data;
    }
    private void validate() {
        if(model==null || model.schema!=1 || model.accounts==null || model.market==null || model.companies==null || model.specials==null || model.blackPrices==null)throw new IllegalArgumentException("Invalid economy schema");
        if(model.bots==null)model.bots=new LinkedHashMap<>();if(model.sectorActivity==null)model.sectorActivity=new LinkedHashMap<>();
        for(Company c:model.companies.values()){if(c.candles==null)c.candles=new ArrayList<>();if(c.archivedCandles==null)c.archivedCandles=new ArrayList<>();if(c.profitHistory==null)c.profitHistory=new ArrayList<>();if(c.scale==null)c.scale=c.owner==null||c.owner.isEmpty()?"large":"player";if(c.sector==null)c.sector="综合";if(c.fairValue<1)c.fairValue=c.price;}
        for(Account a:model.accounts.values()) {if(a.tierPity==null)a.tierPity=new HashMap<>();Money.checked(a.balance);Money.checked(a.debt);if(a.credit<0 || a.credit>100 || a.flow==null || a.blackBought==null || a.holdings==null)throw new IllegalArgumentException("Invalid account");}
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {tag.putByteArray("payload",JSON.toJson(model).getBytes(java.nio.charset.StandardCharsets.UTF_8));return tag;}
    public static class Model {
        public long lastBusinessTick,consumerCash,stockEscrowCash;public Map<String,SectorActivity> sectorActivity=new LinkedHashMap<>();public int schema=1; public long day=-1, lastInterestDay=-1;public long revision=0;
        public Map<String,Account> accounts=new LinkedHashMap<>();
        public Map<String,Market> market=new LinkedHashMap<>();
        public Map<String,Company> companies=new LinkedHashMap<>();
        public Map<String,Long> blackPrices=new LinkedHashMap<>();
        public List<Special> specials=new ArrayList<>();
        public Map<String,Bot> bots=new LinkedHashMap<>();public int stockSeedVersion=0;public long aiTrades,aiVolume,aiStockVolume,aiMarketVolume;
    }
    public static class Account {
        public int change;public Set<String> favorites=new LinkedHashSet<>();public List<String> receipts=new ArrayList<>();public long balance,debt,stockCashClaims; public int credit=100,pity=0;public boolean migrated,certified;public String company="";
        public long lastLottery,lastNet,lotteryDay=-1,lotterySpent;public Map<String,Integer> tierPity=new HashMap<>();public String lastLotteryTier="low";
        public Map<String,Flow> flow=new HashMap<>();
        public Map<String,Integer> blackBought=new HashMap<>();
        public Map<String,Long> holdings=new HashMap<>();
    }
    public static class Flow {public long start,net,gross,restrictionUntil,lastBulk,restrictedUnits;public int strikes;}
    public static class Market {public long ask,previous,stock=4096,netVolume,dailyVolume;}
    public static class Company {public String symbol,name,owner="",scale="player",sector="综合";public long price=100,total=100_000,available=100_000,previous=100,fairValue=100,netOrders,turnover;public int financeVersion;public long exchangeCash,quoteAnchor,orderPosition,quoteVersion,companyCash,fixedAssets,businessDebt,lastRevenue,lastMaterialCost,lastWages,lastInterest,lastDepreciation,lastProfit,businessCycles,lifetimeProfit,splitFactor=1,splitCompensation;public String migrationNote="";public List<Long> profitHistory=new ArrayList<>();public List<Candle> archivedCandles=new ArrayList<>();public int tradeHistoryVersion;public int candlePeriod;public List<Candle> candles=new ArrayList<>();}
    public static class Candle {public long time,open,high,low,close,volume;}
    public static class Bot {public String id,strategy;public int change;public long cash,trades,lastTrade,stockCashClaims,stockCursor;public Map<String,Long> stocks=new HashMap<>(),inventory=new HashMap<>();}
    public static class SectorActivity {public long purchases,sales,boughtUnits,soldUnits,netDemandValue,demandGross;public long inputCostBP=10000;}
    public static class Special {public String id,item;public long price;public int remaining=1;}
    public static class Session {public String token=UUID.randomUUID().toString(),tab="market",search="";public int filter,sort;public int page;public long sequence,lastRequest,touched;public long lastQuery;}
}
