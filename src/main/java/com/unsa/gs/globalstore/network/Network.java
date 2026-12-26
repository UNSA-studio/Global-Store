package com.unsa.gs.globalstore.network;
import com.unsa.gs.globalstore.economy.EconomyService;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import java.util.function.Consumer;
public final class Network {
 private Network(){}
 // This indirection deliberately has no client-class references on a dedicated server.
 public static Consumer<String> clientReceiver=json->{};
 public static void register(RegisterPayloadHandlersEvent event){
  var registrar=event.registrar("2");
  registrar.playToServer(GuiActionPacket.TYPE,GuiActionPacket.STREAM_CODEC,(p,c)->c.enqueueWork(()->{if(c.player() instanceof ServerPlayer s)EconomyService.handle(s,p);}));
  registrar.playToClient(GuiResultPacket.TYPE,GuiResultPacket.STREAM_CODEC,(p,c)->c.enqueueWork(()->clientReceiver.accept(p.json())));
 }
}
