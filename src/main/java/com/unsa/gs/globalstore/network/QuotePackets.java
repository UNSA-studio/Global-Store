package com.unsa.gs.globalstore.network;

import com.unsa.gs.globalstore.GlobalStore;
import com.unsa.gs.globalstore.economy.ItemQuote;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Separate from the trading protocol. No account, session, inventory or stack data on the wire. */
public final class QuotePackets {
    private QuotePackets() {}

    public record Request(String item, long serial) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GlobalStore.MODID, "quote_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
            (b, p) -> { b.writeUtf(p.item, 256); b.writeVarLong(p.serial); },
            b -> new Request(b.readUtf(256), b.readVarLong()));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Reply(long serial, ItemQuote quote) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(GlobalStore.MODID, "quote_reply"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.of(
            (b, p) -> {
                ItemQuote q = p.quote;
                b.writeVarLong(p.serial);
                b.writeEnum(q.kind());
                b.writeVarLong(q.ask());
                b.writeVarLong(q.base());
                b.writeVarLong(q.stock());
                b.writeByte(q.buyTax());
                b.writeByte(q.sellTax());
                b.writeVarLong(q.special());
            },
            b -> new Reply(b.readVarLong(), new ItemQuote(b.readEnum(ItemQuote.Kind.class),
                    b.readVarLong(), b.readVarLong(), b.readVarLong(), b.readUnsignedByte(),
                    b.readUnsignedByte(), b.readVarLong())));
        @Override public Type<Reply> type() { return TYPE; }
    }
}