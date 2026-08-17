package gg.drak.opendonut.leaderboards.gui;

import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.plugin.java.JavaPlugin;

public final class LeaderboardGuiBootstrap {
   private static final AtomicBoolean REGISTERED = new AtomicBoolean(false);

   private LeaderboardGuiBootstrap() {
   }

   public static void resetForPluginReload() {
      REGISTERED.set(false);
   }

   public static void ensureRegistered(JavaPlugin plugin) {
      if (plugin == null || !REGISTERED.compareAndSet(false, true)) {
         return;
      }
      plugin.getServer().getPluginManager().registerEvents(new LeaderboardGuiListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(new LeaderboardsHubGuiListener(), plugin);
   }
}
