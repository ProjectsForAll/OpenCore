package gg.drak.opendonut.crates;

import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.EditorInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CrateEditorGui extends EditorInventoryGui {
   public enum Mode {
      TYPE_LIST,
      REWARD_LAYOUT,
      REWARD_OPTIONS
   }

   private final Mode mode;
   private final String crateType;
   private final int rewardSlot;
   private final Set<Integer> editableSlots = new HashSet<>();
   private final Set<Integer> listSlots = new HashSet<>();

   private CrateEditorGui(Player player, Mode mode, String crateType, int rewardSlot) {
      super(player, CornerColor.YELLOW);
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
      this.editableSlots.clear();
      this.listSlots.clear();

      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, "#FFED6A&lCrate Editor");

      List<String> types = CrateTypeRegistry.getConfiguredTypes();
      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      for (int i = 0; i < types.size() && i < slots.length; i++) {
         String type = types.get(i);
         boolean supported = CrateTypeRegistry.isRuntimeSupported(type);
         contents[slots[i]] = GuiItems.button(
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

      this.placeReturnButton(contents);
      this.placeHelpButton(
         contents,
         "#bbff6a? #bdc8c9Add types under #ffed6adonutcrates",
         "#bbff6a? #bdc8c9in config.yml"
      );
      this.finishAndOpen(contents);
   }

   public void openRewardLayout() {
      this.editableSlots.clear();
      this.listSlots.clear();

      String title = "#FFED6A&lRewards: " + this.crateType;
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title, CornerColor.fromDisplayText(title));

      CrateRewardConfig config = CrateRewardConfig.getOrCreate(this.crateType);
      for (int slot = 0; slot <= 26; slot++) {
         ItemStack preview = config.getItem(slot);
         if (preview != null) {
            contents[slot] = preview;
         }
         this.editableSlots.add(slot);
      }

      this.placeReturnButton(contents);
      contents[GuiLayout.CREATE_SLOT] = GuiItems.button(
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
      this.placeHelpButton(
         contents,
         "#bbff6a? #bdc8c9Slots 10-16 are player rewards",
         "#bbff6a? #bdc8c9Empty slots are air"
      );
      this.finishAndOpen(contents);
   }

   public void openRewardOptions() {
      this.editableSlots.clear();
      this.listSlots.clear();

      String title = "#FFED6A&lReward Options";
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_MEDIUM, title, CornerColor.fromDisplayText(title));

      CrateRewardConfig config = CrateRewardConfig.getOrCreate(this.crateType);
      ItemStack preview = config.getItem(this.rewardSlot);
      if (preview == null) {
         preview = GuiItems.filler(Material.BARRIER);
      }
      contents[GuiLayout.OPTIONS_PREVIEW_SLOT] = preview;

      String command = config.getCommand(this.rewardSlot);
      contents[GuiLayout.OPTIONS_PRIMARY_SLOT] = GuiItems.button(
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

      contents[GuiLayout.OPTIONS_SECONDARY_SLOT] = GuiItems.button(
         Material.ANVIL,
         "#FFED6A&lReplace Item",
         List.of(
            "#bdc8c9Drag a new item onto slot",
            "#bdc8c9" + this.rewardSlot + " in the layout editor.",
            "",
            "#bbff6a? #bdc8c9Click: #bbff6aBack to layout"
         )
      );

      contents[GuiLayout.OPTIONS_DELETE_SLOT] = GuiItems.button(
         Material.BARRIER,
         "#FF6A6A&lReset Slot",
         List.of(
            "#bdc8c9Reset this slot to empty.",
            "",
            "#bbff6a? #bdc8c9Drop [Q]: #bbff6aReset",
            "#bbff6a? #bdc8c9Click: #bbff6aReset"
         )
      );

      this.placeReturnButton(contents);
      this.finishAndOpen(contents);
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
      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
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
}
