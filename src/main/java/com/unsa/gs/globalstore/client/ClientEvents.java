package com.unsa.gs.globalstore.client;
import com.unsa.gs.globalstore.GlobalStore;
import com.unsa.gs.globalstore.gui.MarketScreen;
import com.unsa.gs.globalstore.network.Network;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
@EventBusSubscriber(modid=GlobalStore.MODID,value=Dist.CLIENT)
public final class ClientEvents {
 @SubscribeEvent public static void tick(ClientTickEvent.Post e){Minecraft mc=Minecraft.getInstance();Network.clientReceiver=json->{if(mc.screen instanceof MarketScreen s)s.receive(json);};while(KeyBindings.OPEN.consumeClick())if(mc.player!=null && mc.screen==null)mc.setScreen(new MarketScreen());}
}
