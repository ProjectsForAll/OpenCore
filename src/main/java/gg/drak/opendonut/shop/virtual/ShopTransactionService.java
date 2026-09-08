package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.shop.virtual.ShopEnums.ProductType;
import gg.drak.opendonut.shop.virtual.ShopEnums.ShopCurrency;
import gg.drak.opendonut.util.LegacyColors;
import java.util.HashMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import gg.drak.opendonut.util.ChatText;
import skido.KoOKKoOoOK;

public final class ShopTransactionService {
   private ShopTransactionService() {
   }

   public static String gateReason(Player player, VirtualShop shop, VirtualProduct product, boolean buying) {
      if (shop.permissionRequired() && !player.hasPermission(shop.permissionNode())) {
         return "#FF5555You don't have permission to use this shop.";
      }
      if (buying && !shop.buying()) {
         return "#FF5555Buying is disabled in this shop.";
      }
      if (!buying && !shop.selling()) {
         return "#FF5555Selling is disabled in this shop.";
      }
      if (!product.allowedRanks().isEmpty() && !hasAnyRank(player, product.allowedRanks())) {
         return "#FF5555Your rank cannot use this product.";
      }
      if (hasAnyRank(player, product.forbiddenRanks())) {
         return "#FF5555Your rank cannot use this product.";
      }
      if (!product.requiredPermissions().isEmpty() && !hasAnyPermission(player, product.requiredPermissions())) {
         return "#FF5555You don't have permission to use this product.";
      }
      if (hasAnyPermission(player, product.forbiddenPermissions())) {
         return "#FF5555You don't have permission to use this product.";
      }
      return null;
   }

   public static boolean buy(Player player, VirtualShop shop, VirtualProduct product, int amount) {
      String gate = gateReason(player, shop, product, true);
      if (gate != null) {
         player.sendMessage(LegacyColors.color(gate));
         return false;
      }
      if (amount <= 0 || !product.pricing().canBuy()) {
         player.sendMessage(LegacyColors.color("#FF5555This product cannot be bought."));
         return false;
      }
      if (product.type() == ProductType.COMMAND
         && product.commands().stream().noneMatch(command -> command != null && !command.isBlank())) {
         player.sendMessage(LegacyColors.color("#FF5555This product is not configured correctly."));
         return false;
      }
      ShopRuntimeState state = VirtualShopRegistry.get().state();
      refreshProductState(product, state.product(product.uuid()));
      ShopRuntimeState.PlayerLimitState limits = refreshPlayerLimits(player.getUniqueId(), product, state);
      if (product.limits().enabled() && product.limits().buyLimit() >= 0 && limits.buys() + amount > product.limits().buyLimit()) {
         player.sendMessage(LegacyColors.color("#FF5555You have reached the buy limit for this product."));
         return false;
      }
      ShopRuntimeState.ProductState productState = state.product(product.uuid());
      if (product.stock().enabled() && product.stock().capacity() >= 0 && productState.stock() < amount) {
         player.sendMessage(LegacyColors.color("#FF5555This product is out of stock."));
         return false;
      }
      double unit = product.pricing().currentBuy(productState);
      double total = unit * amount;
      ItemStack give = null;
      if (product.type() != ProductType.COMMAND) {
         give = product.createGiveItem();
         long itemCount = (long) product.amount() * amount;
         if (itemCount <= 0L || !canFitAmount(player.getInventory(), give, itemCount)) {
            player.sendMessage(LegacyColors.color("#FF5555Not enough inventory space."));
            return false;
         }
      }
      if (!withdraw(player, product.currency(), total)) {
         return false;
      }
      if (product.type() == ProductType.COMMAND) {
         for (int i = 0; i < amount; i++) {
            runCommands(player, product, 1);
         }
      } else {
         if (!giveItemAmount(player, give, (long) product.amount() * amount)) {
            deposit(player, product.currency(), total);
            player.sendMessage(LegacyColors.color("#FF5555Not enough inventory space."));
            return false;
         }
      }
      if (product.stock().enabled()) {
         productState.setStock(Math.max(0, productState.stock() - amount));
      }
      if (product.limits().enabled()) {
         limits.setBuys(limits.buys() + amount);
      }
      applyDynamic(product, productState, true, amount);
      VirtualShopRegistry.get().saveState();
      player.sendMessage(LegacyColors.color(
         "#55FF55Bought #FFAA00x" + amount + " #55FF55for #FFAA00" + format(product.currency(), total)
      ));
      return true;
   }

