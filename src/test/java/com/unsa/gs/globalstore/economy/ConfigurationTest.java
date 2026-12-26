package com.unsa.gs.globalstore.economy;
import org.junit.jupiter.api.Test;
import com.unsa.gs.globalstore.config.SettingsSchema;
import static org.junit.jupiter.api.Assertions.*;
class ConfigurationTest {
 @Test void completeSettingRegistryHasChineseHelpAndBounds(){assertEquals(40,SettingsSchema.ALL.size());for(var s:SettingsSchema.ALL.values()){assertFalse(s.label().isBlank());assertFalse(s.description().isBlank());assertTrue(s.max()>=s.min());assertDoesNotThrow(()->s.validate(s.defaultValue()));assertThrows(IllegalArgumentException.class,()->s.validate(s.max()+1));assertThrows(IllegalArgumentException.class,()->s.validate(s.min()-1));assertTrue(s.label().chars().anyMatch(c->c>=0x4e00&&c<=0x9fff));}}
 @Test void highestTierHasNoPityConfig(){assertFalse(SettingsSchema.ALL.containsKey("lotteryExtremePity"));assertTrue(SettingsSchema.get("lotteryMediumPity").min()>=100);assertTrue(SettingsSchema.get("lotteryHighPity").min()>=100);}
}
