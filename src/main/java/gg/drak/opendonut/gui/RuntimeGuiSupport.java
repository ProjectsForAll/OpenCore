package gg.drak.opendonut.gui;

import gg.drak.opendonut.shop.ShopBuyMetadataSupport;
import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import skido.KKo0o0oOK;
import skido.Ko0KKoOoOK;
import skido.oOo0o0KKoOK;
import skido.oOo0o0oOK;

/**
 * Applies the shared GUI shell (black border, colored corners, air interior)
 * to every legacy runtime inventory that extends {@link KKo0o0oOK}.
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

   public static void applyLegacyLayout(KKo0o0oOK gui, String title) {
      if (gui instanceof oOo0o0oOK shop) {
         applyShopLayout(shop, title);
      } else if (gui instanceof oOo0o0KKoOK crate) {
         applyCrateLayout(crate, title);
      } else {
         applyGenericLayout(gui, title);
      }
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
      // Drop nav/back items from preserved; they are rewritten into standard slots below.
      preserved.remove(oldPrev);
      preserved.remove(oldNext);
      if (backHandlerSlot != null) {
         preserved.remove(backHandlerSlot);
      }

      ItemStack[] contents = GuiLayout.createShell(size, CornerColor.fromDisplayText(title));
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

      if (shop instanceof Ko0KKoOoOK categoryShop) {
         ShopBuyMetadataSupport.rewriteBuyButtons(categoryShop);
      }
   }

   public static void applyCrateLayout(oOo0o0KKoOK crate, String title) {
      Inventory inventory = crate.getInventory();
      if (inventory == null) {
         return;
      }

      int size = inventory.getSize();
      Map<Integer, ItemStack> preserved = collectPreservedItems(inventory, getButtonSlots(crate), true);
      ItemStack[] contents = GuiLayout.createShell(size, CornerColor.fromDisplayText(title));
      restorePreserved(contents, preserved);

      contents[GuiLayout.defaultBalanceSlot(size)] = GuiItems.crateInfoButton();
      inventory.setContents(contents);
   }

   public static void applyGenericLayout(KKo0o0oOK gui, String title) {
      Inventory inventory = gui.getInventory();
      if (inventory == null) {
         return;
      }

      int size = inventory.getSize();
      int backSlot = GuiLayout.defaultBackSlot(size);
      java.util.Set<Integer> buttonSlots = getButtonSlots(gui);
      Integer backHandlerSlot = findBackButtonSlot(buttonSlots, inventory, size, backSlot);

      Map<Integer, ItemStack> preserved = collectPreservedItems(inventory, buttonSlots, false);
      if (backHandlerSlot != null) {
         preserved.remove(backHandlerSlot);
      }

      ItemStack[] contents = GuiLayout.createShell(size, CornerColor.fromDisplayText(title));
      restorePreserved(contents, preserved);

      if (backHandlerSlot != null) {
         relocateButton(gui, backHandlerSlot, backSlot);
         contents[backSlot] = GuiItems.returnButton();
      }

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
         if (!crate && isDecorativeFiller(item)) {
            continue;
         }
         preserved.put(slot, sanitizePreserved(item.clone()));
      }
      return preserved;
   }

   private static ItemStack sanitizePreserved(ItemStack item) {
      ItemMeta meta = item.getItemMeta();
      if (meta == null || !meta.hasLore() || meta.getLore() == null) {
         return item;
      }
      java.util.List<String> lore = meta.getLore();
      java.util.List<String> cleaned = new java.util.ArrayList<>(lore.size());
      boolean changed = false;
      for (String line : lore) {
         String plain = ChatColor.stripColor(line);
         if (plain != null && plain.toLowerCase().contains("filler slot")) {
            changed = true;
            continue;
         }
         cleaned.add(line);
      }
      if (changed) {
         meta.setLore(cleaned.isEmpty() ? null : cleaned);
         item.setItemMeta(meta);
      }
      return item;
   }

   private static void restorePreserved(ItemStack[] contents, Map<Integer, ItemStack> preserved) {
      for (Map.Entry<Integer, ItemStack> entry : preserved.entrySet()) {
         int slot = entry.getKey();
         if (slot >= 0 && slot < contents.length) {
            contents[slot] = entry.getValue();
         }
      }
   }

   /**
    * Glass-pane shell/filler items produced by the shared GUI builder.
    * Sell inventories must never price or return these to the player.
    */
   public static boolean isDecorativeFiller(ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return false;
      }
      Material material = item.getType();
      if (!isStainedGlassPane(material)) {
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

   private static boolean isStainedGlassPane(Material material) {
      return material.name().endsWith("_STAINED_GLASS_PANE") || material == Material.GLASS_PANE;
   }

   private static boolean isCrateFiller(ItemStack item) {
      return isStainedGlassPane(item.getType());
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
         ItemStack atBack = inventory.getItem(backSlot);
         if (atBack != null && isBackLike(atBack.getType())) {
            return backSlot;
         }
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

   private static boolean isBackLike(Material type) {
      return type == Material.OAK_DOOR
         || type == Material.RED_STAINED_GLASS_PANE
         || type == Material.ARROW
         || type == Material.BARRIER;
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
