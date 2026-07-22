package gg.drak.opendonut.duels;

import org.bukkit.plugin.Plugin;

public final class DuelBootstrap {
   private DuelBootstrap() {
   }

   public static void register(Plugin plugin) {
      plugin.getServer().getPluginManager().registerEvents(new DuelRuntimeListener(plugin), plugin);
      DuelAxGravesListener.register(plugin);
   }
}