   public static int sell(Player player, VirtualShop shop, VirtualProduct product, int requested) {
      String gate = gateReason(player, shop, product, false);
      if (gate != null) {
         player.sendMessage(LegacyColors.color(gate));
         return 0;
      }
      if (requested <= 0 || !product.pricing().canSell() || product.type() != ProductType.ITEM) {
         player.sendMessage(LegacyColors.color("#FF5555This product cannot be sold."));
         return 0;
      }
      ShopRuntimeState state = VirtualShopRegistry.get().state();
      refreshProductState(product, state.product(product.uuid()));
      ShopRuntimeState.PlayerLimitState limits = refreshPlayerLimits(player.getUniqueId(), product, state);
      int available = countMatching(player, product);
      int amount = Math.min(requested, available);
      if (product.limits().enabled() && product.limits().sellLimit() >= 0) {
         amount = Math.min(amount, Math.max(0, product.limits().sellLimit() - limits.sells()));
      }
      ShopRuntimeState.ProductState productState = state.product(product.uuid());
      if (product.stock().enabled() && product.stock().capacity() >= 0) {
         amount = Math.min(amount, Math.max(0, product.stock().capacity() - productState.stock()));
      }
      if (amount <= 0) {
         player.sendMessage(LegacyColors.color("#FF5555You have nothing to sell."));
         return 0;
      }
      double unit = product.pricing().currentSell(productState);
      double total = unit * amount;
      if (!removeMatching(player, product, amount)) {
         player.sendMessage(LegacyColors.color("#FF5555Could not remove items."));
         return 0;
      }
      if (!deposit(player, product.currency(), total)) {
         // A failed payout must not destroy the player's items. Restore the
         // removed quantity as individual items so bundle-sized products work.
         ItemStack restore = product.createGiveItem();
         restore.setAmount(1);
         giveItemAmount(player, restore, amount);
         player.sendMessage(LegacyColors.color("#FF5555Could not pay for those items."));
         return 0;
      }
      if (product.stock().enabled()) {
         productState.setStock(productState.stock() + amount);
      }
      if (product.limits().enabled()) {
         limits.setSells(limits.sells() + amount);
      }
      applyDynamic(product, productState, false, amount);
      VirtualShopRegistry.get().saveState();
      player.sendMessage(LegacyColors.color(
         "#55FF55Sold #FFAA00x" + amount + " #55FF55for #FFAA00" + format(product.currency(), total)
      ));
      return amount;
   }

   public static int sellAll(Player player, VirtualShop shop) {
      int sold = 0;
      for (VirtualProduct product : shop.normalProducts()) {
         if (product.pricing().canSell() && product.type() == ProductType.ITEM) {
            int matching = countMatching(player, product);
            if (matching > 0) {
               sold += sell(player, shop, product, matching);
            }
         }
      }
      if (sold == 0) {
         player.sendMessage(LegacyColors.color("#FF5555You have nothing to sell."));
      }
      return sold;
   }

   public static String format(ShopCurrency currency, double amount) {
      if (currency == ShopCurrency.SHARDS) {
         return ((int) Math.ceil(amount)) + " shards";
      }
      return ChatText.formatPrice(amount);
   }

   public static String balanceText(Player player, ShopCurrency currency) {
      if (currency == ShopCurrency.SHARDS) {
         return KoOKKoOoOK.getInstance().getShards(player) + " shards";
      }
      Economy economy = DonutSMPCore.getInstance().getEconomy();
      if (economy == null) {
         return "0";
      }
      return ChatText.formatPrice(economy.getBalance(player));
   }

