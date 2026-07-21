package gg.drak.opendonut.serversettings;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ServerSettingsHubGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FF5555&lServer Settings";

   private static final int[] CATEGORY_SLOTS = {20, 21, 22, 23, 24, 31};
   private final Map<Integer, ServerSetting.Category> slotCategories = new HashMap<>();

   public ServerSettingsHubGui(Player viewer) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public ServerSetting.Category getCategoryAtSlot(int slot) {
      return this.slotCategories.get(slot);
   }

   private void populate() {
      this.slotCategories.clear();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);
      Map<ServerSetting.Category, Integer> counts = ServerSettingsRegistry.counts();

      contents[4] = GuiItems.button(
         org.bukkit.Material.COMPARATOR,
         "#FF5555&lLive Config Toggles",
         List.of(
            "#AAAAAAChanges save immediately.",
            "#AAAAAANo restart required.",
            "",
            "#bdc8c9Pick a category below."
         )
      );

      ServerSetting.Category[] categories = ServerSetting.Category.values();
      for (int i = 0; i < categories.length && i < CATEGORY_SLOTS.length; i++) {
         ServerSetting.Category category = categories[i];
         int slot = CATEGORY_SLOTS[i];
         int count = counts.getOrDefault(category, 0);
         contents[slot] = GuiItems.button(
            category.icon(),
            category.accent() + "&l" + category.displayName(),
            List.of(
               "#AAAAAASettings: #FFFFFF" + count,
               "",
               "#bdc8c9Click: #bbff6aOpen"
            )
         );
         this.bindSlot(slot, "cat:" + category.name());
         this.slotCategories.put(slot, category);
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, "back");
      this.inventory.setContents(contents);
   }
}
