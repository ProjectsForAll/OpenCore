package gg.drak.opendonut.duels;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

/**
 * Cancels AxGraves grave creation for duel participants (soft-depend, reflection).
 */
public final class DuelAxGravesListener {
   private DuelAxGravesListener() {
   }

   public static void register(Plugin plugin) {
      if (Bukkit.getPluginManager().getPlugin("AxGraves") == null) {
         return;
      }

      Class<? extends Event> eventClass;
      try {
         @SuppressWarnings("unchecked")
         Class<? extends Event> loaded =
            (Class<? extends Event>) Class.forName("com.artillexstudios.axgraves.api.events.GravePreSpawnEvent");
         eventClass = loaded;
      } catch (ClassNotFoundException missing) {
         plugin.getLogger().warning("[Duels] AxGraves is present but GravePreSpawnEvent was not found.");
         return;
      }

      EventExecutor executor = (listener, event) -> {
         try {
            Object playerObj = event.getClass().getMethod("getPlayer").invoke(event);
            if (!(playerObj instanceof Player player)) {
               return;
            }
            if (!DuelSafety.shouldBlockGraves(player)) {
               return;
            }
            event.getClass().getMethod("setCancelled", boolean.class).invoke(event, true);
         } catch (ReflectiveOperationException exception) {
            plugin.getLogger().warning("[Duels] Failed to cancel AxGraves spawn: " + exception.getMessage());
         }
      };

      Bukkit.getPluginManager().registerEvent(
         eventClass,
         new Listener() {},
         EventPriority.HIGHEST,
         executor,
         plugin,
         true
      );
      plugin.getLogger().info("[Duels] Hooked AxGraves GravePreSpawnEvent.");
   }
}
