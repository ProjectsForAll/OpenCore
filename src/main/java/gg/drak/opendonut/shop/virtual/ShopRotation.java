package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.shop.virtual.ShopEnums.RefreshType;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public final class ShopRotation {
   private String id;
   private UUID uuid = UUID.randomUUID();
   private boolean notify = true;
   private Material icon = Material.CLOCK;
   private RefreshType refreshType = RefreshType.INTERVAL;
   private int intervalSeconds = 86400;
   private final Map<Integer, List<Integer>> slotsByPage = new LinkedHashMap<>();
   private final Map<String, Double> itemWeights = new LinkedHashMap<>();
   private final Map<DayOfWeek, List<String>> fixedTimes = new EnumMap<>(DayOfWeek.class);

   public String id() {
      return this.id;
   }

   public void setId(String id) {
      this.id = id;
   }

   public UUID uuid() {
      return this.uuid;
   }

   public void setUuid(UUID uuid) {
      this.uuid = uuid == null ? UUID.randomUUID() : uuid;
   }

   public boolean notifyPlayers() {
      return this.notify;
   }

   public void setNotify(boolean notify) {
      this.notify = notify;
   }

   public Material icon() {
      return this.icon == null ? Material.CLOCK : this.icon;
   }

   public void setIcon(Material icon) {
      this.icon = icon == null ? Material.CLOCK : icon;
   }

   public void setIcon(ItemStack item) {
      this.icon = item == null || item.getType().isAir() ? Material.CLOCK : item.getType();
   }

   public RefreshType refreshType() {
      return this.refreshType;
   }

   public void setRefreshType(RefreshType refreshType) {
      this.refreshType = refreshType == null ? RefreshType.INTERVAL : refreshType;
   }

   public int intervalSeconds() {
      return this.intervalSeconds;
   }

   public void setIntervalSeconds(int intervalSeconds) {
      this.intervalSeconds = Math.max(1, intervalSeconds);
   }

   public Map<Integer, List<Integer>> slotsByPage() {
      return this.slotsByPage;
   }

   public List<Integer> slotsForPage(int page) {
      return this.slotsByPage.computeIfAbsent(page, ignored -> new ArrayList<>());
   }

   public Map<String, Double> itemWeights() {
      return this.itemWeights;
   }

   public Map<DayOfWeek, List<String>> fixedTimes() {
      return this.fixedTimes;
   }
}
