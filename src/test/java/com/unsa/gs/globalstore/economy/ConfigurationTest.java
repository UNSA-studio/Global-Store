package com.unsa.gs.globalstore.economy;
import org.junit.jupiter.api.Test;
import com.unsa.gs.globalstore.config.ModConfigs;
import static org.junit.jupiter.api.Assertions.*;
class ConfigurationTest {
 @Test void completeSettingRegistryHasChineseHelpAndBounds(){assertTrue(ModConfigs.SETTINGS.size()>=35);for(var s:ModConfigs.SETTINGS.values()){assertFalse(s.label.isBlank());assertFalse(s.description.isBlank());assertTrue(s.max>=s.min);assertThrows(IllegalArgumentException.class,()->s.set(s.max+1));}}
}
