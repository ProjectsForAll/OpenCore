package gg.drak.opendonut.crates;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.editor.EditorDragDrop;
import gg.drak.opendonut.editor.EditorMenus;
import gg.drak.opendonut.util.ChatPromptManager;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import skido.KoOKKo0K;

public final class CrateEditorListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof CrateEditorGui gui)) {
         return;
      }

      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      boolean topInventory = EditorDragDrop.isTopInventorySlot(event, rawSlot);

      if (gui.getMode() == CrateEditorGui.Mode.TYPE_LIST) {
         event.setCancelled(true);
         if (!topInventory) {
            return;
         }
         if (rawSlot == EditorMenus.RETURN_SLOT) {
            player.closeInventory();
            return;
         }
         String type = gui.getTypeAtListSlot(rawSlot);
         if (type != null) {
            ChatPromptManager.getInstance().cancel(player);
            CrateEditorGui.rewardLayout(player, type).openRewardLayout();
         }
         return;
      }

      if (gui.getMode() == CrateEditorGui.Mode.REWARD_OPTIONS) {
         event.setCancelled(true);
         if (!topInventory) {
            return;
         }
         this.handleRewardOptionsClick(player, gui, rawSlot, event.getClick());
         return;
      }

      if (gui.getMode() != CrateEditorGui.Mode.REWARD_LAYOUT) {
         return;
      }

      if (topInventory && (rawSlot == EditorMenus.RETURN_SLOT || rawSlot == EditorMenus.HELP_SLOT || rawSlot == EditorMenus.CREATE_SLOT)) {
         event.setCancelled(true);
         if (rawSlot == EditorMenus.RETURN_SLOT) {
            ChatPromptManager.getInstance().cancel(player);
            new CrateEditorGui(player).openTypeList();
         } else if (rawSlot == EditorMenus.CREATE_SLOT) {
            player.sendMessage(LegacyColors.color("#FFED6A&lDrag an item into slots 0-26 to set rewards."));
         }
         return;
      }

      if (event.getClickedInventory() instanceof PlayerInventory) {
         if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
            event.setCancelled(true);
            ItemStack item = event.getCurrentItem();
            if (item == null || item.getType().isAir()) {
               return;
            }
            int target = this.firstEmptyEditableSlot(gui);
            if (target >= 0) {
               this.saveRewardItem(player, gui, target, item.clone());
               item.setAmount(item.getAmount() - 1);
            }
         }
         return;
      }

      if (!topInventory || !gui.getEditableSlots().contains(rawSlot)) {
         event.setCancelled(true);
         return;
      }

      ItemStack cursor = EditorDragDrop.cursorItem(event);
      if (cursor != null && (event.getClick() == ClickType.LEFT || EditorDragDrop.isSwapFromPlayer(event, rawSlot))) {
         ItemStack copy = cursor.clone();
         if (EditorDragDrop.tryPlaceCursor(event, rawSlot, slot -> this.saveRewardItem(player, gui, slot, copy))) {
            return;
         }
      }

      if (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT) {
         event.setCancelled(true);
         CrateEditorGui.rewardOptions(player, gui.getCrateType(), rawSlot).openRewardOptions();
         return;
      }

      event.setCancelled(true);
   }

   @EventHandler
   public void onInventoryDrag(InventoryDragEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof CrateEditorGui gui)) {
         return;
      }
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (gui.getMode() != CrateEditorGui.Mode.REWARD_LAYOUT) {
         event.setCancelled(true);
         return;
      }

      EditorDragDrop.handleDrag(event, gui.getEditableSlots(), slot -> {
         ItemStack placed = event.getView().getTopInventory().getItem(slot);
         if (placed != null && !placed.getType().isAir()) {
            this.saveRewardItem(player, gui, slot, placed.clone());
         }
      });
   }

   private int firstEmptyEditableSlot(CrateEditorGui gui) {
      CrateRewardConfig config = CrateRewardConfig.getOrCreate(gui.getCrateType());
      for (int slot : gui.getEditableSlots()) {
         ItemStack existing = config.getItem(slot);
         if (existing == null || existing.getType().name().contains("STAINED_GLASS_PANE")) {
            return slot;
         }
      }
      return gui.getEditableSlots().stream().min(Integer::compareTo).orElse(-1);
   }

   private void saveRewardItem(Player player, CrateEditorGui gui, int slot, ItemStack item) {
      CrateRewardConfig config = CrateRewardConfig.getOrCreate(gui.getCrateType());
      Map<String, Object> values = RewardItemSerializer.toRewardMap(item);
      config.saveSlot(slot, values);
      player.sendMessage(LegacyColors.color("#bbff6aSaved reward slot #ffed6a" + slot + "#bbff6a."));
      gui.refresh();
   }

   private void handleRewardOptionsClick(Player player, CrateEditorGui gui, int rawSlot, ClickType click) {
      CrateRewardConfig config = CrateRewardConfig.getOrCreate(gui.getCrateType());
      if (rawSlot == EditorMenus.OPTIONS_RETURN_SLOT || rawSlot == EditorMenus.OPTIONS_SECONDARY_SLOT) {
         CrateEditorGui.rewardLayout(player, gui.getCrateType()).openRewardLayout();
         return;
      }
      if (rawSlot == EditorMenus.OPTIONS_PRIMARY_SLOT) {
         ChatPromptManager.getInstance().prompt(
            player,
            "#FFED6AEnter command for slot #ffed6a" + gui.getRewardSlot() + "#FFED6A (%player% supported, 'none' to clear):",
            input -> {
               if ("none".equalsIgnoreCase(input)) {
                  config.setCommand(gui.getRewardSlot(), null);
               } else {
                  config.setCommand(gui.getRewardSlot(), input);
               }
               player.sendMessage(LegacyColors.color("#bbff6aCommand reward updated."));
               CrateEditorGui.rewardOptions(player, gui.getCrateType(), gui.getRewardSlot()).openRewardOptions();
            }
         );
         player.closeInventory();
         return;
      }
      if (rawSlot == EditorMenus.OPTIONS_DELETE_SLOT || click == ClickType.DROP || click == ClickType.CONTROL_DROP) {
         config.clearSlot(gui.getRewardSlot());
         config.setCommand(gui.getRewardSlot(), null);
         player.sendMessage(LegacyColors.color("#ff6a6aReset slot #ffed6a" + gui.getRewardSlot() + "#ff6a6a."));
         CrateEditorGui.rewardLayout(player, gui.getCrateType()).openRewardLayout();
      }
   }
}
