package gg.drak.opendonut.fixes;

import gg.drak.opendonut.DonutSMPCore;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Bat;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Optional drop: bats drop phantom membranes (1 base, increased by Looting).
 */
public final class BatPhantomMembraneListener implements Listener {
   private static final Enchantment LOOTING = Registry.ENCHANTMENT.get(NamespacedKey.minecraft("looting"));

   @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
   public void onBatDeath(EntityDeathEvent event) {
      if (!(event.getEntity() instanceof Bat)) {
         return;
      }

      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.getConfig().getBoolean("features.bat-phantom-membrane-drops", false)) {
         return;
      }

      int amount = 1 + ThreadLocalRandom.current().nextInt(lootingLevel(event.getEntity().getKiller()) + 1);
      event.getDrops().add(new ItemStack(Material.PHANTOM_MEMBRANE, amount));
   }

   private static int lootingLevel(Player killer) {
      if (killer == null || LOOTING == null) {
         return 0;
      }
      return Math.max(0, killer.getInventory().getItemInMainHand().getEnchantmentLevel(LOOTING));
   }
}
