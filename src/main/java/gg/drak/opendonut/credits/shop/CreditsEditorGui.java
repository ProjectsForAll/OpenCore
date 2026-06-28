package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.credits.CreditsManager;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.CommandEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.PackageEntry;
import gg.drak.opendonut.credits.shop.CreditsShopRepository.TagShopEntry;
import gg.drak.opendonut.editor.EditorMenus;
import gg.drak.opendonut.tags.TagManager;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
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

public final class CreditsEditorGui implements InventoryHolder {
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

   private static final int PER_PAGE = EditorMenus.listContentSlots().length;

   private final Player player;
   private final Mode mode;
   private final String tagId;
   private final String packageId;
   private final int commandId;
   private final int page;
   private Inventory inventory;
   private final Map<Integer, String> slotKeys = new HashMap<>();

   private CreditsEditorGui(Player player, Mode mode, String tagId, String packageId, int commandId, int page) {
      this.player = player;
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
      this.slotKeys.clear();
      switch (this.mode) {
         case MAIN -> this.openMain();
         case TAG_LIST -> this.openTagList();
         case TAG_PRICE -> this.openTagPrice();
         case CUSTOM_LIST -> this.openCustomList();
         case CUSTOM_DETAIL -> this.openCustomDetail();
         case COMMAND_DELETE_PROMPT -> this.openDeletePrompt();
         case COMMAND_DELETE_CONFIRM -> this.openDeleteConfirm();
      }
      this.player.openInventory(this.inventory);
   }

