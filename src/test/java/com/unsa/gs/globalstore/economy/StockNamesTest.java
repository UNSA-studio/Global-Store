package com.unsa.gs.globalstore.economy;
import org.junit.jupiter.api.Test;
import com.unsa.gs.globalstore.economy.EconomyData.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class StockNamesTest {
 @Test void existingPresetDisplayNamesChangeWithoutRepricing(){Company c=new Company();c.symbol="SKYS";c.name="苍穹软件";c.price=25000;c.previous=24900;c.fairValue=26000;c.total=2000000;c.available=123456;c.turnover=765;Candle bar=new Candle();bar.open=24100;c.candles.add(bar);Map<String,Company> companies=new LinkedHashMap<>();companies.put(c.symbol,c);StockEngine.refreshPresetNames(companies);assertEquals("微软",c.name);assertSame(c,companies.get("SKYS"));assertEquals(25000,c.price);assertEquals(24900,c.previous);assertEquals(26000,c.fairValue);assertEquals(2000000,c.total);assertEquals(123456,c.available);assertEquals(765,c.turnover);assertSame(bar,c.candles.get(0));}
 @Test void playerAndFictionalSmallCompanyNamesAreNotChanged(){Company player=new Company();player.owner="player-uuid";player.name="我的微软主题公司";Company small=new Company();small.name="小麦面包坊";StockEngine.refreshPresetNames(Map.of("MSFT",player,"S001",small));assertEquals("我的微软主题公司",player.name);assertEquals("小麦面包坊",small.name);}
 @Test void legacyAliasesKeepIdsAndMigrationIsIdempotent(){Map<String,Company> companies=new LinkedHashMap<>();String[][] expected={{"MSFT","微软"},{"AAPL","苹果"},{"NVDA","英伟达"},{"UNSA","UNSA工作室"},{"YHIN","三星电子"},{"HZEN","埃克森美孚"},{"SLBK","摩根大通"},{"MIDM","三一重工"},{"YFMD","恒瑞医药"},{"CFTX","中兴通讯"},{"XGWL","顺丰控股"}};for(String[] e:expected){Company c=new Company();c.symbol=e[0];companies.put(e[0],c);}StockEngine.refreshPresetNames(companies);StockEngine.refreshPresetNames(companies);assertEquals(expected.length,companies.size());for(String[] e:expected){assertEquals(e[1],companies.get(e[0]).name);assertEquals(e[0],companies.get(e[0]).symbol);}}
}
