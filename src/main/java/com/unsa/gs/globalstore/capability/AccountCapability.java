package com.unsa.gs.globalstore.capability;
import com.unsa.gs.globalstore.GlobalStore;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.attachment.AttachmentType;
import java.util.function.Supplier;
public final class AccountCapability {
 public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS=DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES,GlobalStore.MODID);
 public static final Supplier<AttachmentType<PlayerAccount>> PLAYER_ACCOUNT=ATTACHMENTS.register("player_account",()->AttachmentType.builder(() -> new PlayerAccount()).serialize(PlayerAccount.CODEC).copyOnDeath().build());
}
