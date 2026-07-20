package gg.drak.opendonut.recipes;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class RecipeDetailGui extends AbstractInventoryGui {
   public static final String KEY_BACK = "back";

   private static final int[] CRAFTING_SLOTS = {10, 11, 12, 19, 20, 21, 28, 29, 30};
   private static final int RESULT_SLOT = 24;
   private static final int COOKING_INPUT_SLOT = 20;
   private static final int STONECUTTER_INPUT_SLOT = 20;
   private static final int SMITHING_TEMPLATE_SLOT = 19;
   private static final int SMITHING_BASE_SLOT = 20;
   private static final int SMITHING_ADDITION_SLOT = 21;

   private final RecipeEntry entry;
   private final int listPage;

   public RecipeDetailGui(Player viewer, RecipeEntry entry, int listPage) {
      super(GuiConfig.builder(viewer)
         .cornerColorFromTitle(entry.workstation().accentColor() + entry.workstation().displayName())
         .build());
      this.entry = entry;
      this.listPage = listPage;
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public RecipeEntry getEntry() {
      return this.entry;
   }

   public int getListPage() {
      return this.listPage;
   }

   private void populate() {
      String title = this.entry.workstation().accentColor() + "&l"
         + RecipesListGui.prettyMaterial(this.entry.result().getType());
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);

      contents[4] = infoItem(this.entry);
      contents[RESULT_SLOT] = labeled(this.entry.resultClone(), "#00FC88&lResult");

      switch (this.entry.kind()) {
         case SHAPED -> placeShaped(contents);
         case SHAPELESS -> placeShapeless(contents);
         case COOKING -> placeCooking(contents);
         case STONECUTTER -> placeStonecutter(contents);
         case SMITHING -> placeSmithing(contents);
         case GENERIC -> placeGeneric(contents);
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, KEY_BACK);

      this.inventory.setContents(contents);
   }

   private void placeShaped(ItemStack[] contents) {
      ItemStack[] grid = this.entry.craftingGrid();
      for (int i = 0; i < CRAFTING_SLOTS.length; i++) {
         ItemStack stack = grid != null && i < grid.length ? grid[i] : null;
         contents[CRAFTING_SLOTS[i]] = stack == null || stack.getType().isAir()
            ? GuiItems.filler(Material.GRAY_STAINED_GLASS_PANE)
            : labeled(stack.clone(), "#FFFFFFIngredient");
      }
   }

   private void placeShapeless(ItemStack[] contents) {
      List<ItemStack> inputs = this.entry.shapelessInputs();
      for (int i = 0; i < CRAFTING_SLOTS.length; i++) {
         if (i < inputs.size()) {
            contents[CRAFTING_SLOTS[i]] = labeled(inputs.get(i).clone(), "#FFFFFFIngredient");
         } else {
            contents[CRAFTING_SLOTS[i]] = GuiItems.filler(Material.GRAY_STAINED_GLASS_PANE);
         }
      }
   }

   private void placeCooking(ItemStack[] contents) {
      ItemStack input = this.entry.cookingInput();
      contents[COOKING_INPUT_SLOT] = input == null
         ? GuiItems.filler(Material.GRAY_STAINED_GLASS_PANE)
         : labeled(input.clone(), "#FFFFFFInput");
      contents[22] = GuiItems.button(
         Material.BLAZE_POWDER,
         "#FFAA00&lCook",
         List.of(
            "#AAAAAATime: #FFFFFF" + (this.entry.cookingTimeTicks() / 20.0) + "s",
            "#AAAAAAXP: #FFFFFF" + this.entry.experience()
         )
      );
   }

   private void placeStonecutter(ItemStack[] contents) {
      ItemStack input = this.entry.stonecutterInput();
      contents[STONECUTTER_INPUT_SLOT] = input == null
         ? GuiItems.filler(Material.GRAY_STAINED_GLASS_PANE)
         : labeled(input.clone(), "#FFFFFFInput");
      contents[22] = GuiItems.button(
         Material.STONECUTTER,
         "#AAAAAA&lStonecutter",
         List.of("#AAAAAACuts into the result.")
      );
   }

   private void placeSmithing(ItemStack[] contents) {
      contents[SMITHING_TEMPLATE_SLOT] = optionalLabeled(this.entry.smithingTemplate(), "#FFFFFFTemplate");
      contents[SMITHING_BASE_SLOT] = optionalLabeled(this.entry.smithingBase(), "#FFFFFFBase");
      contents[SMITHING_ADDITION_SLOT] = optionalLabeled(this.entry.smithingAddition(), "#FFFFFFAddition");
      contents[13] = GuiItems.button(
         Material.SMITHING_TABLE,
         "#55FFFF&lSmithing",
         List.of("#AAAAAATemplate + base + addition")
      );
   }

   private void placeGeneric(ItemStack[] contents) {
      contents[22] = GuiItems.button(
         Material.KNOWLEDGE_BOOK,
         "#BBBBBB&lSpecial Recipe",
         List.of(
            "#AAAAAAType: #FFFFFF" + this.entry.typeLabel(),
            "#AAAAAAThis recipe has a custom handler."
         )
      );
   }

   private static ItemStack infoItem(RecipeEntry entry) {
      return GuiItems.button(
         entry.workstation().icon(),
         entry.workstation().accentColor() + "&l" + entry.workstation().displayName(),
         List.of(
            "#AAAAAAType: #FFFFFF" + entry.typeLabel(),
            "#AAAAAAId: #FFFFFF" + entry.id(),
            "#AAAAAAResult: #FFFFFFx" + Math.max(1, entry.result().getAmount())
               + " " + RecipesListGui.prettyMaterial(entry.result().getType())
         )
      );
   }

   private static ItemStack optionalLabeled(ItemStack stack, String name) {
      if (stack == null || stack.getType().isAir()) {
         return GuiItems.filler(Material.GRAY_STAINED_GLASS_PANE);
      }
      return labeled(stack.clone(), name);
   }

   private static ItemStack labeled(ItemStack stack, String name) {
      if (stack == null || stack.getType().isAir()) {
         return GuiItems.filler(Material.GRAY_STAINED_GLASS_PANE);
      }
      ItemMeta meta = stack.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color(name));
         List<String> lore = meta.hasLore() && meta.getLore() != null
            ? new ArrayList<>(meta.getLore())
            : new ArrayList<>();
         lore.add(0, LegacyColors.color("#AAAAAA" + RecipesListGui.prettyMaterial(stack.getType())));
         meta.setLore(lore);
         stack.setItemMeta(meta);
      }
      return stack;
   }
}
