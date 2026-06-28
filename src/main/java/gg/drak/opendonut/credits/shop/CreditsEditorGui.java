package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.credits.CreditsManager;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.CommandEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.PackageEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.TagShopEntry;
import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.EditorInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.tags.TagManager;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CreditsEditorGui extends EditorInventoryGui {
   public enum Mode {
      MAIN,
      TAG_LIST,
      TAG_PRICE,
      CUSTOM_LIST,
      CUSTOM_DETAIL,
      COMMAND_DELETE_PROMPT,
      COMMAND_DELETE_CONFIRM
   }

   public static final int PRICE_MINUS_10 = 11;
   public static final int PRICE_MINUS_1 = 12;
   public static final int PRICE_DISPLAY = 13;
   public static final int PRICE_PLUS_1 = 14;
   public static final int PRICE_PLUS_10 = 15;
   public static final int PRICE_CHAT = 16;
   public static final int PACKAGE_TOGGLE = 22;
   public static final int ADD_COMMAND = 24;
   public static final int DELETE_NO = 11;
   public static final int DELETE_YES = 15;
   public static final int CONFIRM_CANCEL = 11;
   public static final int CONFIRM_DELETE = 15;

   private final Mode mode;
   private final String tagId;
   private final String packageId;
   private final int commandId;
   private final int page;

   private CreditsEditorGui(Player player, Mode mode, String tagId, String packageId, int commandId, int page) {
      super(player, CornerColor.YELLOW);
      this.mode = mode;
      this.tagId = tagId;
      this.packageId = packageId;
      this.commandId = commandId;
      this.page = page;
   }

   public static CreditsEditorGui main(Player player) {
      return new CreditsEditorGui(player, Mode.MAIN, null, null, -1, 0);
   }

   public static CreditsEditorGui tagList(Player player, int page) {
      return new CreditsEditorGui(player, Mode.TAG_LIST, null, null, -1, page);
   }

   public static CreditsEditorGui tagPrice(Player player, String tagId) {
      return new CreditsEditorGui(player, Mode.TAG_PRICE, tagId, null, -1, 0);
   }

   public static CreditsEditorGui customList(Player player, int page) {
      return new CreditsEditorGui(player, Mode.CUSTOM_LIST, null, null, -1, page);
   }

   public static CreditsEditorGui customDetail(Player player, String packageId) {
      return new CreditsEditorGui(player, Mode.CUSTOM_DETAIL, null, packageId, -1, 0);
   }

   public static CreditsEditorGui deletePrompt(Player player, String packageId, int commandId) {
      return new CreditsEditorGui(player, Mode.COMMAND_DELETE_PROMPT, null, packageId, commandId, 0);
   }

   public static CreditsEditorGui deleteConfirm(Player player, String packageId, int commandId) {
      return new CreditsEditorGui(player, Mode.COMMAND_DELETE_CONFIRM, null, packageId, commandId, 0);
   }

   public void open() {
      switch (this.mode) {
         case MAIN -> this.openMain();
         case TAG_LIST -> this.openTagList();
         case TAG_PRICE -> this.openTagPrice();
         case CUSTOM_LIST -> this.openCustomList();
         case CUSTOM_DETAIL -> this.openCustomDetail();
         case COMMAND_DELETE_PROMPT -> this.openDeletePrompt();
         case COMMAND_DELETE_CONFIRM -> this.openDeleteConfirm();
      }
   }

   private void openMain() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, "#FFED6A&lCredits Editor");

      contents[20] = GuiItems.button(
         Material.NAME_TAG,
         "#38C1FC&lTag Editor",
         List.of("#AAAAAAEnable tags and set prices.", "", "#00FC88Click to open")
      );
      this.bindSlot(20, "__tag_list__");

      contents[24] = GuiItems.button(
         Material.COMMAND_BLOCK,
         "#FFED6A&lCustom Editor",
         List.of("#AAAAAAManage buyable command packages.", "", "#00FC88Click to open")
      );
      this.bindSlot(24, "__custom_list__");

      this.placeHelpButton(
         contents,
         "#bbff6a? #bdc8c9Shift-right: enable tag",
         "#bbff6a? #bdc8c9Shift-left: disable tag"
      );
      this.finishAndOpen(contents);
   }

   private void openTagList() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, "#38C1FC&lCredits Editor - Tags");

      TagManager tags = TagManager.getInstance();
      CreditsShopManager shop = CreditsShopManager.getInstance();
      ArrayList<String> tagIds = new ArrayList<>(tags.getAllTagIds());
      tagIds.sort(String::compareToIgnoreCase);

      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int perPage = slots.length;
      int start = this.page * perPage;
      int end = Math.min(start + perPage, tagIds.size());

      for (int i = start; i < end; i++) {
         String tagIdValue = tagIds.get(i);
         TagShopEntry entry = shop.getTagEntry(tagIdValue);
         boolean enabled = entry != null && entry.enabled();
         long price = entry == null ? 0L : entry.price();
         String display = tags.getDisplay(tagIdValue);
         int slot = slots[i - start];

         contents[slot] = GuiItems.button(
            enabled ? Material.LIME_DYE : Material.NAME_TAG,
            display == null ? tagIdValue : display,
            List.of(
               "#AAAAAAId: &f" + tagIdValue,
               enabled ? "#00FC88For sale" : "#FF5555Not for sale",
               "#AAAAAAPrice: #FFD700" + CreditsManager.getInstance().format(price),
               "",
               "#00FC88Click: edit price",
               "#FF5555Shift-left: disable",
               "#00FC88Shift-right: enable"
            )
         );
         this.bindSlot(slot, tagIdValue);
      }

      this.placePagination(contents, this.page, tagIds.size(), "__tag_page__");
      this.placeReturnButton(contents, "__back_main__");
      this.finishAndOpen(contents);
   }

   private void openTagPrice() {
      String title = "#38C1FC&lTag Price: " + this.tagId;
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_MEDIUM, title, CornerColor.fromDisplayText(title));

      TagShopEntry entry = CreditsShopManager.getInstance().getTagEntry(this.tagId);
      long price = entry == null ? 0L : entry.price();
      this.fillPriceControls(contents, price);
      this.placeReturnButton(contents, "__back_tag_list__");
      this.finishAndOpen(contents);
   }

   private void openCustomList() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, "#FFED6A&lCredits Editor - Custom");

      List<PackageEntry> allPackages = CreditsShopManager.getInstance().getAllPackages();
      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int perPage = slots.length;
      int start = this.page * perPage;
      int end = Math.min(start + perPage, allPackages.size());

      for (int i = start; i < end; i++) {
         PackageEntry entry = allPackages.get(i);
         int slot = slots[i - start];
         contents[slot] = GuiItems.button(
            Material.COMMAND_BLOCK,
            entry.displayName(),
            List.of(
               "#AAAAAAId: &f" + entry.packageId(),
               entry.enabled() ? "#00FC88For sale" : "#FF5555Not for sale",
               "#AAAAAAPrice: #FFD700" + CreditsManager.getInstance().format(entry.price()),
               "",
               "#00FC88Click to edit"
            )
         );
         this.bindSlot(slot, entry.packageId());
      }

      this.placeCreateButton(
         contents,
         "#FFED6A&lCreate Package",
         "__create_package__",
         "#bdc8c9Click to add a new command package"
      );
      this.placePagination(contents, this.page, allPackages.size(), "__custom_page__");
      this.placeReturnButton(contents, "__back_main__");
      this.finishAndOpen(contents);
   }

   private void openCustomDetail() {
      PackageEntry entry = CreditsShopManager.getInstance().getPackage(this.packageId);
      if (entry == null) {
         CreditsEditorGui.customList(this.player, 0).open();
         return;
      }

      String title = "#FFED6A&lPackage: " + entry.displayName();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title, CornerColor.fromDisplayText(title));

      this.fillPriceControls(contents, entry.price());
      contents[PACKAGE_TOGGLE] = GuiItems.button(
         entry.enabled() ? Material.LIME_DYE : Material.GRAY_DYE,
         entry.enabled() ? "#00FC88Enabled" : "#FF5555Disabled",
         List.of("#AAAAAAClick to toggle sale status")
      );
      this.bindSlot(PACKAGE_TOGGLE, "__toggle_package__");

      contents[ADD_COMMAND] = GuiItems.createButton(
         "#FFED6A&lAdd Command",
         "#bdc8c9Click, then type a command in chat",
         "#bdc8c9Use %player% for the buyer"
      );
      this.bindSlot(ADD_COMMAND, "__add_command__");

      List<CommandEntry> commands = CreditsShopManager.getInstance().getCommands(this.packageId);
      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      for (int i = 0; i < commands.size() && i < slots.length; i++) {
         CommandEntry command = commands.get(i);
         int slot = slots[i];
         contents[slot] = GuiItems.button(
            Material.PAPER,
            "#FFED6ACommand #" + (i + 1),
            List.of(
               "#AAAAAAPriority: &f" + command.priority(),
               "#AAAAAA" + command.command(),
               "",
               "#00FC88Click: delete",
               "#FF5555Shift-left: higher priority",
               "#00FC88Shift-right: lower priority"
            )
         );
         this.bindSlot(slot, "cmd:" + command.id());
      }

      this.placeReturnButton(contents, "__back_custom_list__");
      this.finishAndOpen(contents);
   }

   private void openDeletePrompt() {
      String title = "#FF5555&lDelete Command?";
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_MEDIUM, title, CornerColor.fromDisplayText(title));

      contents[DELETE_NO] = GuiItems.button(Material.RED_STAINED_GLASS_PANE, "#FF5555No", List.of("#AAAAAACancel deletion"));
      this.bindSlot(DELETE_NO, "__delete_no__");
      contents[DELETE_YES] = GuiItems.button(Material.LIME_STAINED_GLASS_PANE, "#00FC88Yes", List.of("#AAAAAAContinue to confirmation"));
      this.bindSlot(DELETE_YES, "__delete_yes__");
      this.finishAndOpen(contents);
   }

   private void openDeleteConfirm() {
      String title = "#FF5555&lConfirm Delete";
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_MEDIUM, title, CornerColor.fromDisplayText(title));

      contents[CONFIRM_CANCEL] = GuiItems.button(Material.RED_STAINED_GLASS_PANE, "#FF5555Cancel", List.of("#AAAAAAGo back"));
      this.bindSlot(CONFIRM_CANCEL, "__confirm_cancel__");
      contents[CONFIRM_DELETE] = GuiItems.button(Material.BARRIER, "#FF5555Confirm Delete", List.of("#AAAAAAPermanently delete this command"));
      this.bindSlot(CONFIRM_DELETE, "__confirm_delete__");
      this.finishAndOpen(contents);
   }

   private void fillPriceControls(ItemStack[] contents, long price) {
      contents[PRICE_MINUS_10] = GuiItems.button(Material.RED_STAINED_GLASS_PANE, "#FF5555-10", List.of("#AAAAAADecrease price by 10"));
      this.bindSlot(PRICE_MINUS_10, "__price:-10");
      contents[PRICE_MINUS_1] = GuiItems.button(Material.PINK_STAINED_GLASS_PANE, "#FF5555-1", List.of("#AAAAAADecrease price by 1"));
      this.bindSlot(PRICE_MINUS_1, "__price:-1");
      contents[PRICE_DISPLAY] = GuiItems.button(
         Material.GOLD_INGOT,
         "#FFD700Price: " + CreditsManager.getInstance().format(price),
         List.of("#AAAAAACurrent credit price")
      );
      contents[PRICE_PLUS_1] = GuiItems.button(Material.LIME_STAINED_GLASS_PANE, "#00FC88+1", List.of("#AAAAAAIncrease price by 1"));
      this.bindSlot(PRICE_PLUS_1, "__price:1");
      contents[PRICE_PLUS_10] = GuiItems.button(Material.GREEN_STAINED_GLASS_PANE, "#00FC88+10", List.of("#AAAAAAIncrease price by 10"));
      this.bindSlot(PRICE_PLUS_10, "__price:10");
      contents[PRICE_CHAT] = GuiItems.button(Material.WRITABLE_BOOK, "#FFED6ASet Exact Price", List.of("#AAAAAAClick, then type price in chat"));
      this.bindSlot(PRICE_CHAT, "__price_chat__");
   }

   public Mode getMode() {
      return this.mode;
   }

   public String getTagId() {
      return this.tagId;
   }

   public String getPackageId() {
      return this.packageId;
   }

   public int getCommandId() {
      return this.commandId;
   }

   public int getPage() {
      return this.page;
   }
}
