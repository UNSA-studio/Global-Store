package com.unsa.gs.globalstore.client;

import com.mojang.datafixers.util.Either;
import com.unsa.gs.globalstore.GlobalStore;
import com.unsa.gs.globalstore.economy.ItemQuote;
import com.unsa.gs.globalstore.economy.MarketBill;
import com.unsa.gs.globalstore.economy.Money;
import com.unsa.gs.globalstore.gui.ClientPreferences;
import com.unsa.gs.globalstore.network.Network;
import com.unsa.gs.globalstore.network.QuotePackets;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import static net.minecraft.ChatFormatting.*;

@EventBusSubscriber(modid = GlobalStore.MODID, value = Dist.CLIENT)
public final class MarketTooltip {
    private static final HoverQuotes CACHE = new HoverQuotes();
    private static Object connection;

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        connection = null;
        CACHE.clear();
    }

    // Gather only tooltips about to be rendered, not every item indexed by the recipe browser.
    @SubscribeEvent
    public static void gather(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !ClientPreferences.current().marketTooltips) return;
        Minecraft mc = Minecraft.getInstance();
        var current = mc.getConnection();
        if (current == null || mc.player == null || mc.level == null) return;
        if (connection != current) {
            CACHE.clear();
            connection = current;
            Network.quoteReceiver = reply -> CACHE.accept(reply.serial(), reply.quote(), Util.getMillis());
        }
        if (!current.hasChannel(QuotePackets.Request.TYPE) || !current.hasChannel(QuotePackets.Reply.TYPE)) return;
        String id = com.unsa.gs.globalstore.economy.StackIdentity.key(stack, mc.level.registryAccess());
        if (id.length() > 256) return;
        long now = Util.getMillis();
        long serial = CACHE.request(id, now);
        if (serial != 0) PacketDistributor.sendToServer(new QuotePackets.Request(id, serial));
        ItemQuote q = CACHE.get(id, now);
        if (q == null) {
            line(event, DARK_GRAY, "正在查询市价…");
            return;
        }
        if (q.special() > 0) line(event, GOLD, "限量特价  " + price(q.special()) + " / 件");
        switch (q.kind()) {
            case CLOSED -> line(event, DARK_GRAY, "交易已关闭");
            case UNPRICED -> line(event, DARK_GRAY, "暂无报价");
            case UNLISTED -> { }
            case BLACK -> line(event, LIGHT_PURPLE, q.ask() == 0 ? "黑市专售 · 暂无报价" : "黑市专售  " + price(q.ask()) + " / 件");
            case MARKET -> market(event, q, stack);
        }
    }

    private static void market(RenderTooltipEvent.GatherComponents event, ItemQuote q, ItemStack stack) {
        if (q.ask() < 1 || q.base() < 1 || q.ask() > Money.MAX / 4096 || q.base() > Money.MAX / 4096
                || q.buyTax() > 99 || q.sellTax() > 99) return;
        boolean standard = true; // A quote requires the exact full-component catalog key.
        line(event, GOLD, (standard ? "市价  " : "原品市价  ") + price(q.ask()) + " / 件" + (q.stock() <= 0 ? "  · 缺货" : ""));
        long net = q.payout(1);
        if (!standard) line(event, GRAY, "当前物品属性不同，不能按原品卖出");
        else line(event, GREEN, net == 0 ? "单件税后不足最小单位，请批量卖出" : "卖出实收  " + price(net) + " / 件");
        if (!Screen.hasShiftDown()) {
            line(event, DARK_GRAY, "Shift 查看含税价和库存");
            return;
        }
        int n = Math.clamp(stack.getCount(), 1, 4096);
        line(event, GRAY, "库存 " + q.stock() + "  ·  买税 " + q.buyTax() + "%  卖税 " + q.sellTax() + "%");
        line(event, AQUA, "买入 ×" + n + "  实付 " + price(q.payment(n)) + (n > q.stock() ? "  (库存不足)" : ""));
        if (standard) {
            line(event, GRAY, "卖出基价  " + price(q.base()) + " / 件");
            if (q.payout(n) > 0) line(event, GREEN, "卖出 ×" + n + "  实收 " + price(q.payout(n)));
        }
    }

    private static String price(long milli) { return MarketBill.show(milli) + " CC"; }

    private static void line(RenderTooltipEvent.GatherComponents event, ChatFormatting color, String text) {
        event.getTooltipElements().add(Either.left(Component.literal(text).withStyle(color)));
    }
}