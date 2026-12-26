package com.unsa.gs.globalstore.gui;
import com.google.gson.Gson;
import net.neoforged.fml.loading.FMLPaths;
import java.nio.file.*;
public final class ClientPreferences {
 public boolean animations=true,chartTooltips=true,marketTooltips=true;
 private static final class Holder {static final ClientPreferences INSTANCE=load();}
 public static ClientPreferences current(){return Holder.INSTANCE;}
 private static Path file(){return FMLPaths.CONFIGDIR.get().resolve("globalstore-client-ui.json");}
 public static ClientPreferences load(){try{if(Files.exists(file())){var p=new Gson().fromJson(Files.readString(file()),ClientPreferences.class);if(p!=null)return p;}}catch(Exception e){com.unsa.gs.globalstore.GlobalStore.LOGGER.warn("Could not read client UI preferences",e);}return new ClientPreferences();}
 public void save(){try{Files.createDirectories(file().getParent());Files.writeString(file(),new Gson().toJson(this));}catch(Exception e){throw new IllegalArgumentException("界面偏好保存失败",e);}}
}
