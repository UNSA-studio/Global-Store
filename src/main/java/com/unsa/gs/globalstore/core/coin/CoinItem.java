package com.unsa.gs.globalstore.core.coin;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import java.util.List;
public class CoinItem extends Item {
 private final long coinValue;
 public CoinItem(Rarity rarity,long value){super(new Item.Properties().rarity(rarity).stacksTo(64));coinValue=value;}
 public long getCoinValue(){return coinValue;}
 @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){ItemStack stack=player.getItemInHand(hand);if(CoinInteractionHandler.isDeposit(player,stack)){CoinInteractionHandler.deposit(player,stack);return InteractionResultHolder.sidedSuccess(stack,level.isClientSide());}return InteractionResultHolder.pass(stack);}
 @Override public void appendHoverText(ItemStack stack,TooltipContext ctx,List<Component> tips,TooltipFlag flag){tips.add(Component.literal("面值："+String.format("%,d",coinValue)+" CC").withStyle(net.minecraft.ChatFormatting.GOLD));tips.add(Component.literal("整叠："+String.format("%,d",coinValue*stack.getCount())+" CC").withStyle(net.minecraft.ChatFormatting.GRAY));tips.add(Component.literal("潜行 + 右键：存入整叠 · 银行选择面值铸币").withStyle(net.minecraft.ChatFormatting.DARK_AQUA));}
}
