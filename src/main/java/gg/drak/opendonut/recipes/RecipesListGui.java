package gg.drak.opendonut.recipes;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class RecipesListGui extends AbstractInventoryGui {
   public static final String KEY_PREV = "prev";
   public static final String KEY_NEXT = "next";
   public static final String KEY_BACK = "back";

   private final RecipeWorkstation workstation;
   private final int page;
   private final Map<Integer, String> slotRecipeIds = new HashMap<>();
   private final int[] contentSlots;

   public RecipesListGui(Player viewer, RecipeWorkstation workstation, int page) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(workstation.accentColor() + workstation.displayName()).build());
      this.workstation = workstation;
      this.contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      List<RecipeEntry> recipes = RecipesService.getInstance().get(workstation);
      int maxPage = Math.max(0, (recipes.size() - 1) / Math.max(1, this.contentSlots.length));
      this.page = Math.max(0, Math.min(page, maxPage));
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public RecipeWorkstation getWorkstation() {
      return this.workstation;
   }

   public int getPage() {
      return this.page;
   }

   public String getRecipeIdAtSlot(int slot) {
      return this.slotRecipeIds.get(slot);
   }

   public void openPage(int newPage) {
      new RecipesListGui(this.player, this.workstation, newPage).open();
   }

   private void populate() {
      this.slotRecipeIds.clear();
      String title = this.workstation.accentColor() + "&l" + this.workstation.displayName()
         + " #AAAAAA#" + (this.page + 1);
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);

      List<RecipeEntry> recipes = RecipesService.getInstance().get(this.workstation);
      int pageSize = this.contentSlots.length;
      int start = this.page * pageSize;
      int end = Math.min(recipes.size(), start + pageSize);

      for (int i = start; i < end; i++) {
         RecipeEntry entry = recipes.get(i);
         int slot = this.contentSlots[i - start];
         contents[slot] = listItem(entry);
         this.slotRecipeIds.put(slot, entry.id());
         this.bindSlot(slot, "recipe:" + entry.id());
      }

      if (recipes.isEmpty()) {
         contents[22] = GuiItems.button(
            Material.BARRIER,
            "#FF5555No recipes",
            List.of("#AAAAAANothing loaded for this workstation.")
         );
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, KEY_BACK);

      if (this.page > 0) {
         int prev = GuiLayout.pagePrevSlot(backSlot);
         contents[prev] = GuiItems.pagePreviousButton(this.page);
         this.bindSlot(prev, KEY_PREV);
      }
      if (end < recipes.size()) {
         int next = GuiLayout.pageNextSlot(backSlot);
         contents[next] = GuiItems.pageNextButton(this.page + 2);
         this.bindSlot(next, KEY_NEXT);
      }

      this.inventory.setContents(contents);
   }

   private static ItemStack listItem(RecipeEntry entry) {
      ItemStack item = entry.resultClone();
      if (item.getType().isAir()) {
         item = new ItemStack(Material.KNOWLEDGE_BOOK);
      }
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         String pretty = prettyMaterial(entry.result().getType());
         meta.setDisplayName(LegacyColors.color("#FFFFFF" + pretty));
         List<String> lore = new ArrayList<>();
         lore.add(LegacyColors.color("#AAAAAAType: #FFFFFF" + entry.typeLabel()));
         lore.add(LegacyColors.color("#AAAAAAAmount: #00FC88x" + Math.max(1, entry.result().getAmount())));
         lore.add(LegacyColors.color("#AAAAAAId: #FFFFFF" + entry.id()));
         lore.add("");
         lore.add(LegacyColors.color("#38C1FCClick to view recipe"));
         meta.setLore(lore);
         item.setItemMeta(meta);
      }
      return item;
   }

   static String prettyMaterial(Material material) {
      if (material == null) {
         return "Unknown";
      }
      String[] parts = material.name().toLowerCase(Locale.ROOT).split("_");
      StringBuilder builder = new StringBuilder();
      for (String part : parts) {
         if (part.isEmpty()) {
            continue;
         }
         if (!builder.isEmpty()) {
            builder.append(' ');
         }
         builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
      }
      return builder.toString();
   }
}
