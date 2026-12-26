package com.unsa.gs.globalstore.network;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record GuiActionPacket(String token,long sequence,String action,String target,long value,String extra) implements CustomPacketPayload {
 public static final Type<GuiActionPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("globalstore","gui_action_v2"));
 public Type<? extends CustomPacketPayload> type(){return TYPE;}
 public static final StreamCodec<RegistryFriendlyByteBuf,GuiActionPacket> STREAM_CODEC=StreamCodec.of((b,p)->{b.writeUtf(p.token,40);b.writeVarLong(p.sequence);b.writeUtf(p.action,24);b.writeUtf(p.target,256);b.writeVarLong(p.value);b.writeUtf(p.extra,128);},b->new GuiActionPacket(b.readUtf(40),b.readVarLong(),b.readUtf(24),b.readUtf(256),b.readVarLong(),b.readUtf(128)));
}
