package com.unsa.gs.globalstore.economy;
import com.unsa.gs.globalstore.GlobalStore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.minecraft.server.level.ServerPlayer;
@EventBusSubscriber(modid=GlobalStore.MODID)
public final class EconomyEvents {
 @SubscribeEvent public static void started(ServerStartedEvent e){EconomyService.initialize(e.getServer(),false);}
 @SubscribeEvent public static void tick(ServerTickEvent.Post e){EconomyService.tick(e.getServer());}
 @SubscribeEvent public static void reload(OnDatapackSyncEvent e){if(e.getPlayer()==null)EconomyService.initialize(e.getPlayerList().getServer(),true);}
 @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)EconomyService.account(EconomyData.get(p.server),p);}
 @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){
  EconomyData d=EconomyData.get(p.server);
  d.sessions.remove(p.getUUID());d.quoteRequests.remove(p.getUUID());
 }}
}
