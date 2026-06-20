package gg.drak.opendonut.staff;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

public final class PlayerFreezeManager {
   private static final PlayerFreezeManager INSTANCE = new PlayerFreezeManager();
   private final Set<UUID> frozenPlayers = ConcurrentHashMap.newKeySet();
   private final Map<UUID, String> frozenBy = new ConcurrentHashMap<>();

   private PlayerFreezeManager() {
   }

   public static PlayerFreezeManager getInstance() {
      return INSTANCE;
   }

   public boolean isFrozen(Player player) {
      return frozenPlayers.contains(player.getUniqueId());
   }

   public boolean toggleFreeze(Player target, String staffName) {
      UUID uuid = target.getUniqueId();
      if (frozenPlayers.remove(uuid)) {
         frozenBy.remove(uuid);
         return false;
      }

      frozenPlayers.add(uuid);
      frozenBy.put(uuid, staffName);
      return true;
   }

   public void unfreeze(Player player) {
      frozenPlayers.remove(player.getUniqueId());
      frozenBy.remove(player.getUniqueId());
   }

   public void clearOnQuit(Player player) {
      frozenPlayers.remove(player.getUniqueId());
      frozenBy.remove(player.getUniqueId());
   }
}
