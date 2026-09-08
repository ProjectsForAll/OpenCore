package gg.drak.opendonut.duels;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import gg.drak.opendonut.util.ChatText;
import skido.oOKo0KKoOK;
import skido.oOKo0oOo0K;
import skido.oOo0o0o0KoOK;

/**
 * Safe-duel helpers: real inventory snapshots, fight copies, and shared finish/leave flow.
 */
public final class DuelSafety {
   private static final Map<UUID, Snapshot> SNAPSHOTS = new ConcurrentHashMap<>();
   private static final Map<UUID, Long> RECENT_DUEL_UNTIL = new ConcurrentHashMap<>();

   private DuelSafety() {
   }

   public static boolean isInDuel(UUID uuid) {
      oOKo0oOo0K manager = oOKo0oOo0K.getInstance();
      return manager != null && manager.isInDuel(uuid);
   }

   public static boolean shouldBlockGraves(Player player) {
      if (player == null) {
         return false;
      }
      UUID uuid = player.getUniqueId();
      if (isInDuel(uuid)) {
         return true;
      }
      Long until = RECENT_DUEL_UNTIL.get(uuid);
      return until != null && until > System.currentTimeMillis();
   }

   public static void markRecentDuel(UUID uuid) {
      RECENT_DUEL_UNTIL.put(uuid, System.currentTimeMillis() + 15_000L);
   }

   public static void armFightCopies(Player player) {
      if (player == null || !player.isOnline()) {
         return;
      }
      UUID uuid = player.getUniqueId();
      if (SNAPSHOTS.containsKey(uuid)) {
         return;
      }

      PlayerInventory inventory = player.getInventory();
      Snapshot snapshot = Snapshot.capture(player);
      SNAPSHOTS.put(uuid, snapshot);

      inventory.clear();
      inventory.setContents(cloneContents(snapshot.contents));
      inventory.setArmorContents(cloneContents(snapshot.armor));
      inventory.setItemInOffHand(cloneItem(snapshot.offhand));
      player.setExp(snapshot.exp);
      player.setLevel(snapshot.level);
      player.setTotalExperience(snapshot.totalExperience);
      player.setHealth(Math.min(maxHealth(player), snapshot.health));
      player.setFoodLevel(snapshot.foodLevel);
      player.setSaturation(snapshot.saturation);
      player.updateInventory();
   }

   public static void restoreOriginalInventory(Player player) {
      if (player == null) {
         return;
      }
      Snapshot snapshot = SNAPSHOTS.remove(player.getUniqueId());
      markRecentDuel(player.getUniqueId());
      if (snapshot == null || !player.isOnline()) {
         return;
      }

      PlayerInventory inventory = player.getInventory();
      inventory.clear();
      inventory.setContents(cloneContents(snapshot.contents));
      inventory.setArmorContents(cloneContents(snapshot.armor));
      inventory.setItemInOffHand(cloneItem(snapshot.offhand));
      player.setExp(snapshot.exp);
      player.setLevel(snapshot.level);
      player.setTotalExperience(snapshot.totalExperience);
      try {
         player.setHealth(Math.min(maxHealth(player), Math.max(1.0D, snapshot.health)));
      } catch (IllegalArgumentException ignored) {
         player.setHealth(maxHealth(player));
      }
      player.setFoodLevel(snapshot.foodLevel);
      player.setSaturation(snapshot.saturation);
      player.setFireTicks(0);
      player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
      player.updateInventory();
   }

   public static void discardSnapshot(UUID uuid) {
      SNAPSHOTS.remove(uuid);
      markRecentDuel(uuid);
   }

   public static boolean hasSnapshot(UUID uuid) {
      return SNAPSHOTS.containsKey(uuid);
   }

   public static void sendReturningHint(Player player, int seconds) {
      if (player == null || !player.isOnline()) {
         return;
      }
      String message = oOo0o0o0KoOK.get("duels.returning", "#AAAAAAReturning in #38C1FC%seconds%s#AAAAAA...");
      ChatText.sendActionBarAndChat(player, message.replace("%seconds%", String.valueOf(seconds)));
   }

   public static Location oldLocation(oOKo0KKoOK duel, UUID uuid) {
      return duel == null ? null : duel.getOldLocation(uuid);
   }

   public static GameMode oldGameMode(oOKo0KKoOK duel, UUID uuid) {
      GameMode mode = duel == null ? null : duel.getOldGameMode(uuid);
      return mode == null ? GameMode.SURVIVAL : mode;
   }

   private static ItemStack[] cloneContents(ItemStack[] source) {
      if (source == null) {
         return new ItemStack[0];
      }
      ItemStack[] clone = new ItemStack[source.length];
      for (int i = 0; i < source.length; i++) {
         clone[i] = cloneItem(source[i]);
      }
      return clone;
   }

   private static ItemStack cloneItem(ItemStack item) {
      return item == null || item.getType().isAir() ? null : item.clone();
   }

   private static double maxHealth(Player player) {
      var attribute = player.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
      return attribute == null ? 20.0D : attribute.getValue();
   }

   private record Snapshot(
      ItemStack[] contents,
      ItemStack[] armor,
      ItemStack offhand,
      float exp,
      int level,
      int totalExperience,
      double health,
      int foodLevel,
      float saturation
   ) {
      static Snapshot capture(Player player) {
         PlayerInventory inventory = player.getInventory();
         return new Snapshot(
            cloneContents(inventory.getContents()),
            cloneContents(inventory.getArmorContents()),
            cloneItem(inventory.getItemInOffHand()),
            player.getExp(),
            player.getLevel(),
            player.getTotalExperience(),
            player.getHealth(),
            player.getFoodLevel(),
            player.getSaturation()
         );
      }
   }
}