   private void openMain() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#FFED6A&lCredits Editor"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      Arrays.fill(contents, EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE));
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE));

      contents[20] = EditorMenus.button(
         Material.NAME_TAG,
         "#38C1FC&lTag Editor",
         List.of("#AAAAAAEnable tags and set prices.", "", "#00FC88Click to open")
      );
      this.slotKeys.put(20, "__tag_list__");

      contents[24] = EditorMenus.button(
         Material.COMMAND_BLOCK,
         "#FFED6A&lCustom Editor",
         List.of("#AAAAAAManage buyable command packages.", "", "#00FC88Click to open")
      );
      this.slotKeys.put(24, "__custom_list__");

      contents[EditorMenus.HELP_SLOT] = EditorMenus.helpButton(
         "#bbff6a? #bdc8c9Shift-right: enable tag",
         "#bbff6a? #bdc8c9Shift-left: disable tag"
      );
      this.inventory.setContents(contents);
   }

   private void openTagList() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#38C1FC&lCredits Editor - Tags"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      Arrays.fill(contents, EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE));
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE));

      TagManager tags = TagManager.getInstance();
      CreditsShopManager shop = CreditsShopManager.getInstance();
      ArrayList<String> tagIds = new ArrayList<>(tags.getAllTagIds());
      tagIds.sort(String::compareToIgnoreCase);

      int start = this.page * PER_PAGE;
      int end = Math.min(start + PER_PAGE, tagIds.size());
      int[] slots = EditorMenus.listContentSlots();

      for (int i = start; i < end; i++) {
         String tagIdValue = tagIds.get(i);
         TagShopEntry entry = shop.getTagEntry(tagIdValue);
         boolean enabled = entry != null && entry.enabled();
         long price = entry == null ? 0L : entry.price();
         String display = tags.getDisplay(tagIdValue);
         int slot = slots[i - start];

         contents[slot] = EditorMenus.button(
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
         this.slotKeys.put(slot, tagIdValue);
      }

      this.addPagination(contents, tagIds.size(), "__tag_page__");
      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      this.slotKeys.put(EditorMenus.RETURN_SLOT, "__back_main__");
      this.inventory.setContents(contents);
   }

   private void openTagPrice() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_OPTIONS, LegacyColors.color("#38C1FC&lTag Price: " + this.tagId));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_OPTIONS];
      Arrays.fill(contents, EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE));
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_OPTIONS, EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE));

      TagShopEntry entry = CreditsShopManager.getInstance().getTagEntry(this.tagId);
      long price = entry == null ? 0L : entry.price();
      this.fillPriceControls(contents, price);
      contents[EditorMenus.OPTIONS_RETURN_SLOT] = EditorMenus.returnButton();
      this.slotKeys.put(EditorMenus.OPTIONS_RETURN_SLOT, "__back_tag_list__");
      this.inventory.setContents(contents);
   }

   private void openCustomList() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#FFED6A&lCredits Editor - Custom"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      Arrays.fill(contents, EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE));
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE));

      CreditsShopManager shop = CreditsShopManager.getInstance();
      List<PackageEntry> allPackages = new ArrayList<>(shop.getAllPackages());

      int start = this.page * PER_PAGE;
      int end = Math.min(start + PER_PAGE, allPackages.size());
      int[] slots = EditorMenus.listContentSlots();

      for (int i = start; i < end; i++) {
         PackageEntry entry = allPackages.get(i);
         int slot = slots[i - start];
         contents[slot] = EditorMenus.button(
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
         this.slotKeys.put(slot, entry.packageId());
      }

      contents[EditorMenus.CREATE_SLOT] = EditorMenus.createButton(
         "#FFED6A&lCreate Package",
         "#bdc8c9Click to add a new command package"
      );
      this.slotKeys.put(EditorMenus.CREATE_SLOT, "__create_package__");

      this.addPagination(contents, allPackages.size(), "__custom_page__");
      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      this.slotKeys.put(EditorMenus.RETURN_SLOT, "__back_main__");
      this.inventory.setContents(contents);
   }

   private void openCustomDetail() {
      PackageEntry entry = CreditsShopManager.getInstance().getPackage(this.packageId);
      if (entry == null) {
         CreditsEditorGui.customList(this.player, 0).open();
         return;
      }

      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#FFED6A&lPackage: " + entry.displayName()));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      Arrays.fill(contents, EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE));
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE));

      this.fillPriceControls(contents, entry.price());
      contents[PACKAGE_TOGGLE] = EditorMenus.button(
         entry.enabled() ? Material.LIME_DYE : Material.GRAY_DYE,
         entry.enabled() ? "#00FC88Enabled" : "#FF5555Disabled",
         List.of("#AAAAAAClick to toggle sale status")
      );
      this.slotKeys.put(PACKAGE_TOGGLE, "__toggle_package__");

      contents[ADD_COMMAND] = EditorMenus.createButton(
         "#FFED6A&lAdd Command",
         "#bdc8c9Click, then type a command in chat",
         "#bdc8c9Use %player% for the buyer"
      );
      this.slotKeys.put(ADD_COMMAND, "__add_command__");

      List<CommandEntry> commands = CreditsShopManager.getInstance().getCommands(this.packageId);
      int[] slots = EditorMenus.listContentSlots();
      for (int i = 0; i < commands.size() && i < slots.length; i++) {
         CommandEntry command = commands.get(i);
         int slot = slots[i];
         contents[slot] = EditorMenus.button(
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
         this.slotKeys.put(slot, "cmd:" + command.id());
      }

      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      this.slotKeys.put(EditorMenus.RETURN_SLOT, "__back_custom_list__");
      this.inventory.setContents(contents);
   }

   private void openDeletePrompt() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_OPTIONS, LegacyColors.color("#FF5555&lDelete Command?"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_OPTIONS];
      Arrays.fill(contents, EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE));
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_OPTIONS, EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE));

      contents[DELETE_NO] = EditorMenus.button(Material.RED_STAINED_GLASS_PANE, "#FF5555No", List.of("#AAAAAACancel deletion"));
      this.slotKeys.put(DELETE_NO, "__delete_no__");
      contents[DELETE_YES] = EditorMenus.button(Material.LIME_STAINED_GLASS_PANE, "#00FC88Yes", List.of("#AAAAAAContinue to confirmation"));
      this.slotKeys.put(DELETE_YES, "__delete_yes__");
      this.inventory.setContents(contents);
   }

   private void openDeleteConfirm() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_OPTIONS, LegacyColors.color("#FF5555&lConfirm Delete"));
      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_OPTIONS];
      Arrays.fill(contents, EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE));
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_OPTIONS, EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE));

      contents[CONFIRM_CANCEL] = EditorMenus.button(Material.RED_STAINED_GLASS_PANE, "#FF5555Cancel", List.of("#AAAAAAGo back"));
      this.slotKeys.put(CONFIRM_CANCEL, "__confirm_cancel__");
      contents[CONFIRM_DELETE] = EditorMenus.button(Material.BARRIER, "#FF5555Confirm Delete", List.of("#AAAAAAPermanently delete this command"));
      this.slotKeys.put(CONFIRM_DELETE, "__confirm_delete__");
      this.inventory.setContents(contents);
   }

   private void fillPriceControls(ItemStack[] contents, long price) {
      contents[PRICE_MINUS_10] = EditorMenus.button(Material.RED_STAINED_GLASS_PANE, "#FF5555-10", List.of("#AAAAAADecrease price by 10"));
      this.slotKeys.put(PRICE_MINUS_10, "__price:-10");
      contents[PRICE_MINUS_1] = EditorMenus.button(Material.PINK_STAINED_GLASS_PANE, "#FF5555-1", List.of("#AAAAAADecrease price by 1"));
      this.slotKeys.put(PRICE_MINUS_1, "__price:-1");
      contents[PRICE_DISPLAY] = EditorMenus.button(
         Material.GOLD_INGOT,
         "#FFD700Price: " + CreditsManager.getInstance().format(price),
         List.of("#AAAAAACurrent credit price")
      );
      contents[PRICE_PLUS_1] = EditorMenus.button(Material.LIME_STAINED_GLASS_PANE, "#00FC88+1", List.of("#AAAAAAIncrease price by 1"));
      this.slotKeys.put(PRICE_PLUS_1, "__price:1");
      contents[PRICE_PLUS_10] = EditorMenus.button(Material.GREEN_STAINED_GLASS_PANE, "#00FC88+10", List.of("#AAAAAAIncrease price by 10"));
      this.slotKeys.put(PRICE_PLUS_10, "__price:10");
      contents[PRICE_CHAT] = EditorMenus.button(Material.WRITABLE_BOOK, "#FFED6ASet Exact Price", List.of("#AAAAAAClick, then type price in chat"));
      this.slotKeys.put(PRICE_CHAT, "__price_chat__");
   }

   private void addPagination(ItemStack[] contents, int totalEntries, String prefix) {
      int totalPages = Math.max(1, (int) Math.ceil(totalEntries / (double) PER_PAGE));
      if (this.page > 0) {
         contents[45] = EditorMenus.button(Material.ARROW, "#FFED6APrevious Page", List.of());
         this.slotKeys.put(45, prefix + "_prev");
      }
      if (this.page + 1 < totalPages) {
         contents[53] = EditorMenus.button(Material.ARROW, "#FFED6ANext Page", List.of());
         this.slotKeys.put(53, prefix + "_next");
      }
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

   public String getKeyAtSlot(int slot) {
      return this.slotKeys.get(slot);
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }
}
