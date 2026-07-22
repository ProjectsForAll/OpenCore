package gg.drak.opendonut.duels;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.Plugin;
import skido.oOKo0oOo0K;
import skido.oOKoOoOK;

/**
 * Keeps duel fight copies armed and strips death drops as a safety net.
 */
public final class DuelRuntimeListener implements Listener {
   public DuelRuntimeListener(Plugin plugin) {
      oOKoOoOK.getInstance().runTimer(this::armPendingFightCopies, 5L, 5L);
   }

   private void armPendingFightCopies() {
      oOKo0oOo0K manager = oOKo0oOo0K.getInstance();
      if (manager == null) {
         return;
      }
      for (Player player : Bukkit.getOnlinePlayers()) {
         UUID uuid = player.getUniqueId();
         if (manager.isInDuel(uuid) && !DuelSafety.hasSnapshot(uuid)) {
            DuelSafety.armFightCopies(player);
         }
      }
   }

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onDuelDeath(PlayerDeathEvent event) {
      Player player = event.getEntity();
      if (!DuelSafety.isInDuel(player.getUniqueId()) && !DuelSafety.shouldBlockGraves(player)) {
         return;
      }

      event.setKeepInventory(true);
      event.setKeepLevel(true);
      event.getDrops().clear();
      event.setDroppedExp(0);
      event.deathMessage(null);
   }
}
