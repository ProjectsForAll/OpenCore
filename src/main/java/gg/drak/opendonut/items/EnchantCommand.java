package gg.drak.opendonut.items;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

public final class EnchantCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutitems.enchant";
   public static final String PERMISSION_UNSAFE = "donutitems.enchant.unsafe";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }
      if (args.length < 1) {
         player.sendMessage(LegacyColors.color("#FF5555Usage: /enchant <enchantment> [level|remove]"));
         return true;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || hand.getType().isAir() || hand.getAmount() <= 0) {
         player.sendMessage(LegacyColors.color("#FF5555Hold an item to enchant."));
         return true;
      }

      Enchantment enchantment = resolveEnchantment(args[0]);
      if (enchantment == null) {
         player.sendMessage(LegacyColors.color("#FF5555Unknown enchantment: #FFFFFF" + args[0]));
         return true;
      }

      if (!hasEnchantAccess(player, enchantment)) {
         player.sendMessage(LegacyColors.color(
            "#FF5555You don't have permission for #FFFFFF" + enchantmentKey(enchantment) + "#FF5555."
         ));
         return true;
      }

      ItemMeta meta = hand.getItemMeta();
      if (meta == null) {
         player.sendMessage(LegacyColors.color("#FF5555That item cannot be enchanted."));
         return true;
      }

      if (args.length >= 2 && (isRemove(args[1]) || "0".equals(args[1]))) {
         if (!removeEnchant(meta, enchantment)) {
            player.sendMessage(LegacyColors.color(
               "#FF5555Your item doesn't have #FFFFFF" + prettyName(enchantment) + "#FF5555."
            ));
            return true;
         }
         hand.setItemMeta(meta);
         player.getInventory().setItemInMainHand(hand);
         player.sendMessage(LegacyColors.color(
            "#00FC88Removed #38C1FC" + prettyName(enchantment) + "#00FC88 from your item."
         ));
         return true;
      }

      int level = 1;
      if (args.length >= 2) {
         try {
            level = Integer.parseInt(args[1]);
         } catch (NumberFormatException ex) {
            player.sendMessage(LegacyColors.color("#FF5555Invalid level: #FFFFFF" + args[1]));
            return true;
         }
      }

      if (level < 1) {
         player.sendMessage(LegacyColors.color("#FF5555Level must be at least 1 (or use #FFFFFF remove#FF5555)."));
         return true;
      }

      boolean unsafe = player.hasPermission(PERMISSION_UNSAFE);
      int maxLevel = enchantment.getMaxLevel();
      if (level > maxLevel && !unsafe) {
         player.sendMessage(LegacyColors.color(
            "#FF5555Max level for #FFFFFF" + prettyName(enchantment)
               + "#FF5555 is #FFFFFF" + maxLevel + "#FF5555."
         ));
         return true;
      }
      if (level > 255) {
         player.sendMessage(LegacyColors.color("#FF5555Level cannot exceed 255."));
         return true;
      }

      boolean book = meta instanceof EnchantmentStorageMeta;
      if (!unsafe && !book && !enchantment.canEnchantItem(hand)) {
         player.sendMessage(LegacyColors.color(
            "#FF5555#FFFFFF" + prettyName(enchantment) + "#FF5555 cannot be applied to that item."
         ));
         return true;
      }

      applyEnchant(meta, enchantment, level, unsafe || level > maxLevel);
      hand.setItemMeta(meta);
      player.getInventory().setItemInMainHand(hand);
      player.sendMessage(LegacyColors.color(
         "#00FC88Applied #38C1FC" + prettyName(enchantment) + " " + toRoman(level)
            + "#00FC88 to your item."
      ));
      return true;
   }

   /**
    * Base {@code donutitems.enchant} allows all enchantments unless a specific
    * {@code donutitems.enchant.<name>} node is explicitly set (e.g. denied in LuckPerms).
    * Grant {@code donutitems.enchant.*} to allow-list specific enchants via wildcards.
    */
   private static boolean hasEnchantAccess(Player player, Enchantment enchantment) {
      String specific = enchantPermission(enchantment);
      if (player.isPermissionSet(specific)) {
         return player.hasPermission(specific);
      }
      return true;
   }

   private static boolean removeEnchant(ItemMeta meta, Enchantment enchantment) {
      if (meta instanceof EnchantmentStorageMeta storage) {
         if (!storage.hasStoredEnchant(enchantment)) {
            return false;
         }
         return storage.removeStoredEnchant(enchantment);
      }
      if (!meta.hasEnchant(enchantment)) {
         return false;
      }
      return meta.removeEnchant(enchantment);
   }

   private static void applyEnchant(ItemMeta meta, Enchantment enchantment, int level, boolean unsafe) {
      if (meta instanceof EnchantmentStorageMeta storage) {
         storage.addStoredEnchant(enchantment, level, unsafe);
         return;
      }
      meta.addEnchant(enchantment, level, unsafe);
   }

   private static Enchantment resolveEnchantment(String input) {
      String normalized = input.toLowerCase(Locale.ROOT).trim().replace(' ', '_');
      if (normalized.isEmpty()) {
         return null;
      }

      NamespacedKey key = normalized.contains(":")
         ? NamespacedKey.fromString(normalized)
         : NamespacedKey.minecraft(normalized);
      if (key != null) {
         Enchantment byKey = Registry.ENCHANTMENT.get(key);
         if (byKey != null) {
            return byKey;
         }
      }

      for (Enchantment enchantment : Registry.ENCHANTMENT) {
         NamespacedKey enchantKey = enchantment.getKey();
         if (enchantKey.getKey().equalsIgnoreCase(normalized)
            || enchantKey.toString().equalsIgnoreCase(normalized)) {
            return enchantment;
         }
      }

      return Enchantment.getByName(normalized.toUpperCase(Locale.ROOT));
   }

   private static String enchantPermission(Enchantment enchantment) {
      return PERMISSION + "." + enchantment.getKey().getKey();
   }

   private static String enchantmentKey(Enchantment enchantment) {
      return enchantment.getKey().getKey();
   }

   private static String prettyName(Enchantment enchantment) {
      String key = enchantmentKey(enchantment);
      String[] parts = key.split("_");
      StringBuilder builder = new StringBuilder();
      for (String part : parts) {
         if (part.isEmpty()) {
            continue;
         }
         if (!builder.isEmpty()) {
            builder.append(' ');
         }
         builder.append(Character.toUpperCase(part.charAt(0)));
         if (part.length() > 1) {
            builder.append(part.substring(1));
         }
      }
      return builder.toString();
   }

   private static boolean isRemove(String token) {
      String normalized = token.toLowerCase(Locale.ROOT);
      return normalized.equals("remove")
         || normalized.equals("clear")
         || normalized.equals("off")
         || normalized.equals("none");
   }

   private static String toRoman(int level) {
      return switch (level) {
         case 1 -> "I";
         case 2 -> "II";
         case 3 -> "III";
         case 4 -> "IV";
         case 5 -> "V";
         case 6 -> "VI";
         case 7 -> "VII";
         case 8 -> "VIII";
         case 9 -> "IX";
         case 10 -> "X";
         default -> String.valueOf(level);
      };
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         String prefix = args[0].toLowerCase(Locale.ROOT);
         List<String> matches = new ArrayList<>();
         for (Enchantment enchantment : Registry.ENCHANTMENT) {
            String key = enchantment.getKey().getKey();
            if (key.startsWith(prefix)) {
               matches.add(key);
            }
         }
         Collections.sort(matches);
         return matches.size() > 50 ? matches.subList(0, 50) : matches;
      }

      if (args.length == 2) {
         String prefix = args[1].toLowerCase(Locale.ROOT);
         List<String> options = new ArrayList<>(List.of("1", "2", "3", "4", "5", "remove"));
         Enchantment enchantment = resolveEnchantment(args[0]);
         if (enchantment != null) {
            options.add(String.valueOf(enchantment.getMaxLevel()));
         }
         return options.stream().distinct().filter(value -> value.startsWith(prefix)).sorted().toList();
      }

      return Collections.emptyList();
   }
}
