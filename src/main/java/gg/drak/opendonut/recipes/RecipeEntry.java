package gg.drak.opendonut.recipes;

import java.util.List;
import org.bukkit.inventory.ItemStack;

/**
 * Immutable snapshot of a loaded server recipe for GUI display.
 */
public record RecipeEntry(
   String id,
   RecipeWorkstation workstation,
   ItemStack result,
   DisplayKind kind,
   ItemStack[] craftingGrid,
   List<ItemStack> shapelessInputs,
   ItemStack cookingInput,
   float experience,
   int cookingTimeTicks,
   ItemStack smithingTemplate,
   ItemStack smithingBase,
   ItemStack smithingAddition,
   ItemStack stonecutterInput,
   String typeLabel
) {
   public enum DisplayKind {
      SHAPED,
      SHAPELESS,
      COOKING,
      STONECUTTER,
      SMITHING,
      GENERIC
   }

   public ItemStack resultClone() {
      return this.result == null ? new ItemStack(org.bukkit.Material.AIR) : this.result.clone();
   }
}
