package com.unsa.gs.globalstore.config;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import com.unsa.gs.globalstore.GlobalStore;
public final class ModConfigs {
 private static final ModConfigSpec.Builder B=new ModConfigSpec.Builder();
 public static final ModConfigSpec.IntValue BULK=B.comment("Quantity accumulated before ordinary market movement.").defineInRange("bulkTradeThreshold",1024,64,1000000);
 public static final ModConfigSpec.IntValue MANIPULATION=B.comment("One-sided bulk multiples in five minutes before manipulation sanctions.").defineInRange("manipulationBulkMultiples",4,2,100);
 public static final ModConfigSpec.IntValue SPECIAL_CHANCE=B.comment("Daily chance (percent) of releasing 5-10 globally shared special items.").defineInRange("dailySpecialChance",70,0,100);
 public static final ModConfigSpec.IntValue INTEREST_BP=B.comment("Interest basis points per real UTC day, paid only to the single bank balance.").defineInRange("dailyInterestBasisPoints",10,0,100);
 public static final ModConfigSpec SPEC=B.build();
 public static void register(){ModList.get().getModContainerById(GlobalStore.MODID).ifPresent(c->c.registerConfig(ModConfig.Type.COMMON,SPEC));}
}
