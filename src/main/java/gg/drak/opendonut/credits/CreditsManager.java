package gg.drak.opendonut.credits;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.OfflinePlayer;

public final class CreditsManager {
   private static CreditsManager instance;

   private final CreditsRepository repository;
   private final ConcurrentHashMap<UUID, Long> cache = new ConcurrentHashMap<>();
   private final NumberFormat formatter = NumberFormat.getIntegerInstance(Locale.US);

   public CreditsManager(CreditsRepository repository) {
      this.repository = repository;
      instance = this;
   }

   public static CreditsManager getInstance() {
      return instance;
   }

   public void loadPlayer(UUID uuid) {
      this.cache.put(uuid, this.repository.loadBalance(uuid));
   }

   public void unloadPlayer(UUID uuid) {
      this.cache.remove(uuid);
   }

   public long getBalance(UUID uuid) {
      return this.cache.computeIfAbsent(uuid, this.repository::loadBalance);
   }

   public long getBalance(OfflinePlayer player) {
      return this.getBalance(player.getUniqueId());
   }

   public String format(long amount) {
      return this.formatter.format(amount);
   }

   public boolean setBalance(UUID uuid, String playerName, long amount) {
      if (amount < 0L) {
         return false;
      }
      if (!this.repository.setBalance(uuid, playerName, amount)) {
         return false;
      }
      this.cache.put(uuid, amount);
      return true;
   }

   public boolean addCredits(UUID uuid, String playerName, long amount) {
      if (amount <= 0L) {
         return false;
      }
      if (!this.repository.atomicAdd(uuid, playerName, amount)) {
         return false;
      }
      this.cache.compute(uuid, (key, current) -> (current == null ? this.repository.loadBalance(uuid) : current) + amount);
      return true;
   }

   public boolean removeCredits(UUID uuid, String playerName, long amount) {
      if (amount <= 0L) {
         return false;
      }
      long current = this.getBalance(uuid);
      if (current < amount) {
         return false;
      }
      return this.setBalance(uuid, playerName, current - amount);
   }

   public boolean transfer(UUID from, String fromName, UUID to, String toName, long amount) {
      if (amount <= 0L || from.equals(to)) {
         return false;
      }
      if (this.getBalance(from) < amount) {
         return false;
      }
      if (!this.repository.atomicTransfer(from, to, fromName, toName, amount)) {
         return false;
      }
      this.cache.compute(from, (key, current) -> (current == null ? this.repository.loadBalance(from) : current) - amount);
      this.cache.compute(to, (key, current) -> (current == null ? this.repository.loadBalance(to) : current) + amount);
      return true;
   }

   public boolean withdrawIfEnough(UUID uuid, String playerName, long amount) {
      return this.removeCredits(uuid, playerName, amount);
   }
}
