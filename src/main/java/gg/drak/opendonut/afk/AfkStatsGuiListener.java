package gg.drak.opendonut.afk;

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
 * Injects AFK Time and Real Playtime into the legacy /stats GUI.
 */
public final class AfkStatsGuiListener implements Listener {
   public static final int AFK_TIME_SLOT = 23;
   public static final int REAL_PLAYTIME_SLOT = 24;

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
         placeItems(player.getOpenInventory().getTopInventory(), target);
      });
   }

   @EventHandler(priority = EventPriority.LOWEST)
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof oOKoOKoOoOK)) {
         return;
      }
      int slot = event.getRawSlot();
      if (slot == AFK_TIME_SLOT || slot == REAL_PLAYTIME_SLOT) {
         event.setCancelled(true);
      }
   }

   private static void placeItems(Inventory inventory, OfflinePlayer target) {
      AfkService service = AfkService.getInstance();
      if (service == null || !service.isFeatureEnabled() || inventory == null) {
         return;
      }

      if (inventory.getSize() > AFK_TIME_SLOT) {
         long afkMs = service.getAfkTimeMs(target);
         inventory.setItem(
            AFK_TIME_SLOT,
            namedItem(Material.RED_BED, "#00FC88ᴀꜰᴋ ᴛɪᴍᴇ", AfkFormat.formatMillis(afkMs))
         );
      }

      if (inventory.getSize() > REAL_PLAYTIME_SLOT) {
         long realMs = service.getRealPlaytimeMs(target);
         inventory.setItem(
            REAL_PLAYTIME_SLOT,
            namedItem(Material.CLOCK, "#00FC88ʀᴇᴀʟ ᴘʟᴀʏᴛɪᴍᴇ", AfkFormat.formatMillis(realMs))
         );
      }
   }

   private static ItemStack namedItem(Material material, String name, String value) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color(name));
         meta.setLore(List.of(LegacyColors.color("#AAAAAA" + value)));
         item.setItemMeta(meta);
      }
      return item;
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
