package gg.drak.opendonut.crates;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.editor.EditorMenus;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import skido.KoOKKo0K;

public final class CrateEditorGui implements InventoryHolder {
   public enum Mode {
      TYPE_LIST,
      REWARD_LAYOUT,
      REWARD_OPTIONS
   }

   private final Player player;
   private final Mode mode;
   private final String crateType;
   private final int rewardSlot;
   private Inventory inventory;
   private final Set<Integer> editableSlots = new HashSet<>();
   private final Set<Integer> listSlots = new HashSet<>();

   private CrateEditorGui(Player player, Mode mode, String crateType, int rewardSlot) {
      this.player = player;
      this.mode = mode;
      this.crateType = crateType;
      this.rewardSlot = rewardSlot;
   }

   public CrateEditorGui(Player player) {
      this(player, Mode.TYPE_LIST, null, -1);
   }

   public static CrateEditorGui rewardLayout(Player player, String crateType) {
      return new CrateEditorGui(player, Mode.REWARD_LAYOUT, crateType, -1);
   }

   public static CrateEditorGui rewardOptions(Player player, String crateType, int rewardSlot) {
      return new CrateEditorGui(player, Mode.REWARD_OPTIONS, crateType, rewardSlot);
   }

   public void openTypeList() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#FFED6A&lCrate Editor"));
      this.editableSlots.clear();
      this.listSlots.clear();

      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      ItemStack border = EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE);
      ItemStack inner = EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE);
      Arrays.fill(contents, inner);
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, border);

      List<String> types = CrateTypeRegistry.getConfiguredTypes();
      int[] slots = EditorMenus.listContentSlots();
      for (int i = 0; i < types.size() && i < slots.length; i++) {
         String type = types.get(i);
         boolean supported = CrateTypeRegistry.isRuntimeSupported(type);
         contents[slots[i]] = EditorMenus.button(
            supported ? Material.CHEST : Material.BARRIER,
            "#FFED6A&l" + type,
            List.of(
               "#bdc8c9Edit crate reward layout.",
               "",
               "#ffed6a? #bdc8c9Runtime: " + (supported ? "#bbff6aSupported" : "#ff6a6aConfig only"),
               "",
               "#bbff6a? #bdc8c9Click: #bbff6aOpen"
            )
         );
         this.listSlots.add(slots[i]);
      }

      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      contents[EditorMenus.HELP_SLOT] = EditorMenus.helpButton(
         "#bbff6a? #bdc8c9Add types under #ffed6adonutcrates",
         "#bbff6a? #bdc8c9in config.yml"
      );

      this.inventory.setContents(contents);
      this.player.openInventory(this.inventory);
   }

   public void openRewardLayout() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_LARGE, LegacyColors.color("#FFED6A&lRewards: " + this.crateType));
      this.editableSlots.clear();
      this.listSlots.clear();

      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_LARGE];
      ItemStack border = EditorMenus.filler(Material.BLACK_STAINED_GLASS_PANE);
      ItemStack inner = EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE);
      Arrays.fill(contents, inner);
      EditorMenus.fillBorder(contents, EditorMenus.SIZE_LARGE, border);

      CrateRewardConfig config = CrateRewardConfig.getOrCreate(this.crateType);
      for (int slot = 0; slot <= 26; slot++) {
         ItemStack preview = config.getItem(slot);
         if (preview == null) {
            preview = EditorMenus.filler(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
         }
         contents[slot] = preview;
         this.editableSlots.add(slot);
      }

      contents[EditorMenus.RETURN_SLOT] = EditorMenus.returnButton();
      contents[EditorMenus.CREATE_SLOT] = EditorMenus.button(
         Material.DROPPER,
         "#FFED6A&lQuick Create",
         List.of(
            "#bdc8c9Drag an item from your inventory",
            "#bdc8c9into reward slots 10-16.",
            "",
            "#bbff6a? #bdc8c9Drag & Drop: #bbff6aSet reward",
            "#bbff6a? #bdc8c9Right-Click slot: #bbff6aOptions"
         )
      );
      contents[EditorMenus.HELP_SLOT] = EditorMenus.helpButton(
         "#bbff6a? #bdc8c9Slots 10-16 are player rewards",
         "#bbff6a? #bdc8c9Other slots are filler panes"
      );

      this.inventory.setContents(contents);
      this.player.openInventory(this.inventory);
   }

   public void openRewardOptions() {
      this.inventory = Bukkit.createInventory(this, EditorMenus.SIZE_OPTIONS, LegacyColors.color("#FFED6A&lReward Options"));
      this.editableSlots.clear();
      this.listSlots.clear();

      ItemStack[] contents = new ItemStack[EditorMenus.SIZE_OPTIONS];
      ItemStack inner = EditorMenus.filler(Material.GRAY_STAINED_GLASS_PANE);
      Arrays.fill(contents, inner);

      CrateRewardConfig config = CrateRewardConfig.getOrCreate(this.crateType);
      ItemStack preview = config.getItem(this.rewardSlot);
      if (preview == null) {
         preview = EditorMenus.filler(Material.BARRIER);
      }
      contents[EditorMenus.OPTIONS_PREVIEW_SLOT] = preview;

      String command = config.getCommand(this.rewardSlot);
      contents[EditorMenus.OPTIONS_PRIMARY_SLOT] = EditorMenus.button(
         Material.COMMAND_BLOCK,
         "#FFED6A&lCommand Reward",
         List.of(
            "#bdc8c9Run a console command instead of",
            "#bdc8c9giving the preview item.",
            "",
            "#ffed6a? #bdc8c9Current: #ffed6a" + (command == null || command.isBlank() ? "None" : command),
            "",
            "#bbff6a? #bdc8c9Click: #bbff6aEdit command"
         )
      );

      contents[EditorMenus.OPTIONS_SECONDARY_SLOT] = EditorMenus.button(
         Material.ANVIL,
         "#FFED6A&lReplace Item",
         List.of(
            "#bdc8c9Drag a new item onto slot",
            "#bdc8c9" + this.rewardSlot + " in the layout editor.",
            "",
            "#bbff6a? #bdc8c9Click: #bbff6aBack to layout"
         )
      );

      contents[EditorMenus.OPTIONS_DELETE_SLOT] = EditorMenus.button(
         Material.BARRIER,
         "#FF6A6A&lReset Slot",
         List.of(
            "#bdc8c9Reset this slot to filler glass.",
            "",
            "#bbff6a? #bdc8c9Drop [Q]: #bbff6aReset",
            "#bbff6a? #bdc8c9Click: #bbff6aReset"
         )
      );

      contents[EditorMenus.OPTIONS_RETURN_SLOT] = EditorMenus.returnButton();
      this.inventory.setContents(contents);
      this.player.openInventory(this.inventory);
   }

   public Mode getMode() {
      return this.mode;
   }

   public String getCrateType() {
      return this.crateType;
   }

   public int getRewardSlot() {
      return this.rewardSlot;
   }

   public Player getPlayer() {
      return this.player;
   }

   public Set<Integer> getEditableSlots() {
      return this.editableSlots;
   }

   public boolean isListSlot(int slot) {
      return this.listSlots.contains(slot);
   }

   public String getTypeAtListSlot(int slot) {
      if (!this.listSlots.contains(slot)) {
         return null;
      }
      int index = -1;
      int[] slots = EditorMenus.listContentSlots();
      for (int i = 0; i < slots.length; i++) {
         if (slots[i] == slot) {
            index = i;
            break;
         }
      }
      if (index < 0) {
         return null;
      }
      List<String> types = CrateTypeRegistry.getConfiguredTypes();
      return index < types.size() ? types.get(index) : null;
   }

   public void refresh() {
      switch (this.mode) {
         case TYPE_LIST -> this.openTypeList();
         case REWARD_LAYOUT -> this.openRewardLayout();
         case REWARD_OPTIONS -> this.openRewardOptions();
      }
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }
}
