package gg.drak.opendonut.workbench;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.entity.Player;

public enum WorkbenchType {
   CRAFTING("crafting", "craft", "workbench", "wb") {
      @Override
      public void open(Player player) {
         player.openWorkbench(null, true);
      }
   },
   ANVIL("anvil") {
      @Override
      public void open(Player player) {
         player.openAnvil(null, true);
      }
   },
   STONECUTTER("stonecutter") {
      @Override
      public void open(Player player) {
         player.openStonecutter(null, true);
      }
   },
   SMITHING("smithing", "smith") {
      @Override
      public void open(Player player) {
         player.openSmithingTable(null, true);
      }
   },
   GRINDSTONE("grindstone") {
      @Override
      public void open(Player player) {
         player.openGrindstone(null, true);
      }
   },
   LOOM("loom") {
      @Override
      public void open(Player player) {
         player.openLoom(null, true);
      }
   },
   CARTOGRAPHY("cartography", "cartographytable") {
      @Override
      public void open(Player player) {
         player.openCartographyTable(null, true);
      }
   },
   ENCHANTING("enchanting", "enchant", "etable", "enchantmenttable") {
      @Override
      public void open(Player player) {
         player.openEnchanting(null, true);
      }
   };

   private final String[] aliases;

   WorkbenchType(String... aliases) {
      this.aliases = aliases;
   }

   public abstract void open(Player player);

   public String primaryAlias() {
      return aliases[0];
   }

   public String[] aliases() {
      return aliases;
   }

   public static Optional<WorkbenchType> fromInput(String input) {
      if (input == null || input.isBlank()) {
         return Optional.empty();
      }
      String key = input.toLowerCase(Locale.ROOT);
      return Arrays.stream(values())
         .filter(type -> Arrays.stream(type.aliases).anyMatch(alias -> alias.equals(key)))
         .findFirst();
   }
}
