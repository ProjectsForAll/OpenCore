package gg.drak.opendonut.karma;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Field;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import skido.oOKoOKoOoOK;

/**
 * Injects a karma button into the legacy /stats GUI.
 */
public final class KarmaStatsGuiListener implements Listener {
   public static final int KARMA_SLOT = 22;

   private static final Field TARGET_FIELD;

   static {
      Field field = null;
      try {
         field = oOKoOKoOoOK.class.getDeclaredField("target");
         field.setAccessible(true);
      } catch (ReflectiveOperationException ignored) {
      }
      TARGET_FIELD = field;
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onOpen(InventoryOpenEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof oOKoOKoOoOK statsGui)) {
         return;
      }
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }

      OfflinePlayer target = resolveTarget(statsGui);
      if (target == null) {
         return;
      }

      DonutSMPCore plugin = DonutSMPCore.getInstance();
      plugin.getServer().getScheduler().runTask(plugin, () -> {
         if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof oOKoOKoOoOK current)) {
            return;
         }
         if (current != statsGui) {
            return;
         }
         placeKarmaItem(player.getOpenInventory().getTopInventory(), target);
      });
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof oOKoOKoOoOK)) {
         return;
      }
      if (event.getRawSlot() == KARMA_SLOT) {
         event.setCancelled(true);
      }
   }

   private static void placeKarmaItem(Inventory inventory, OfflinePlayer target) {
      KarmaService service = KarmaService.getInstance();
      if (service == null || inventory == null || inventory.getSize() <= KARMA_SLOT) {
         return;
      }

      long karma = service.getKarma(target);
      ItemStack item = new ItemStack(Material.NETHER_STAR);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color("#00FC88ᴋᴀʀᴍᴀ"));
         meta.setLore(List.of(LegacyColors.color("#AAAAAA" + service.format(karma))));
         item.setItemMeta(meta);
      }
      inventory.setItem(KARMA_SLOT, item);
   }

   private static OfflinePlayer resolveTarget(oOKoOKoOoOK gui) {
      if (TARGET_FIELD == null) {
         return null;
      }
      try {
         Object value = TARGET_FIELD.get(gui);
         return value instanceof OfflinePlayer offline ? offline : null;
      } catch (IllegalAccessException exception) {
         return null;
      }
   }
}
