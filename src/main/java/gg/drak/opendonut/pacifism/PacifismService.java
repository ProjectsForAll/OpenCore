package gg.drak.opendonut.pacifism;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.combat.CombatTags;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

public final class PacifismService {
   private static PacifismService instance;

   private final DonutSMPCore plugin;
   private final PacifismRepository repository;
   private final Map<UUID, Boolean> pvpEnabled = new ConcurrentHashMap<>();
   private final Map<UUID, Long> lastToggleMillis = new ConcurrentHashMap<>();

   private boolean defaultPvpEnabled;
   private boolean cooldownEnabled;
   private long cooldownMillis;
   private boolean blockToggleInCombat;
   private boolean worldListIsWhitelist;
   private Set<String> worldList;
   private double explosionRadius;
   private double fireRadius;
   private double windChargeRadius;

   public PacifismService(DonutSMPCore plugin, PacifismRepository repository) {
      this.plugin = plugin;
      this.repository = repository;
      this.reloadConfig();
      instance = this;
   }

   public static PacifismService getInstance() {
      return instance;
   }

   public void reloadConfig() {
      FileConfiguration config = this.plugin.getConfig();
      this.defaultPvpEnabled = config.getBoolean("pacifism.default-pvp-enabled", true);
      this.cooldownEnabled = config.getBoolean("pacifism.toggle.cooldown.enabled", true);
      long cooldownTicks = Math.max(0L, config.getLong("pacifism.toggle.cooldown.ticks", 600L));
      this.cooldownMillis = cooldownTicks * 50L;
      this.blockToggleInCombat = config.getBoolean("pacifism.toggle.block-in-combat", true);
      this.worldListIsWhitelist = config.getBoolean("pacifism.worlds.whitelist", false);
      this.worldList = config.getStringList("pacifism.worlds.list").stream()
         .map(String::trim)
         .filter(s -> !s.isEmpty())
         .map(String::toLowerCase)
         .collect(Collectors.toUnmodifiableSet());
      this.explosionRadius = Math.max(0.0D, config.getDouble("pacifism.explosions.radius", 15.0D));
      this.fireRadius = Math.max(0.0D, config.getDouble("pacifism.fire.radius", 3.0D));
      this.windChargeRadius = Math.max(0.0D, config.getDouble("pacifism.wind-charge.radius", 4.5D));
   }

   public void loadPlayer(UUID uuid) {
      PacifismRepository.PacifismRow row = this.repository.load(uuid).orElse(null);
      if (row == null) {
         this.pvpEnabled.put(uuid, this.defaultPvpEnabled);
         this.lastToggleMillis.put(uuid, 0L);
         return;
      }
      this.pvpEnabled.put(uuid, row.pvpEnabled());
      this.lastToggleMillis.put(uuid, row.lastToggleMillis());
   }

   public void unloadPlayer(UUID uuid) {
      Boolean enabled = this.pvpEnabled.remove(uuid);
      Long lastToggle = this.lastToggleMillis.remove(uuid);
      if (enabled == null) {
         return;
      }
      Player online = Bukkit.getPlayer(uuid);
      String name = online != null ? online.getName() : null;
      this.repository.save(uuid, name, enabled, lastToggle == null ? 0L : lastToggle);
   }

   public boolean isPvpEnabled(UUID uuid) {
      return this.pvpEnabled.getOrDefault(uuid, this.defaultPvpEnabled);
   }

   public boolean isPvpEnabled(Player player) {
      return player != null && this.isPvpEnabled(player.getUniqueId());
   }

   public boolean isPacifist(Player player) {
      return player != null && !this.isPvpEnabled(player);
   }

   public boolean canWorldPacify(World world) {
      if (world == null) {
         return false;
      }
      String name = world.getName().toLowerCase();
      boolean listed = this.worldList.contains(name);
      return this.worldListIsWhitelist ? listed : !listed;
   }

   public double explosionRadius() {
      return this.explosionRadius;
   }

   public double fireRadius() {
      return this.fireRadius;
   }

   public double windChargeRadius() {
      return this.windChargeRadius;
   }

   public long cooldownMillisLeft(UUID uuid) {
      if (!this.cooldownEnabled || this.cooldownMillis <= 0L) {
         return 0L;
      }
      long last = this.lastToggleMillis.getOrDefault(uuid, 0L);
      if (last <= 0L) {
         return 0L;
      }
      long left = this.cooldownMillis - (System.currentTimeMillis() - last);
      return Math.max(0L, left);
   }

   public enum ToggleResult {
      ENABLED,
      DISABLED,
      COOLDOWN,
      IN_COMBAT,
      FAILED
   }

   public ToggleResult toggle(Player player, boolean force) {
      if (player == null) {
         return ToggleResult.FAILED;
      }
      return this.setPvpEnabled(player, !this.isPvpEnabled(player), force);
   }

   public ToggleResult setPvpEnabled(Player player, boolean enabled, boolean force) {
      if (player == null) {
         return ToggleResult.FAILED;
      }

      boolean current = this.isPvpEnabled(player);
      if (current == enabled) {
         return enabled ? ToggleResult.ENABLED : ToggleResult.DISABLED;
      }

      if (!force) {
         if (this.blockToggleInCombat && CombatTags.isInCombat(player)) {
            return ToggleResult.IN_COMBAT;
         }
         if (this.cooldownMillisLeft(player.getUniqueId()) > 0L) {
            return ToggleResult.COOLDOWN;
         }
      }

      long now = System.currentTimeMillis();
      this.pvpEnabled.put(player.getUniqueId(), enabled);
      // Cooldown applies when turning PVP off (or any change) — match reference: stamp on disable path mainly,
      // but stamp on every successful toggle so spam-toggling is limited either way.
      this.lastToggleMillis.put(player.getUniqueId(), now);
      if (!this.repository.save(player.getUniqueId(), player.getName(), enabled, now)) {
         return ToggleResult.FAILED;
      }
      return enabled ? ToggleResult.ENABLED : ToggleResult.DISABLED;
   }

   public boolean isPacifistInRadius(org.bukkit.Location location, double radius) {
      return this.isPacifistInRadius(location, radius, null);
   }

   public boolean isPacifistInRadius(org.bukkit.Location location, double radius, UUID excludedPlayer) {
      if (location == null || location.getWorld() == null || radius <= 0.0D) {
         return false;
      }
      if (!this.canWorldPacify(location.getWorld())) {
         return false;
      }
      for (org.bukkit.entity.Entity entity : location.getWorld().getNearbyEntities(location, radius, radius, radius)) {
         if (entity instanceof Player player
            && (excludedPlayer == null || !excludedPlayer.equals(player.getUniqueId()))
            && this.isPacifist(player)) {
            return true;
         }
      }
      return false;
   }
}
