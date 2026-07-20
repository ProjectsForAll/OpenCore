package gg.drak.opendonut.recipes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.BlastingRecipe;
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.SmithingRecipe;
import org.bukkit.inventory.SmithingTransformRecipe;
import org.bukkit.inventory.SmithingTrimRecipe;
import org.bukkit.inventory.SmokingRecipe;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.inventory.ComplexRecipe;

public final class RecipesService {
   private static RecipesService instance;

   private final AtomicReference<Snapshot> snapshot = new AtomicReference<>(Snapshot.empty());

   public RecipesService() {
      instance = this;
      this.reload();
   }

   public static RecipesService getInstance() {
      return instance;
   }

   public void reload() {
      EnumMap<RecipeWorkstation, List<RecipeEntry>> byWorkstation = new EnumMap<>(RecipeWorkstation.class);
      for (RecipeWorkstation workstation : RecipeWorkstation.values()) {
         byWorkstation.put(workstation, new ArrayList<>());
      }

      int total = 0;
      Iterator<Recipe> iterator = Bukkit.recipeIterator();
      while (iterator.hasNext()) {
         Recipe recipe = iterator.next();
         RecipeEntry entry = toEntry(recipe, total);
         if (entry == null) {
            continue;
         }
         byWorkstation.get(entry.workstation()).add(entry);
         total++;
      }

      for (List<RecipeEntry> list : byWorkstation.values()) {
         list.sort((a, b) -> {
            String left = materialName(a.result());
            String right = materialName(b.result());
            int cmp = left.compareToIgnoreCase(right);
            if (cmp != 0) {
               return cmp;
            }
            return a.id().compareToIgnoreCase(b.id());
         });
      }

      EnumMap<RecipeWorkstation, List<RecipeEntry>> frozen = new EnumMap<>(RecipeWorkstation.class);
      for (Map.Entry<RecipeWorkstation, List<RecipeEntry>> entry : byWorkstation.entrySet()) {
         frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
      }
      this.snapshot.set(new Snapshot(Collections.unmodifiableMap(frozen), total));
   }

   public int totalRecipes() {
      return this.snapshot.get().total();
   }

   public int count(RecipeWorkstation workstation) {
      return this.get(workstation).size();
   }

   public List<RecipeEntry> get(RecipeWorkstation workstation) {
      if (workstation == null) {
         return List.of();
      }
      return this.snapshot.get().byWorkstation().getOrDefault(workstation, List.of());
   }

   public RecipeEntry getById(String id) {
      if (id == null || id.isBlank()) {
         return null;
      }
      for (List<RecipeEntry> list : this.snapshot.get().byWorkstation().values()) {
         for (RecipeEntry entry : list) {
            if (entry.id().equals(id)) {
               return entry;
            }
         }
      }
      return null;
   }

   private static RecipeEntry toEntry(Recipe recipe, int fallbackIndex) {
      if (recipe == null) {
         return null;
      }

      ItemStack result = safeClone(recipe.getResult());
      if (result == null || result.getType().isAir()) {
         // Keep complex/special recipes discoverable under Other if keyed.
         if (!(recipe instanceof ComplexRecipe)) {
            return null;
         }
         result = new ItemStack(Material.KNOWLEDGE_BOOK);
      }

      String id = resolveId(recipe, fallbackIndex);

      if (recipe instanceof ShapedRecipe shaped) {
         return new RecipeEntry(
            id,
            RecipeWorkstation.CRAFTING,
            result,
            RecipeEntry.DisplayKind.SHAPED,
            buildShapedGrid(shaped),
            List.of(),
            null,
            0F,
            0,
            null,
            null,
            null,
            null,
            "Shaped"
         );
      }

      if (recipe instanceof ShapelessRecipe shapeless) {
         List<ItemStack> inputs = new ArrayList<>();
         for (RecipeChoice choice : shapeless.getChoiceList()) {
            ItemStack stack = choiceToItem(choice);
            if (stack != null && !stack.getType().isAir()) {
               inputs.add(stack);
            }
         }
         return new RecipeEntry(
            id,
            RecipeWorkstation.CRAFTING,
            result,
            RecipeEntry.DisplayKind.SHAPELESS,
            new ItemStack[9],
            List.copyOf(inputs),
            null,
            0F,
            0,
            null,
            null,
            null,
            null,
            "Shapeless"
         );
      }

      if (recipe instanceof FurnaceRecipe furnace) {
         return cookingEntry(id, RecipeWorkstation.FURNACE, result, furnace, "Furnace");
      }
      if (recipe instanceof BlastingRecipe blasting) {
         return cookingEntry(id, RecipeWorkstation.BLAST_FURNACE, result, blasting, "Blasting");
      }
      if (recipe instanceof SmokingRecipe smoking) {
         return cookingEntry(id, RecipeWorkstation.SMOKER, result, smoking, "Smoking");
      }
      if (recipe instanceof CampfireRecipe campfire) {
         return cookingEntry(id, RecipeWorkstation.CAMPFIRE, result, campfire, "Campfire");
      }

      if (recipe instanceof StonecuttingRecipe stonecutting) {
         return new RecipeEntry(
            id,
            RecipeWorkstation.STONECUTTER,
            result,
            RecipeEntry.DisplayKind.STONECUTTER,
            new ItemStack[9],
            List.of(),
            null,
            0F,
            0,
            null,
            null,
            null,
            choiceToItem(stonecutting.getInputChoice()),
            "Stonecutting"
         );
      }

      if (recipe instanceof SmithingTransformRecipe transform) {
         return new RecipeEntry(
            id,
            RecipeWorkstation.SMITHING,
            result,
            RecipeEntry.DisplayKind.SMITHING,
            new ItemStack[9],
            List.of(),
            null,
            0F,
            0,
            choiceToItem(transform.getTemplate()),
            choiceToItem(transform.getBase()),
            choiceToItem(transform.getAddition()),
            null,
            "Smithing Transform"
         );
      }

      if (recipe instanceof SmithingTrimRecipe trim) {
         return new RecipeEntry(
            id,
            RecipeWorkstation.SMITHING,
            result,
            RecipeEntry.DisplayKind.SMITHING,
            new ItemStack[9],
            List.of(),
            null,
            0F,
            0,
            choiceToItem(trim.getTemplate()),
            choiceToItem(trim.getBase()),
            choiceToItem(trim.getAddition()),
            null,
            "Smithing Trim"
         );
      }

      if (recipe instanceof SmithingRecipe smithing) {
         return new RecipeEntry(
            id,
            RecipeWorkstation.SMITHING,
            result,
            RecipeEntry.DisplayKind.SMITHING,
            new ItemStack[9],
            List.of(),
            null,
            0F,
            0,
            null,
            choiceToItem(smithing.getBase()),
            choiceToItem(smithing.getAddition()),
            null,
            "Smithing"
         );
      }

      return new RecipeEntry(
         id,
         RecipeWorkstation.OTHER,
         result,
         RecipeEntry.DisplayKind.GENERIC,
         new ItemStack[9],
         List.of(),
         null,
         0F,
         0,
         null,
         null,
         null,
         null,
         recipe.getClass().getSimpleName()
      );
   }