   public static void refreshProductState(VirtualProduct product, ShopRuntimeState.ProductState state) {
      long now = System.currentTimeMillis();
      if (product.stock().enabled() && product.stock().restockSeconds() > 0 && state.restockAt() > 0 && now >= state.restockAt()) {
         int min = product.stock().restockMin();
         int max = Math.max(min, product.stock().restockMax());
         int add = min == max ? min : ThreadLocalRandom.current().nextInt(min, max + 1);
         int next = state.stock() + add;
         if (product.stock().capacity() >= 0) {
            next = Math.min(product.stock().capacity(), next);
         }
         state.setStock(next);
         state.setRestockAt(now + product.stock().restockSeconds() * 1000L);
      } else if (product.stock().enabled() && state.restockAt() <= 0 && product.stock().restockSeconds() > 0) {
         state.setRestockAt(now + product.stock().restockSeconds() * 1000L);
         if (state.stock() <= 0 && product.stock().capacity() > 0) {
            state.setStock(product.stock().capacity());
         }
      }
      if (product.pricing().type() == ShopEnums.PriceType.FLOAT && (state.priceExpireAt() <= 0 || now >= state.priceExpireAt())) {
         rollFloat(product, state);
         state.setPriceExpireAt(now + product.pricing().floatIntervalSeconds() * 1000L);
      }
      if (product.pricing().type() == ShopEnums.PriceType.DYNAMIC && product.pricing().stabilizeIntervalSeconds() > 0) {
         if (state.stabilizeAt() <= 0) {
            state.setStabilizeAt(now + product.pricing().stabilizeIntervalSeconds() * 1000L);
         } else if (now >= state.stabilizeAt()) {
            double amount = product.pricing().stabilizeAmountPercent();
            state.setBuyOffset(towardsZero(state.buyOffset(), amount));
            state.setSellOffset(towardsZero(state.sellOffset(), amount));
            state.setStabilizeAt(now + product.pricing().stabilizeIntervalSeconds() * 1000L);
         }
      }
   }

   private static ShopRuntimeState.PlayerLimitState refreshPlayerLimits(
      UUID playerId,
      VirtualProduct product,
      ShopRuntimeState state
   ) {
      ShopRuntimeState.PlayerLimitState limits = state.playerLimit(playerId, product.uuid());
      if (product.limits().enabled() && product.limits().resetSeconds() > 0) {
         long now = System.currentTimeMillis();
         if (limits.resetAt() <= 0) {
            limits.setResetAt(now + product.limits().resetSeconds() * 1000L);
         } else if (now >= limits.resetAt()) {
            limits.setBuys(0);
            limits.setSells(0);
            limits.setResetAt(now + product.limits().resetSeconds() * 1000L);
         }
      }
      return limits;
   }

   private static void rollFloat(VirtualProduct product, ShopRuntimeState.ProductState state) {
      ProductPricing pricing = product.pricing();
      state.setBuyPrice(randomBetween(pricing.buyMin(), pricing.buyMax()));
      state.setSellPrice(randomBetween(pricing.sellMin(), pricing.sellMax()));
   }

   private static double randomBetween(double min, double max) {
      if (max < min) {
         double swap = min;
         min = max;
         max = swap;
      }
      if (min == max) {
         return min;
      }
      return ThreadLocalRandom.current().nextDouble(min, max);
   }

   private static double towardsZero(double value, double amount) {
      if (value > 0) {
         return Math.max(0.0D, value - amount);
      }
      if (value < 0) {
         return Math.min(0.0D, value + amount);
      }
      return 0.0D;
   }

   private static void applyDynamic(VirtualProduct product, ShopRuntimeState.ProductState state, boolean buy, int amount) {
      if (product.pricing().type() != ShopEnums.PriceType.DYNAMIC) {
         return;
      }
      double change = (buy ? product.pricing().buyOffsetPercent() : product.pricing().sellOffsetPercent()) * amount;
      state.setBuyOffset(clamp(
         state.buyOffset() + change,
         product.pricing().minOffsetPercent(),
         product.pricing().maxOffsetPercent()
      ));
      state.setSellOffset(clamp(
         state.sellOffset() + change,
         product.pricing().minOffsetPercent(),
         product.pricing().maxOffsetPercent()
      ));
   }

   private static double clamp(double value, double min, double max) {
      return Math.max(min, Math.min(max, value));
   }

   private static boolean withdraw(Player player, ShopCurrency currency, double amount) {
      if (amount <= 0.0D) {
         return true;
      }
      if (currency == ShopCurrency.SHARDS) {
         int shards = (int) Math.ceil(amount);
         if (!KoOKKoOoOK.getInstance().hasShards(player, shards)) {
            player.sendMessage(LegacyColors.color("#FF5555You don't have enough shards."));
            return false;
         }
         KoOKKoOoOK.getInstance().removeShards(player, shards);
         return true;
      }
      Economy economy = DonutSMPCore.getInstance().getEconomy();
      if (economy == null || !economy.has(player, amount)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have enough money."));
         return false;
      }
      if (!economy.withdrawPlayer(player, amount).transactionSuccess()) {
         player.sendMessage(LegacyColors.color("#FF5555The payment could not be processed."));
         return false;
      }
      return true;
   }

