package gg.drak.opendonut.shop;

import gg.drak.opendonut.shop.virtual.VirtualProduct;
import gg.drak.opendonut.shop.virtual.VirtualShop;
import gg.drak.opendonut.shop.virtual.VirtualShopRegistry;
import gg.drak.opendonut.util.LegacyColors;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import gg.drak.opendonut.util.ChatText;

/**
 * Adds the held item to a shop category, preserving name / enchant / effect metadata.
 */
public final class ShopAddHandItemCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command.");
         return true;
      }
      if (!player.hasPermission("donutcore.admin")) {
         player.sendMessage(LegacyColors.color("#FF5555No permission."));
         return true;
      }
      if (args.length < 2 || args.length > 3) {
         player.sendMessage(LegacyColors.color("#FFED6AUsage: /shopaddhanditem <category> <price> [slot]"));
         return true;
      }

      String shopId = ShopYamlStore.resolveShopId(args[0]);
      if (shopId == null) {
         player.sendMessage(LegacyColors.color("#ff6a6aUnknown shop category: #ffed6a" + args[0]));
         player.sendMessage(LegacyColors.color(
            "#bdc8c9Categories: #ffed6a" + String.join(", ", ShopYamlStore.listCategoryIds())
         ));
         return true;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || hand.getType().isAir()) {
         player.sendMessage(LegacyColors.color("#ff6a6aHold an item to add."));
         return true;
      }

      double price;
      try {
         price = ChatText.parseFormattedPrice(args[1]);
      } catch (Exception exception) {
         try {
            price = Double.parseDouble(args[1]);
         } catch (NumberFormatException numberFormatException) {
            player.sendMessage(LegacyColors.color("#ff6a6aInvalid price."));
            return true;
         }
      }
      if (price <= 0.0D) {
         player.sendMessage(LegacyColors.color("#ff6a6aPrice must be greater than 0."));
         return true;
      }

      int slot;
      if (args.length == 3) {
         try {
            slot = Integer.parseInt(args[2]);
         } catch (NumberFormatException exception) {
            player.sendMessage(LegacyColors.color("#ff6a6aInvalid slot."));
            return true;
         }
         int size = 45;
         if (slot < 0 || slot >= size) {
            player.sendMessage(LegacyColors.color("#ff6a6aSlot must be between 0 and " + (size - 1) + "."));
            return true;
         }
      } else {
         slot = ShopYamlStore.findNextAvailableSlot(shopId);
         if (slot < 0) {
            player.sendMessage(LegacyColors.color("#ff6a6aNo free shop slots in #ffed6a" + shopId + "#ff6a6a."));
            return true;
         }
      }

      try {
         VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
         if (shop == null) {
            player.sendMessage(LegacyColors.color("#ff6a6aUnknown shop: #ffed6a" + shopId));
            return true;
         }
         VirtualProduct existing = shop.productAt(1, slot);
         VirtualProduct product = existing == null ? new VirtualProduct() : existing;
         if (existing == null) {
            product.setKey(ShopEditorGui.createFreshKey(shop, slot));
         }
         product.setItem(hand.clone());
         product.setSlot(slot);
         product.setPage(1);
         product.setCurrency(shop.defaultCurrency());
         product.pricing().setBuy(price);
         shop.putProduct(product);
         VirtualShopRegistry.get().save(shop);
         player.sendMessage(LegacyColors.color(
            "#bbff6aAdded #ffed6a" + hand.getType().name()
               + "#bbff6a to #ffed6a" + shopId
               + "#bbff6a slot #ffed6a" + slot
               + "#bbff6a for #ffed6a" + ChatText.formatPrice(price)
               + "#bbff6a."
         ));
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#ff6a6aFailed to save shop item: " + exception.getMessage()));
      }
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission("donutcore.admin")) {
         return Collections.emptyList();
      }
      if (args.length == 1) {
         String prefix = args[0].toLowerCase(Locale.ROOT);
         return ShopYamlStore.listCategoryIds().stream()
            .filter(id -> id.startsWith(prefix))
            .collect(Collectors.toList());
      }
      return Collections.emptyList();
   }
}
