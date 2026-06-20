package gg.drak.opendonut.fixes;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import skido.KKo0Ko0K;
import skido.Ko0o0oOo0K;
import skido.Ko0oOoOo0K;
import skido.KoOo0o0K;
import skido.KoOo0oOo0K;
import skido.o0o0o0o0KoOK;
import skido.oOo0o0KoOK;
import skido.oOoOo0KKoOK;

/**
 * Left click cycles filter/sort down (default jar behaviour). Right click cycles up.
 */
public final class GuiFilterDirectionListener implements Listener {
   private static final int SORT_SLOT = 47;
   private static final int FILTER_SLOT = 48;
   private static final Pattern PAGE_PATTERN = Pattern.compile("(?i)page\\s*(\\d+)");

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onInventoryClick(InventoryClickEvent event) {
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (!event.getClick().isRightClick()) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot != SORT_SLOT && rawSlot != FILTER_SLOT) {
         return;
      }

      Inventory top = event.getView().getTopInventory();
      if (top.getSize() != 54) {
         return;
      }

      ItemStack clicked = event.getCurrentItem();
      if (clicked == null || clicked.getType().isAir()) {
         return;
      }

      boolean sortClick = rawSlot == SORT_SLOT;
      Material expected = sortClick ? Material.CAULDRON : Material.HOPPER;
      if (clicked.getType() != expected) {
         return;
      }

      ItemMeta meta = clicked.getItemMeta();
      if (meta == null || meta.getLore() == null || meta.getLore().isEmpty()) {
         return;
      }

      List<String> options = parseOptions(meta.getLore());
      if (options.size() < 2) {
         return;
      }

      String selected = parseSelectedOption(meta.getLore(), options);
      int index = options.indexOf(selected);
      if (index < 0) {
         index = 0;
      }

      int newIndex = (index - 1 + options.size()) % options.size();
      String newValue = options.get(newIndex);
      event.setCancelled(true);

      if (reopenAuctionGui(player, top, sortClick, newIndex)) {
         return;
      }

      String plainTitle = ChatColor.stripColor(event.getView().getTitle());
      if (plainTitle == null) {
         return;
      }

      if (isOrdersGui(plainTitle)) {
         reopenOrdersGui(player, plainTitle, top, sortClick, newValue);
         return;
      }