   private static boolean deposit(Player player, ShopCurrency currency, double amount) {
      if (amount <= 0.0D) {
         return true;
      }
      if (currency == ShopCurrency.SHARDS) {
         int shards = (int) Math.floor(amount);
         if (shards <= 0) {
            return false;
         }
         KoOKKoOoOK.getInstance().addShards(player, shards);
         return true;
      }
      Economy economy = DonutSMPCore.getInstance().getEconomy();
      if (economy == null) {
         return false;
      }
      return economy.depositPlayer(player, amount).transactionSuccess();
   }

   private static void runCommands(Player player, VirtualProduct product, int amount) {
      for (String command : product.commands()) {
         if (command == null || command.isBlank()) {
            continue;
         }
         String parsed = command
            .replace("%player%", player.getName())
            .replace("%player_name%", player.getName())
            .replace("%amount%", String.valueOf(amount));
         Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
      }
   }

   private static boolean giveItemAmount(Player player, ItemStack template, long amount) {
      if (template == null || template.getType().isAir()) {
         return false;
      }
      if (amount <= 0L) {
         return true;
      }
      if (!canFitAmount(player.getInventory(), template, amount)) {
         return false;
      }
      int maxStack = Math.max(1, template.getMaxStackSize());
      long remaining = amount;
      while (remaining > 0L) {
         ItemStack stack = template.clone();
         int stackAmount = (int) Math.min(maxStack, remaining);
         stack.setAmount(stackAmount);
         HashMap<Integer, ItemStack> leftover = new HashMap<>(player.getInventory().addItem(stack));
         if (!leftover.isEmpty()) {
            return false;
         }
         remaining -= stackAmount;
      }
      return true;
   }

   private static boolean canFitAmount(PlayerInventory inventory, ItemStack template, long required) {
      if (template == null || template.getType().isAir() || required <= 0L) {
         return false;
      }
      long capacity = 0L;
      int templateMax = Math.max(1, template.getMaxStackSize());
      for (ItemStack item : inventory.getStorageContents()) {
         if (item == null || item.getType().isAir()) {
            capacity += templateMax;
         } else if (item.isSimilar(template)) {
            capacity += Math.max(0, Math.min(templateMax, item.getMaxStackSize()) - item.getAmount());
         }
         if (capacity >= required) {
            return true;
         }
      }
      return capacity >= required;
   }

   public static int countMatching(Player player, VirtualProduct product) {
      int count = 0;
      for (ItemStack item : player.getInventory().getStorageContents()) {
         if (matches(product, item)) {
            count += item.getAmount();
         }
      }
      return count;
   }

   public static boolean matches(VirtualProduct product, ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return false;
      }
      ItemStack template = product.createGiveItem();
      if (product.compareNbt()) {
         ItemStack compare = item.clone();
         compare.setAmount(template.getAmount());
         return compare.isSimilar(template);
      }
      return item.getType() == template.getType();
   }

   private static boolean removeMatching(Player player, VirtualProduct product, int amount) {
      int remaining = amount;
      PlayerInventory inventory = player.getInventory();
      ItemStack[] contents = inventory.getStorageContents();
      for (int i = 0; i < contents.length && remaining > 0; i++) {
         ItemStack item = contents[i];
         if (!matches(product, item)) {
            continue;
         }
         int take = Math.min(remaining, item.getAmount());
         item.setAmount(item.getAmount() - take);
         if (item.getAmount() <= 0) {
            inventory.setItem(i, null);
         }
         remaining -= take;
      }
      return remaining == 0;
   }

   private static boolean hasAnyRank(Player player, Iterable<String> ranks) {
      for (String rank : ranks) {
         if (rank != null && !rank.isBlank() && player.hasPermission("group." + rank)) {
            return true;
         }
      }
      return false;
   }

   private static boolean hasAnyPermission(Player player, Iterable<String> permissions) {
      for (String permission : permissions) {
         if (permission != null && !permission.isBlank() && player.hasPermission(permission)) {
            return true;
         }
      }
      return false;
   }
}
