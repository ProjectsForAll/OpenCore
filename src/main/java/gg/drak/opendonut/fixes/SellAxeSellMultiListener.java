package gg.drak.opendonut.fixes;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import skido.KKoOK;
import skido.KoOKoOo0K;

/**
 * Records sell-axe chest sales toward sell-multi category totals (the jar handler deposits money but skips addSold).
 */
public final class SellAxeSellMultiListener implements Listener {
   private static final Map<UUID, Map<String, Double>> PENDING = new ConcurrentHashMap<>();

   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onBlockBreakPrepare(BlockBreakEvent event) {
      Player player = event.getPlayer();
      ItemStack hand = player.getInventory().getItemInMainHand();
      if (!SellItemCategoryHelper.isSellAxe(hand)) {
         return;
      }

      Block block = event.getBlock();
      if (!(block.getState() instanceof Container container)) {
         return;
      }

      if (KoOKoOo0K.protectedBlocks.contains(block.getLocation())) {
         return;
      }

      Map<String, Double> totals = SellItemCategoryHelper.totalsForContainer(container.getInventory(), player);
      if (totals.isEmpty()) {
         PENDING.remove(player.getUniqueId());
      } else {
         PENDING.put(player.getUniqueId(), totals);
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockBreakComplete(BlockBreakEvent event) {
      if (!event.isCancelled()) {
         PENDING.remove(event.getPlayer().getUniqueId());
         return;
      }

      Player player = event.getPlayer();
      Map<String, Double> totals = PENDING.remove(player.getUniqueId());
      if (totals == null || totals.isEmpty()) {
         return;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (!SellItemCategoryHelper.isSellAxe(hand)) {
         return;
      }

      KKoOK sellMulti = KKoOK.getInstance();
      for (Map.Entry<String, Double> entry : totals.entrySet()) {
         if (entry.getValue() > 0.0) {
            sellMulti.addSold(player, entry.getKey(), entry.getValue());
         }
      }
   }

   public static Map<UUID, Map<String, Double>> pendingForTests() {
      return Collections.unmodifiableMap(PENDING);
   }
}
