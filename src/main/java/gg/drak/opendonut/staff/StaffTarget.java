package gg.drak.opendonut.staff;

import java.util.Optional;
import java.util.UUID;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public record StaffTarget(OfflinePlayer offline, Player online) {
   public UUID uuid() {
      return offline.getUniqueId();
   }

   public String name() {
      String name = offline.getName();
      if (name != null && !name.isBlank()) {
         return name;
      }
      if (online != null && online.getName() != null) {
         return online.getName();
      }
      return uuid().toString();
   }

   public boolean isOnline() {
      return online != null && online.isOnline();
   }

   public Optional<Player> player() {
      if (online != null && online.isOnline()) {
         return Optional.of(online);
      }
      return Optional.empty();
   }
}
