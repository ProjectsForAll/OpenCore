package gg.drak.opendonut.menu;

import org.bukkit.plugin.java.JavaPlugin;

public final class YamlMenuBootstrap {
   private static boolean listenerRegistered;

   private YamlMenuBootstrap() {
   }

   public static void resetForPluginReload() {
      listenerRegistered = false;
   }

   public static void ensureListener(JavaPlugin plugin) {
      if (listenerRegistered) {
         return;
      }
      plugin.getServer().getPluginManager().registerEvents(new YamlMenuGuiListener(), plugin);
      listenerRegistered = true;
   }
}
