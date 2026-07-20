package gg.drak.opendonut.recipes;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class RecipesHubGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FFED6A&lRecipes";
   public static final String KEY_REFRESH = "refresh";

   private static final int[] WORKSTATION_SLOTS = {19, 20, 21, 22, 23, 24, 25, 31};
   private static final RecipeWorkstation[] WORKSTATION_ORDER = {
      RecipeWorkstation.CRAFTING,
      RecipeWorkstation.FURNACE,
      RecipeWorkstation.BLAST_FURNACE,
      RecipeWorkstation.SMOKER,
      RecipeWorkstation.CAMPFIRE,
      RecipeWorkstation.STONECUTTER,
      RecipeWorkstation.SMITHING,
      RecipeWorkstation.OTHER
   };

   private final Map<Integer, RecipeWorkstation> slotWorkstations = new HashMap<>();

   public RecipesHubGui(Player viewer) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public RecipeWorkstation getWorkstationAtSlot(int slot) {
      return this.slotWorkstations.get(slot);
   }

   private void populate() {
      this.slotWorkstations.clear();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);
      RecipesService service = RecipesService.getInstance();

      contents[4] = GuiItems.button(
         Material.BOOK,
         "#FFED6A&lAll Server Recipes",
         List.of(
            "#AAAAAALoaded: #FFFFFF" + service.totalRecipes(),
            "#AAAAAAGrouped by workstation.",
            "",
            "#bdc8c9Click a station below."
         )
      );

      contents[8] = GuiItems.button(
         Material.SUNFLOWER,
         "#38C1FC&lRefresh",
         List.of(
            "#AAAAAAReload recipes from the server.",
            "",
            "#bdc8c9Click: #bbff6aRefresh"
         )
      );
      this.bindSlot(8, KEY_REFRESH);

      for (int i = 0; i < WORKSTATION_ORDER.length && i < WORKSTATION_SLOTS.length; i++) {
         RecipeWorkstation workstation = WORKSTATION_ORDER[i];
         int slot = WORKSTATION_SLOTS[i];
         int count = service.count(workstation);
         contents[slot] = GuiItems.button(
            workstation.icon(),
            workstation.accentColor() + "&l" + workstation.displayName(),
            List.of(
               "#AAAAAARecipes: #FFFFFF" + count,
               "",
               count <= 0
                  ? "#FF5555No recipes loaded"
                  : "#bdc8c9Click: #bbff6aBrowse"
            )
         );
         this.bindSlot(slot, "ws:" + workstation.name());
         this.slotWorkstations.put(slot, workstation);
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, "back");

      this.inventory.setContents(contents);
   }
}
