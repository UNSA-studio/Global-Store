package com.unsa.gs.globalstore.capability;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.INBTSerializable;
import com.unsa.gs.globalstore.economy.Money;
/** Legacy attachment, retained only to migrate existing saved wallets once. */
public class PlayerAccount implements INBTSerializable<CompoundTag> {
    private long balance;
    public static final Codec<PlayerAccount> CODEC=RecordCodecBuilder.create(i->i.group(Codec.LONG.fieldOf("balance").forGetter(PlayerAccount::getBalance)).apply(i,PlayerAccount::new));
    public PlayerAccount(){this(0);}public PlayerAccount(long n){balance=Money.checked(n);}
    public long getBalance(){return balance;} public void setBalance(long n){balance=Money.checked(n);}
    public void addBalance(long n){balance=Money.add(balance,n);}
    public boolean subtractBalance(long n){Money.checked(n);if(n>balance)return false;balance-=n;return true;}
    @Override public CompoundTag serializeNBT(HolderLookup.Provider p){CompoundTag t=new CompoundTag();t.putLong("balance",balance);return t;}
    @Override public void deserializeNBT(HolderLookup.Provider p,CompoundTag t){balance=Money.checked(t.getLong("balance"));}
}
