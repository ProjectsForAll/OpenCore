package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.DonutSMPCore;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

public final class RotationScheduler {
   private static RotationScheduler instance;
   private BukkitTask task;

   private RotationScheduler() {
   }

   public static RotationScheduler get() {
      if (instance == null) {
         instance = new RotationScheduler();
      }
      return instance;
   }

   public void start() {
      this.stop();
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      this.task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L * 10);
      this.tick();
   }

   public void stop() {
      if (this.task != null) {
         this.task.cancel();
         this.task = null;
      }
   }

   public void tick() {
      long now = System.currentTimeMillis();
      boolean changed = false;
      for (VirtualShop shop : VirtualShopRegistry.get().shops()) {
         for (ShopRotation rotation : shop.rotations().values()) {
            ShopRuntimeState.RotationState state = VirtualShopRegistry.get().state().rotation(rotation.uuid());
            if (state.nextAt() <= 0L || now >= state.nextAt()) {
               this.rotate(shop, rotation, state);
               state.setNextAt(this.nextAt(rotation, now));
               changed = true;
            }
         }
      }
      if (changed) {
         VirtualShopRegistry.get().saveState();
      }
   }

   public void rotateNow(VirtualShop shop, ShopRotation rotation) {
      ShopRuntimeState.RotationState state = VirtualShopRegistry.get().state().rotation(rotation.uuid());
      this.rotate(shop, rotation, state);
      state.setNextAt(this.nextAt(rotation, System.currentTimeMillis()));
      VirtualShopRegistry.get().saveState();
      if (rotation.notifyPlayers()) {
         Bukkit.broadcastMessage("Shop " + shop.name() + " rotation " + rotation.id() + " refreshed.");
      }
   }

   private void rotate(VirtualShop shop, ShopRotation rotation, ShopRuntimeState.RotationState state) {
      state.itemsByPage().clear();
      for (Map.Entry<Integer, List<Integer>> pageEntry : rotation.slotsByPage().entrySet()) {
         int page = pageEntry.getKey();
         List<String> pool = new ArrayList<>();
         for (Map.Entry<String, Double> weight : rotation.itemWeights().entrySet()) {
            VirtualProduct product = shop.product(weight.getKey());
            if (product != null && product.rotating()) {
               int copies = Math.max(1, (int) Math.round(Math.max(1.0D, weight.getValue())));
               for (int i = 0; i < copies; i++) {
                  pool.add(weight.getKey());
               }
            }
         }
         Collections.shuffle(pool);
         ArrayList<String> picked = new ArrayList<>();
         for (int i = 0; i < pageEntry.getValue().size() && !pool.isEmpty(); i++) {
            String key = pool.remove(ThreadLocalRandom.current().nextInt(pool.size()));
            picked.add(key);
            pool.removeIf(key::equals);
         }
         state.itemsByPage().put(page, picked);
      }
   }

   public VirtualProduct productAt(VirtualShop shop, ShopRotation rotation, int page, int slotIndex) {
      List<Integer> slots = rotation.slotsByPage().getOrDefault(page, List.of());
      int index = slots.indexOf(slotIndex);
      if (index < 0) {
         return null;
      }
      List<String> keys = VirtualShopRegistry.get().state().rotation(rotation.uuid()).itemsByPage().getOrDefault(page, List.of());
      if (index >= keys.size()) {
         return null;
      }
      return shop.product(keys.get(index));
   }

   public VirtualProduct rotatingProductAt(VirtualShop shop, int page, int slot) {
      for (ShopRotation rotation : shop.rotations().values()) {
         if (rotation.slotsForPage(page).contains(slot)) {
            VirtualProduct product = this.productAt(shop, rotation, page, slot);
            if (product != null) {
               return product;
            }
         }
      }
      return null;
   }

   private long nextAt(ShopRotation rotation, long now) {
      if (rotation.refreshType() == ShopEnums.RefreshType.INTERVAL) {
         return now + rotation.intervalSeconds() * 1000L;
      }
      LocalDateTime current = LocalDateTime.now();
      LocalDateTime best = null;
      for (int dayOffset = 0; dayOffset < 8; dayOffset++) {
         LocalDateTime day = current.plusDays(dayOffset);
         DayOfWeek week = day.getDayOfWeek();
         List<String> times = rotation.fixedTimes().getOrDefault(week, List.of());
         for (String time : times) {
            LocalTime parsed = parseTime(time);
            if (parsed == null) {
               continue;
            }
            LocalDateTime candidate = day.withHour(parsed.getHour()).withMinute(parsed.getMinute()).withSecond(0).withNano(0);
            if (candidate.isAfter(current) && (best == null || candidate.isBefore(best))) {
               best = candidate;
            }
         }
      }
      if (best == null) {
         return now + 86400_000L;
      }
      return java.sql.Timestamp.valueOf(best).getTime();
   }

   private static LocalTime parseTime(String raw) {
      try {
         String[] parts = raw.split(":");
         return LocalTime.of(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
      } catch (RuntimeException ignored) {
         return null;
      }
   }
}
