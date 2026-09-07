package gg.drak.opendonut.stats;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.gui.AbstractInventoryGui;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import skido.oOKoOoOK;

/**
 * Opens collection/progression GUIs immediately from {@link StatsRegistry}, then
 * refreshes the already-open inventory once that player's container is hydrated.
 */
public final class StatsGuiRefresh {
   private static final List<OpenGui> OPEN = new CopyOnWriteArrayList<>();

   private StatsGuiRefresh() {
   }

   public static void open(
      Player viewer,
      UUID target,
      String targetName,
      AbstractInventoryGui gui,
      Runnable populateAndOpen,
      Runnable refreshDisplay
   ) {
      if (viewer == null || target == null || populateAndOpen == null) {
         return;
      }

      populateAndOpen.run();
      bind(viewer, target, gui, refreshDisplay);

      StatsRegistry registry = StatsRegistry.get();
      if (registry == null) {
         return;
      }

      StatsContainer container = registry.getOrCreate(target, targetName);
      if (container.isHydrated()) {
         return;
      }

      registry.ensureLoadedAsync(target, targetName, () -> runOnPlayer(viewer, () -> {
         if (!viewer.isOnline()) {
            return;
         }
         if (refreshDisplay != null) {
            refreshDisplay.run();
         }
      }));
   }

   public static void bind(Player viewer, UUID target, AbstractInventoryGui gui, Runnable refreshDisplay) {
      if (viewer == null || target == null || gui == null || refreshDisplay == null) {
         return;
      }
      prune();
      // A player can only view one top inventory at a time. Retaining older
      // registrations causes every later refresh to rebuild stale GUI objects.
      OPEN.removeIf(open -> viewer.getUniqueId().equals(open.viewer));
      OPEN.add(new OpenGui(viewer.getUniqueId(), target, gui, refreshDisplay));
   }

   public static void notifyTarget(UUID target) {
      if (target == null) {
         return;
      }
      for (OpenGui open : OPEN) {
         if (target.equals(open.target)) {
            refreshIfViewing(open);
         }
      }
      prune();
   }

   public static void notifyAllOpen() {
      for (OpenGui open : OPEN) {
         refreshIfViewing(open);
      }
      prune();
   }

   private static void refreshIfViewing(OpenGui open) {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return;
      }
      plugin.getServer().getScheduler().runTask(plugin, () -> {
         Player viewer = plugin.getServer().getPlayer(open.viewer);
         if (viewer == null || !viewer.isOnline()) {
            return;
         }
         InventoryHolder holder = viewer.getOpenInventory().getTopInventory().getHolder();
         if (holder != open.gui) {
            OPEN.remove(open);
            return;
         }
         open.refresh.run();
      });
   }

   private static void prune() {
      Iterator<OpenGui> iterator = OPEN.iterator();
      while (iterator.hasNext()) {
         OpenGui open = iterator.next();
         Player viewer = DonutSMPCore.getInstance() == null
            ? null
            : DonutSMPCore.getInstance().getServer().getPlayer(open.viewer);
         if (viewer == null || !viewer.isOnline()) {
            OPEN.remove(open);
         }
      }
   }

   public static void runOnPlayer(Player player, Runnable task) {
      if (player == null || task == null) {
         return;
      }
      try {
         oOKoOoOK scheduler = oOKoOoOK.getInstance();
         if (scheduler != null) {
            scheduler.runAtEntity(player, task);
            return;
         }
      } catch (Throwable ignored) {
         // Fall through to Bukkit scheduler.
      }
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin != null) {
         plugin.getServer().getScheduler().runTask(plugin, task);
      }
   }

   private record OpenGui(UUID viewer, UUID target, AbstractInventoryGui gui, Runnable refresh) {
   }
}
