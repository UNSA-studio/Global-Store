package com.unsa.gs.globalstore.network;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record GuiResultPacket(String json) implements CustomPacketPayload {
 public static final Type<GuiResultPacket> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("globalstore","gui_result_v2"));
 public Type<? extends CustomPacketPayload> type(){return TYPE;}
 public static final StreamCodec<RegistryFriendlyByteBuf,GuiResultPacket> STREAM_CODEC=StreamCodec.of((b,p)->b.writeUtf(p.json,120000),b->new GuiResultPacket(b.readUtf(120000)));
}
