package gg.drak.opendonut.gui;

import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import skido.KKo0o0oOK;
import skido.oOo0o0KKoOK;
import skido.oOo0o0oOK;

/**
 * Applies the shared GUI shell to legacy runtime shop and crate inventories.
 */
public final class RuntimeGuiSupport {
   private static final Field BUTTONS_FIELD;
   private static final Field PREV_ARROW_SLOT_FIELD;
   private static final Field NEXT_ARROW_SLOT_FIELD;
   private static final Field CURRENT_PAGE_FIELD;

   static {
      BUTTONS_FIELD = findField(KKo0o0oOK.class, "buttons");
      PREV_ARROW_SLOT_FIELD = findField(oOo0o0oOK.class, "prevArrowSlot");
      NEXT_ARROW_SLOT_FIELD = findField(oOo0o0oOK.class, "nextArrowSlot");
      CURRENT_PAGE_FIELD = findField(oOo0o0oOK.class, "currentPage");
   }

   private RuntimeGuiSupport() {
   }

   public static void applyShopLayout(oOo0o0oOK shop, String title) {
      Inventory inventory = shop.getInventory();
      if (inventory == null) {
         return;
      }

      int size = inventory.getSize();
      int backSlot = GuiLayout.defaultBackSlot(size);
      int prevSlot = GuiLayout.pagePrevSlot(backSlot);
      int nextSlot = GuiLayout.pageNextSlot(backSlot);

      int oldPrev = getIntField(shop, PREV_ARROW_SLOT_FIELD, prevSlot);
      int oldNext = getIntField(shop, NEXT_ARROW_SLOT_FIELD, nextSlot);
      int currentPage = getIntField(shop, CURRENT_PAGE_FIELD, 0);

      java.util.Set<Integer> buttonSlots = getButtonSlots(shop);
      boolean hasPrev = buttonSlots.contains(oldPrev);
      boolean hasNext = buttonSlots.contains(oldNext);
      Integer backHandlerSlot = findBackButtonSlot(buttonSlots, inventory, size, backSlot);

      Map<Integer, ItemStack> preserved = collectPreservedItems(inventory, buttonSlots, false);
      ItemStack[] contents = inventory.getContents();
      GuiLayout.fillShell(contents, size, CornerColor.fromDisplayText(title));
      restorePreserved(contents, preserved);
      inventory.setContents(contents);

      relocateButton(shop, oldPrev, prevSlot);
      relocateButton(shop, oldNext, nextSlot);
      if (backHandlerSlot != null) {
         relocateButton(shop, backHandlerSlot, backSlot);
      }
      setIntField(shop, PREV_ARROW_SLOT_FIELD, prevSlot);
      setIntField(shop, NEXT_ARROW_SLOT_FIELD, nextSlot);

      if (hasPrev) {
         inventory.setItem(prevSlot, GuiItems.pagePreviousButton(Math.max(1, currentPage)));
      }
      if (hasNext) {
         inventory.setItem(nextSlot, GuiItems.pageNextButton(currentPage + 2));
      }
      if (backHandlerSlot != null) {
         inventory.setItem(backSlot, GuiItems.returnButton());
      }
   }

   public static void applyCrateLayout(oOo0o0KKoOK crate, String title) {
      Inventory inventory = crate.getInventory();
      if (inventory == null) {
         return;
      }

      int size = inventory.getSize();
      Map<Integer, ItemStack> preserved = collectPreservedItems(inventory, getButtonSlots(crate), true);
      ItemStack[] contents = inventory.getContents();
      GuiLayout.fillShell(contents, size, CornerColor.fromDisplayText(title));
      restorePreserved(contents, preserved);

      contents[GuiLayout.defaultBalanceSlot(size)] = GuiItems.crateInfoButton();
      inventory.setContents(contents);
   }

   @SuppressWarnings("unchecked")
   private static Map<Integer, ?> getButtons(KKo0o0oOK gui) {
      try {
         return (Map<Integer, ?>) BUTTONS_FIELD.get(gui);
      } catch (ReflectiveOperationException exception) {
         return Map.of();
      }
   }

   private static java.util.Set<Integer> getButtonSlots(KKo0o0oOK gui) {
      return new java.util.HashSet<>(getButtons(gui).keySet());
   }

