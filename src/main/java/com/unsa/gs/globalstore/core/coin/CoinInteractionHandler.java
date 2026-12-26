package com.unsa.gs.globalstore.core.coin;
import com.unsa.gs.globalstore.GlobalStore;
import com.unsa.gs.globalstore.economy.EconomyService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
@EventBusSubscriber(modid=GlobalStore.MODID)
public final class CoinInteractionHandler {
 public static boolean isDeposit(Player p,ItemStack stack){return p.isCrouching() && !stack.isEmpty() && stack.getItem() instanceof CoinItem;}
 public static void deposit(Player p,ItemStack stack){if(p instanceof ServerPlayer s){try{s.displayClientMessage(Component.literal(EconomyService.deposit(s,stack)),true);}catch(IllegalArgumentException|ArithmeticException ex){s.displayClientMessage(Component.literal("存入失败："+ex.getMessage()),true);}}}
 @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock e){if(isDeposit(e.getEntity(),e.getItemStack())){deposit(e.getEntity(),e.getItemStack());e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}}
 @SubscribeEvent public static void entity(PlayerInteractEvent.EntityInteract e){if(isDeposit(e.getEntity(),e.getItemStack())){deposit(e.getEntity(),e.getItemStack());e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}}
 @SubscribeEvent public static void specific(PlayerInteractEvent.EntityInteractSpecific e){if(isDeposit(e.getEntity(),e.getItemStack())){deposit(e.getEntity(),e.getItemStack());e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);}}
}
