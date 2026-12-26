package com.unsa.gs.globalstore.client;
import com.unsa.gs.globalstore.GlobalStore;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;
@EventBusSubscriber(modid=GlobalStore.MODID,value=Dist.CLIENT)
public final class KeyBindings {
 public static final KeyMapping OPEN=new KeyMapping("key.globalstore.open_market",InputConstants.Type.KEYSYM,GLFW.GLFW_KEY_G,"key.categories.globalstore");
 @SubscribeEvent public static void register(RegisterKeyMappingsEvent e){e.register(OPEN);}
}