   private static Map<Integer, ItemStack> collectPreservedItems(
      Inventory inventory,
      java.util.Set<Integer> buttonSlots,
      boolean crate
   ) {
      Map<Integer, ItemStack> preserved = new HashMap<>();
      ItemStack[] contents = inventory.getContents();
      for (int slot = 0; slot < contents.length; slot++) {
         ItemStack item = contents[slot];
         if (item == null || item.getType().isAir()) {
            continue;
         }
         if (crate && isCrateFiller(item)) {
            continue;
         }
         if (!crate && isDecorativeFiller(item) && !buttonSlots.contains(slot)) {
            continue;
         }
         preserved.put(slot, item.clone());
      }
      return preserved;
   }

   private static void restorePreserved(ItemStack[] contents, Map<Integer, ItemStack> preserved) {
      for (Map.Entry<Integer, ItemStack> entry : preserved.entrySet()) {
         contents[entry.getKey()] = entry.getValue();
      }
   }

   private static boolean isDecorativeFiller(ItemStack item) {
      Material material = item.getType();
      if (material != Material.BLACK_STAINED_GLASS_PANE && material != Material.GRAY_STAINED_GLASS_PANE) {
         return false;
      }
      ItemMeta meta = item.getItemMeta();
      if (meta == null) {
         return true;
      }
      if (meta.hasLore() && meta.getLore() != null && !meta.getLore().isEmpty()) {
         return isFillerLore(meta.getLore());
      }
      String name = meta.getDisplayName();
      return name == null || name.isBlank() || name.equals(" ") || name.equals(LegacyColors.color(" "));
   }

   private static boolean isCrateFiller(ItemStack item) {
      return item.getType() == Material.GRAY_STAINED_GLASS_PANE;
   }

   private static boolean isFillerLore(java.util.List<String> lore) {
      for (String line : lore) {
         String plain = ChatColor.stripColor(line);
         if (plain != null && plain.toLowerCase().contains("filler slot")) {
            return true;
         }
      }
      return false;
   }

   private static Integer findBackButtonSlot(
      java.util.Set<Integer> buttonSlots,
      Inventory inventory,
      int size,
      int backSlot
   ) {
      if (buttonSlots.contains(backSlot)) {
         return backSlot;
      }

      int prevSlot = GuiLayout.pagePrevSlot(backSlot);
      int nextSlot = GuiLayout.pageNextSlot(backSlot);
      int bottomRowStart = size - 9;
      Integer fallback = null;
      for (int slot : buttonSlots) {
         if (slot == prevSlot || slot == nextSlot) {
            continue;
         }
         if (slot < bottomRowStart) {
            continue;
         }
         ItemStack item = inventory.getItem(slot);
         if (item == null) {
            continue;
         }
         Material type = item.getType();
         if (type == Material.OAK_DOOR || type == Material.RED_STAINED_GLASS_PANE) {
            return slot;
         }
         if (type == Material.ARROW && fallback == null) {
            fallback = slot;
         }
      }
      return fallback;
   }

   @SuppressWarnings({"rawtypes", "unchecked"})
   private static void relocateButton(KKo0o0oOK gui, int from, int to) {
      if (from == to) {
         return;
      }
      Map buttons = getButtons(gui);
      Object handler = buttons.remove(from);
      if (handler != null) {
         buttons.put(to, handler);
      }
   }

   private static int getIntField(Object target, Field field, int fallback) {
      if (field == null) {
         return fallback;
      }
      try {
         return field.getInt(target);
      } catch (ReflectiveOperationException exception) {
         return fallback;
      }
   }

   private static void setIntField(Object target, Field field, int value) {
      if (field == null) {
         return;
      }
      try {
         field.setInt(target, value);
      } catch (ReflectiveOperationException ignored) {
      }
   }

   private static Field findField(Class<?> type, String name) {
      Class<?> current = type;
      while (current != null) {
         try {
            Field field = current.getDeclaredField(name);
            field.setAccessible(true);
            return field;
         } catch (NoSuchFieldException ignored) {
            current = current.getSuperclass();
         }
      }
      return null;
   }
}
