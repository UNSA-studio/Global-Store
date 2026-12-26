package com.unsa.gs.globalstore.economy;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
/** Exact-component inventory plan. No item is removed, normalized or dropped before all checks pass. */
public final class InventoryTrade {
 private final ServerPlayer player; private final ItemStack[] before=new ItemStack[36],after=new ItemStack[36];
 public InventoryTrade(ServerPlayer p){player=p;for(int i=0;i<36;i++){before[i]=p.getInventory().getItem(i).copy();after[i]=before[i].copy();}}
 public void remove(ItemStack prototype,int count){
  for(int i=0;i<36 && count>0;i++)if(ItemStack.isSameItemSameComponents(after[i],prototype)){int n=Math.min(count,after[i].getCount());after[i].shrink(n);count-=n;}
  if(count!=0)throw new IllegalArgumentException("数量不足：只收购未改名、无附魔、无额外组件的同类物品；不会消耗你的装备或容器内容");
 }
 public void give(ItemStack prototype,int count){
  for(int i=0;i<36 && count>0;i++)if(!after[i].isEmpty() && ItemStack.isSameItemSameComponents(after[i],prototype)){int n=Math.min(count,Math.max(0,after[i].getMaxStackSize()-after[i].getCount()));after[i].grow(n);count-=n;}
  for(int i=0;i<36 && count>0;i++)if(after[i].isEmpty()){int n=Math.min(count,prototype.getMaxStackSize());after[i]=prototype.copyWithCount(n);count-=n;}
  if(count!=0)throw new IllegalArgumentException("背包空间不足，未扣款；请整理主背包后重试");
 }
 public void commit(){for(int i=0;i<36;i++){ItemStack live=player.getInventory().getItem(i);if(live.getCount()!=before[i].getCount() || !ItemStack.isSameItemSameComponents(live,before[i]))throw new IllegalStateException("Inventory changed during transaction");}for(int i=0;i<36;i++)player.getInventory().setItem(i,after[i]);player.getInventory().setChanged();player.containerMenu.broadcastChanges();}
}
