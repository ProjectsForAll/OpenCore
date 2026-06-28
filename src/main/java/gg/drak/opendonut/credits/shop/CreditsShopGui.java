package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.credits.CreditsManager;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.PackageEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.TagShopEntry;
import gg.drak.opendonut.editor.EditorMenus;
import gg.drak.opendonut.tags.TagManager;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class CreditsShopGui implements InventoryHolder {
   public enum Mode {
      MAIN,
      TAGS,
      CUSTOM
   }

   private static final int PER_PAGE = EditorMenus.listContentSlots().length;

   private final Player player;
   private final Mode mode;
   private final int page;
   private Inventory inventory;
   private final Map<Integer, String> slotKeys = new HashMap<>();

   private CreditsShopGui(Player player, Mode mode, int page) {
      this.player = player;
      this.mode = mode;
      this.page = page;
   }

   public static CreditsShopGui main(Player player) {
      return new CreditsShopGui(player, Mode.MAIN, 0);
   }

   public static CreditsShopGui tags(Player player, int page) {
      return new CreditsShopGui(player, Mode.TAGS, page);
   }

   public static CreditsShopGui custom(Player player, int page) {
      return new CreditsShopGui(player, Mode.CUSTOM, page);
   }

   public void open() {
      this.slotKeys.clear();
      switch (this.mode) {
         case MAIN -> this.openMain();
         case TAGS -> this.openTags();
         case CUSTOM -> this.openCustom();
      }
      this.player.openInventory(this.inventory);
   }

   private void openMain() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#FFD700&lCredits Shop"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      ItemStack border = EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE);
      ItemStack inner = EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE);
      Arrays.fill(contents, inner);
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, border);

      CreditsManager credits = CreditsManager.getInstance();
      contents[4] = EditorMenus.button(
         Material.GOLD_INGOT,
         "#FFD700&lYour Credits",
         List.of("#AAAAAABalance: #FFD700" + credits.format(credits.getBalance(this.player)))
      );

      contents[20] = EditorMenus.button(
         Material.NAME_TAG,
         "#38C1FC&lTags",
         List.of(
            "#AAAAAABuy chat tags with credits.",
            "",
            "#00FC88Click to browse"
         )
      );
      this.slotKeys.put(20, "__tags__");

      contents[24] = EditorMenus.button(
         Material.COMMAND_BLOCK,
         "#FFED6A&lCustom Packages",
         List.of(
            "#AAAAAABuy command packages with credits.",
            "",
            "#00FC88Click to browse"
         )
      );
      this.slotKeys.put(24, "__custom__");

      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      this.inventory.setContents(contents);
   }

   private void openTags() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#38C1FC&lCredits Shop - Tags"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      ItemStack border = EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE);
      ItemStack inner = EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE);
      Arrays.fill(contents, inner);
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, border);

      CreditsShopManager shop = CreditsShopManager.getInstance();
      TagManager tags = TagManager.getInstance();
      List<TagShopEntry> entries = shop.getEnabledTagsForSale();
      int start = this.page * PER_PAGE;
      int end = Math.min(start + PER_PAGE, entries.size());
      int[] slots = EditorMenus.listContentSlots();

      for (int i = start; i < end; i++) {
         TagShopEntry entry = entries.get(i);
         int slot = slots[i - start];
         String display = tags.getDisplay(entry.tagId());
         boolean owned = tags.hasTagAccess(this.player, entry.tagId());
         contents[slot] = EditorMenus.button(
            owned ? Material.LIME_DYE : Material.NAME_TAG,
            display == null ? entry.tagId() : display,
            List.of(
               "#AAAAAAId: &f" + entry.tagId(),
               "#AAAAAAPrice: #FFD700" + CreditsManager.getInstance().format(entry.price()) + " credits",
               "",
               owned ? "#FF5555Already owned" : "#00FC88Click to purchase"
            )
         );
         this.slotKeys.put(slot, entry.tagId());
      }

      this.addPagination(contents, entries.size());
      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      this.slotKeys.put(EditorMenus.RETURN_SLOT, "__back_main__");
      this.inventory.setContents(contents);
   }

   private void openCustom() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#FFED6A&lCredits Shop - Custom"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      ItemStack border = EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE);
      ItemStack inner = EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE);
      Arrays.fill(contents, inner);
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, border);

      CreditsShopManager shop = CreditsShopManager.getInstance();
      List<PackageEntry> entries = shop.getEnabledPackages();
      int start = this.page * PER_PAGE;
      int end = Math.min(start + PER_PAGE, entries.size());
      int[] slots = EditorMenus.listContentSlots();

      for (int i = start; i < end; i++) {
         PackageEntry entry = entries.get(i);
         int slot = slots[i - start];
         contents[slot] = EditorMenus.button(
            Material.COMMAND_BLOCK,
            entry.displayName(),
            List.of(
               "#AAAAAAId: &f" + entry.packageId(),
               "#AAAAAAPrice: #FFD700" + CreditsManager.getInstance().format(entry.price()) + " credits",
               "",
               "#00FC88Click to purchase"
            )
         );
         this.slotKeys.put(slot, entry.packageId());
      }

      this.addPagination(contents, entries.size());
      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      this.slotKeys.put(EditorMenus.RETURN_SLOT, "__back_main__");
      this.inventory.setContents(contents);
   }

   private void addPagination(ItemStack[] contents, int totalEntries) {
      int totalPages = Math.max(1, (int) Math.ceil(totalEntries / (double) PER_PAGE));
      if (this.page > 0) {
         contents[45] = EditorMenus.button(Material.ARROW, "#FFED6APrevious Page", List.of("#bdc8c9Page " + this.page));
         this.slotKeys.put(45, "__page_prev__");
      }
      if (this.page + 1 < totalPages) {
         contents[53] = EditorMenus.button(Material.ARROW, "#FFED6ANext Page", List.of("#bdc8c9Page " + (this.page + 2)));
         this.slotKeys.put(53, "__page_next__");
      }
   }

   public Mode getMode() {
      return this.mode;
   }

   public int getPage() {
      return this.page;
   }

   public String getKeyAtSlot(int slot) {
      return this.slotKeys.get(slot);
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }
}