   private static RecipeEntry cookingEntry(
      String id,
      RecipeWorkstation workstation,
      ItemStack result,
      CookingRecipe<?> cooking,
      String label
   ) {
      return new RecipeEntry(
         id,
         workstation,
         result,
         RecipeEntry.DisplayKind.COOKING,
         new ItemStack[9],
         List.of(),
         choiceToItem(cooking.getInputChoice()),
         cooking.getExperience(),
         cooking.getCookingTime(),
         null,
         null,
         null,
         null,
         label
      );
   }

   private static ItemStack[] buildShapedGrid(ShapedRecipe shaped) {
      ItemStack[] grid = new ItemStack[9];
      String[] shape = shaped.getShape();
      Map<Character, RecipeChoice> choiceMap = shaped.getChoiceMap();
      for (int row = 0; row < shape.length && row < 3; row++) {
         String line = shape[row];
         for (int col = 0; col < line.length() && col < 3; col++) {
            char key = line.charAt(col);
            if (key == ' ') {
               continue;
            }
            grid[row * 3 + col] = choiceToItem(choiceMap.get(key));
         }
      }
      return grid;
   }

   private static ItemStack choiceToItem(RecipeChoice choice) {
      if (choice == null) {
         return null;
      }
      try {
         ItemStack example = choice.getItemStack();
         if (example != null && !example.getType().isAir()) {
            return example.clone();
         }
      } catch (Throwable ignored) {
      }

      if (choice instanceof RecipeChoice.MaterialChoice materialChoice) {
         List<Material> choices = materialChoice.getChoices();
         if (!choices.isEmpty()) {
            return new ItemStack(choices.getFirst());
         }
      }
      if (choice instanceof RecipeChoice.ExactChoice exactChoice) {
         List<ItemStack> choices = exactChoice.getChoices();
         if (!choices.isEmpty() && choices.getFirst() != null) {
            return choices.getFirst().clone();
         }
      }
      return null;
   }

   private static ItemStack safeClone(ItemStack stack) {
      if (stack == null) {
         return null;
      }
      return stack.clone();
   }

   private static String resolveId(Recipe recipe, int fallbackIndex) {
      if (recipe instanceof org.bukkit.Keyed keyed) {
         return keyed.getKey().toString();
      }
      ItemStack result = recipe.getResult();
      String material = result == null ? "unknown" : result.getType().name().toLowerCase(Locale.ROOT);
      return "recipe:" + material + ":" + fallbackIndex;
   }

   private static String materialName(ItemStack stack) {
      if (stack == null || stack.getType().isAir()) {
         return "";
      }
      return stack.getType().name();
   }

   private record Snapshot(Map<RecipeWorkstation, List<RecipeEntry>> byWorkstation, int total) {
      static Snapshot empty() {
         EnumMap<RecipeWorkstation, List<RecipeEntry>> map = new EnumMap<>(RecipeWorkstation.class);
         for (RecipeWorkstation workstation : RecipeWorkstation.values()) {
            map.put(workstation, List.of());
         }
         return new Snapshot(Collections.unmodifiableMap(map), 0);
      }
   }
}
