package gg.drak.opendonut.explosiontoggle;

import gg.drak.opendonut.util.DurationParser;
import java.io.File;
import java.io.IOException;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * When enabled, all explosions are blocked server-wide.
 */
public final class ExplosionToggleService {
   private static ExplosionToggleService instance;

   private final JavaPlugin plugin;
   private final File file;
   private boolean enabled;
   private long expiresAtMillis;
   private BukkitTask expireTask;

   public ExplosionToggleService(JavaPlugin plugin) {
      this.plugin = plugin;
      this.file = new File(plugin.getDataFolder(), "explosiontoggle.yml");
      this.load();
      this.scheduleExpiry();
      instance = this;
   }

   public static ExplosionToggleService getInstance() {
      return instance;
   }

   public boolean isEnabled() {
      this.refreshExpiry();
      return this.enabled;
   }

   public String statusLabel() {
      return this.isEnabled() ? "on" : "off";
   }

   public long remainingMillis() {
      this.refreshExpiry();
      if (!this.enabled || this.expiresAtMillis <= 0L) {
         return 0L;
      }
      return Math.max(0L, this.expiresAtMillis - System.currentTimeMillis());
   }

   public boolean hasTemporaryExpiry() {
      this.refreshExpiry();
      return this.enabled && this.expiresAtMillis > 0L;
   }

   public void setEnabled(boolean enabled) {
      this.cancelExpireTask();
      this.enabled = enabled;
      this.expiresAtMillis = 0L;
      this.save();
   }

   public void enableTemporary(long ticks) {
      if (ticks <= 0L) {
         throw new IllegalArgumentException("Duration must be greater than zero.");
      }
      this.cancelExpireTask();
      this.enabled = true;
      this.expiresAtMillis = System.currentTimeMillis() + DurationParser.ticksToMillis(ticks);
      this.save();
      this.scheduleExpiry();
   }

   public String describeStatus() {
      if (!this.isEnabled()) {
         return "off";
      }
      if (!this.hasTemporaryExpiry()) {
         return "on";
      }
      long remainingTicks = Math.max(1L, this.remainingMillis() / 50L);
      return "on (temp " + DurationParser.formatTicks(remainingTicks) + " left)";
   }

   private void refreshExpiry() {
      if (!this.enabled || this.expiresAtMillis <= 0L) {
         return;
      }
      if (System.currentTimeMillis() >= this.expiresAtMillis) {
         this.enabled = false;
         this.expiresAtMillis = 0L;
         this.cancelExpireTask();
         this.save();
      }
   }

   private void scheduleExpiry() {
      this.cancelExpireTask();
      if (!this.enabled || this.expiresAtMillis <= 0L) {
         return;
      }
      long delayMillis = this.expiresAtMillis - System.currentTimeMillis();
      if (delayMillis <= 0L) {
         this.refreshExpiry();
         return;
      }
      long delayTicks = Math.max(1L, delayMillis / 50L);
      this.expireTask = Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
         this.refreshExpiry();
         if (!this.enabled) {
            this.plugin.getLogger().info("[ExplosionToggle] Temporary explosion block expired — explosions allowed again.");
         }
      }, delayTicks);
   }

   private void cancelExpireTask() {
      if (this.expireTask != null) {
         this.expireTask.cancel();
         this.expireTask = null;
      }
   }

   private void load() {
      FileConfiguration config = YamlConfiguration.loadConfiguration(this.file);
      this.enabled = config.getBoolean("enabled", false);
      this.expiresAtMillis = config.getLong("expires-at-millis", 0L);
      this.refreshExpiry();
   }

   private void save() {
      YamlConfiguration config = new YamlConfiguration();
      config.set("enabled", this.enabled);
      config.set("expires-at-millis", this.expiresAtMillis);
      try {
         if (!this.plugin.getDataFolder().exists() && !this.plugin.getDataFolder().mkdirs()) {
            this.plugin.getLogger().warning("[ExplosionToggle] Failed to create plugin data folder.");
         }
         config.save(this.file);
      } catch (IOException exception) {
         this.plugin.getLogger().log(Level.WARNING, "[ExplosionToggle] Failed to save explosiontoggle.yml", exception);
      }
   }
}
