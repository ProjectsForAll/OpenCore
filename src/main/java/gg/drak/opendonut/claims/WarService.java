package gg.drak.opendonut.claims;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.LegacyColors;

public final class WarService {
   private static WarService instance;

   private final ClaimsRepository repository;
   private final ConcurrentHashMap<Integer, ClaimsRepository.WarRecord> warCache = new ConcurrentHashMap<>();

   public WarService(ClaimsRepository repository) {
      this.repository = repository;
      this.reload();
      instance = this;
   }

   public static WarService getInstance() {
      return instance;
   }

   public void reload() {
      this.warCache.clear();
      for (ClaimsRepository.WarRecord war : this.repository.loadWars(false)) {
         this.warCache.put(war.id(), war);
      }
   }

   public Optional<ClaimsRepository.WarRecord> declareWar(String attacker, String defender) {
      if (attacker.equalsIgnoreCase(defender)) {
         return Optional.empty();
      }
      for (ClaimsRepository.WarRecord war : this.warCache.values()) {
         if (war.active()
            && ((war.attacker().equalsIgnoreCase(attacker) && war.defender().equalsIgnoreCase(defender))
               || (war.attacker().equalsIgnoreCase(defender) && war.defender().equalsIgnoreCase(attacker)))) {
            return Optional.empty();
         }
      }

      long startedAt = System.currentTimeMillis();
      int id = this.repository.insertWar(attacker, defender, startedAt);
      if (id < 0) {
         return Optional.empty();
      }
      ClaimsRepository.WarRecord record = new ClaimsRepository.WarRecord(id, attacker, defender, true, startedAt);
      this.warCache.put(id, record);
      String message = LegacyColors.color(
         "#FF5555WAR DECLARED: #FFFFFF" + attacker + " #FF5555vs #FFFFFF" + defender + " #AAAAAA(id " + id + ")"
      );
      for (Player online : Bukkit.getOnlinePlayers()) {
         online.sendMessage(message);
      }
      return Optional.of(record);
   }

   public boolean denyWar(int warId) {
      Optional<ClaimsRepository.WarRecord> war = this.findWar(warId);
      if (war.isEmpty() || !war.get().active()) {
         return false;
      }
      this.repository.setWarActive(warId, false);
      ClaimsRepository.WarRecord updated = new ClaimsRepository.WarRecord(
         war.get().id(),
         war.get().attacker(),
         war.get().defender(),
         false,
         war.get().startedAt()
      );
      this.warCache.put(warId, updated);
      String message = LegacyColors.color("#00FC88War #" + warId + " was denied/ended.");
      for (Player online : Bukkit.getOnlinePlayers()) {
         online.sendMessage(message);
      }
      return true;
   }

   public List<ClaimsRepository.WarRecord> listWars(boolean activeOnly) {
      return this.warCache.values().stream()
         .filter(war -> !activeOnly || war.active())
         .sorted((a, b) -> Long.compare(b.startedAt(), a.startedAt()))
         .toList();
   }

   public Optional<ClaimsRepository.WarRecord> findWar(int id) {
      return Optional.ofNullable(this.warCache.get(id)).or(() -> this.repository.findWar(id));
   }

   public void announceToOnline(String message) {
      for (Player player : Bukkit.getOnlinePlayers()) {
         player.sendMessage(LegacyColors.color(message));
      }
   }
}