      if (isWorthGui(plainTitle)) {
         reopenWorthGui(player, plainTitle, top, sortClick, newValue);
      }
   }

   private static boolean reopenAuctionGui(Player player, Inventory top, boolean sortClick, int newIndex) {
      Optional<KoOo0oOo0K> handler = Ko0o0oOo0K.getInstance().getHandler(top);
      if (handler.isEmpty() || !(handler.get() instanceof KoOo0o0K auction)) {
         return false;
      }

      try {
         if (sortClick) {
            oOoOo0KKoOK[] values = oOoOo0KKoOK.values();
            setField(auction, "currentSort", values[newIndex % values.length]);
         } else {
            oOo0o0KoOK[] values = oOo0o0KoOK.values();
            setField(auction, "currentFilter", values[newIndex % values.length]);
         }
         setField(auction, "page", 0);
         auction.decorate();
      } catch (ReflectiveOperationException ex) {
         new KoOo0o0K(player).open();
      }
      return true;
   }

   private static void reopenOrdersGui(Player player, String title, Inventory top, boolean sortClick, String newValue) {
      int page = parsePage(title, 1);
      String sort = sortClick ? newValue : readCurrentOrdersSort(top);
      String filter = sortClick ? readCurrentOrdersFilter(top) : newValue;
      String search = readOrdersSearchQuery(top);
      new Ko0oOoOo0K(player, page, sort, filter, search).open();
   }

   private static void reopenWorthGui(Player player, String title, Inventory top, boolean sortClick, String newValue) {
      int page = parsePage(title, 0);
      String sort = sortClick ? newValue : readCurrentWorthSort(top);
      String filter = sortClick ? readCurrentWorthFilter(top) : newValue;
      new o0o0o0o0KoOK(player, page, sort, filter).open();
   }

   private static String readCurrentOrdersSort(Inventory top) {
      return readSelectedOptionFromSlot(top, KKo0Ko0K.sortSlot, KKo0Ko0K.sortDisplayNames);
   }

   private static String readCurrentOrdersFilter(Inventory top) {
      return readSelectedOptionFromSlot(top, KKo0Ko0K.filterSlot, KKo0Ko0K.filterDisplayNames);
   }

   private static String readCurrentWorthSort(Inventory top) {
      return readSelectedOptionFromSlot(top, SORT_SLOT, null);
   }

   private static String readCurrentWorthFilter(Inventory top) {
      return readSelectedOptionFromSlot(top, FILTER_SLOT, null);
   }

   private static String readSelectedOptionFromSlot(Inventory inventory, int slot, List<String> fallbackOptions) {
      ItemStack item = inventory.getItem(slot);
      if (item == null || item.getItemMeta() == null || item.getItemMeta().getLore() == null) {
         if (fallbackOptions != null && !fallbackOptions.isEmpty()) {
            return fallbackOptions.get(0);
         }
         return "";
      }

      List<String> lore = item.getItemMeta().getLore();
      List<String> options = fallbackOptions != null && !fallbackOptions.isEmpty() ? fallbackOptions : parseOptions(lore);
      return parseSelectedOption(lore, options);
   }

   private static String readOrdersSearchQuery(Inventory top) {
      ItemStack search = top.getItem(KKo0Ko0K.searchSlot);
      if (search == null || search.getItemMeta() == null || search.getItemMeta().getLore() == null) {
         return "";
      }

      for (String line : search.getItemMeta().getLore()) {
         String plain = ChatColor.stripColor(line);
         if (plain == null) {
            continue;
         }
         plain = plain.trim();
         if (plain.startsWith("(") && plain.endsWith(")")) {
            return plain.substring(1, plain.length() - 1).trim();
         }
      }
      return "";
   }

   private static List<String> parseOptions(List<String> lore) {
      List<String> options = new ArrayList<>();
      for (String line : lore) {
         String option = extractBulletOption(line);
         if (option != null) {
            options.add(option);
         }
      }
      return options;
   }

   private static String parseSelectedOption(List<String> lore, List<String> options) {
      for (String line : lore) {
         if (line == null || !line.contains("•") || !isSelectedLine(line)) {
            continue;
         }
         String option = extractBulletOption(line);
         if (option != null) {
            return option;
         }
      }
      return options.isEmpty() ? "" : options.get(0);
   }

   private static String extractBulletOption(String line) {
      String plain = ChatColor.stripColor(line);
      if (plain == null) {
         return null;
      }
      int bullet = plain.indexOf('•');
      if (bullet < 0) {
         return null;
      }
      return plain.substring(bullet + 1).trim();
   }

   private static boolean isSelectedLine(String line) {
      String lower = line.toLowerCase(Locale.ROOT);
      return lower.contains("00fc88") || line.contains("§a") || line.contains("§2");
   }

   private static boolean isOrdersGui(String title) {
      String lower = title.toLowerCase(Locale.ROOT);
      return lower.contains("order") || title.contains("ᴏʀᴅᴇʀ");
   }

   private static boolean isWorthGui(String title) {
      String lower = title.toLowerCase(Locale.ROOT);
      return lower.contains("item prices") || lower.contains("item price");
   }

   private static int parsePage(String title, int defaultPage) {
      Matcher matcher = PAGE_PATTERN.matcher(title);
      if (matcher.find()) {
         try {
            return Integer.parseInt(matcher.group(1));
         } catch (NumberFormatException ignored) {
         }
      }
      return defaultPage;
   }

   private static void setField(Object target, String fieldName, Object value) throws ReflectiveOperationException {
      Field field = findField(target.getClass(), fieldName);
      field.setAccessible(true);
      field.set(target, value);
   }

   private static Field findField(Class<?> type, String fieldName) throws NoSuchFieldException {
      Class<?> current = type;
      while (current != null) {
         try {
            return current.getDeclaredField(fieldName);
         } catch (NoSuchFieldException ignored) {
            current = current.getSuperclass();
         }
      }
      throw new NoSuchFieldException(fieldName);
   }
}
