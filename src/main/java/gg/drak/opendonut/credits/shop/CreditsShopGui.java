package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.credits.CreditsManager;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.PackageEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.TagShopEntry;
import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.EditorInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.tags.TagManager;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CreditsShopGui extends EditorInventoryGui {
   public enum Mode {
      MAIN,
      TAGS,
      CUSTOM
   }

   private static final int MAIN_SIZE = GuiLayout.SIZE_SMALL;
   private static final int MAIN_TAGS_SLOT = 11;
   private static final int MAIN_CUSTOM_SLOT = 15;

   private final Mode mode;
   private final int page;

   private CreditsShopGui(Player player, Mode mode, int page) {
      super(player, CornerColor.YELLOW);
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
      switch (this.mode) {
         case MAIN -> this.openMain();
         case TAGS -> this.openTags();
         case CUSTOM -> this.openCustom();
      }
   }

   private void openMain() {
      ItemStack[] contents = this.beginShell(MAIN_SIZE, "#FFD700&lCredits Shop");

      CreditsManager credits = CreditsManager.getInstance();
      this.placeBalanceHeader(contents, credits.format(credits.getBalance(this.player)) + " credits");

      contents[MAIN_TAGS_SLOT] = GuiItems.button(
         Material.NAME_TAG,
         "#38C1FC&lTags",
         List.of(
            "#AAAAAABuy chat tags with credits.",
            "",
            "#00FC88Click to browse"
         )
      );
      this.bindSlot(MAIN_TAGS_SLOT, "__tags__");

      contents[MAIN_CUSTOM_SLOT] = GuiItems.button(
         Material.COMMAND_BLOCK,
         "#FFED6A&lCustom Packages",
         List.of(
            "#AAAAAABuy command packages with credits.",
            "",
            "#00FC88Click to browse"
         )
      );
      this.bindSlot(MAIN_CUSTOM_SLOT, "__custom__");

      this.placeReturnButton(contents);
      this.finishAndOpen(contents);
   }

   private void openTags() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, "#38C1FC&lCredits Shop - Tags");

      CreditsManager credits = CreditsManager.getInstance();
      this.placeBalanceHeader(contents, credits.format(credits.getBalance(this.player)) + " credits");

      CreditsShopManager shop = CreditsShopManager.getInstance();
      TagManager tags = TagManager.getInstance();
      List<TagShopEntry> entries = shop.getEnabledTagsForSale();
      int[] slots = GuiLayout.listContentSlots(contents.length);
      int perPage = slots.length;
      int start = this.page * perPage;
      int end = Math.min(start + perPage, entries.size());

      for (int i = start; i < end; i++) {
         TagShopEntry entry = entries.get(i);
         int slot = slots[i - start];
         String display = tags.getDisplay(entry.tagId());
         boolean owned = tags.hasTagAccess(this.player, entry.tagId());
         contents[slot] = GuiItems.button(
            owned ? Material.LIME_DYE : Material.NAME_TAG,
            display == null ? entry.tagId() : display,
            List.of(
               "#AAAAAAId: &f" + entry.tagId(),
               "#AAAAAAPrice: #FFD700" + CreditsManager.getInstance().format(entry.price()) + " credits",
               "",
               owned ? "#FF5555Already owned" : "#00FC88Click to purchase"
            )
         );
         this.bindSlot(slot, entry.tagId());
      }

      this.placePagination(contents, this.page, entries.size(), "__page__");
      this.placeReturnButton(contents, "__back_main__");
      this.finishAndOpen(contents);
   }

   private void openCustom() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, "#FFED6A&lCredits Shop - Custom");

      CreditsManager credits = CreditsManager.getInstance();
      this.placeBalanceHeader(contents, credits.format(credits.getBalance(this.player)) + " credits");

      CreditsShopManager shop = CreditsShopManager.getInstance();
      List<PackageEntry> entries = shop.getEnabledPackages();
      int[] slots = GuiLayout.listContentSlots(contents.length);
      int perPage = slots.length;
      int start = this.page * perPage;
      int end = Math.min(start + perPage, entries.size());

      for (int i = start; i < end; i++) {
         PackageEntry entry = entries.get(i);
         int slot = slots[i - start];
         contents[slot] = GuiItems.button(
            Material.COMMAND_BLOCK,
            entry.displayName(),
            List.of(
               "#AAAAAAId: &f" + entry.packageId(),
               "#AAAAAAPrice: #FFD700" + CreditsManager.getInstance().format(entry.price()) + " credits",
               "",
               "#00FC88Click to purchase"
            )
         );
         this.bindSlot(slot, entry.packageId());
      }

      this.placePagination(contents, this.page, entries.size(), "__page__");
      this.placeReturnButton(contents, "__back_main__");
      this.finishAndOpen(contents);
   }

   public Mode getMode() {
      return this.mode;
   }

   public int getPage() {
      return this.page;
   }
}
