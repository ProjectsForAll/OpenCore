package gg.drak.opendonut.display;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;

public final class NickManager {
   private static NickManager instance;

   private final NickRepository repository;
   private final Map<UUID, String> nicknames = new ConcurrentHashMap<>();

   public NickManager(NickRepository repository) {
      this.repository = repository;
      instance = this;
   }

   public static NickManager getInstance() {
      return instance;
   }

   public void loadPlayer(UUID uuid) {
      String nickname = this.repository.loadNickname(uuid);
      if (nickname == null || nickname.isBlank()) {
         this.nicknames.remove(uuid);
      } else {
         this.nicknames.put(uuid, nickname);
      }
   }

   public void unloadPlayer(UUID uuid) {
      this.nicknames.remove(uuid);
   }

   public String getNickname(UUID uuid) {
      return this.nicknames.get(uuid);
   }

   public String getNicknameOrName(Player player) {
      String nickname = this.getNickname(player.getUniqueId());
      return nickname == null || nickname.isBlank() ? player.getName() : nickname;
   }

   public boolean setNickname(Player target, String nickname) {
      return setNickname(target.getUniqueId(), nickname, target);
   }

   public boolean setNickname(UUID uuid, String nickname, Player onlineTarget) {
      String sanitized = sanitize(nickname);
      if (sanitized.isEmpty()) {
         return clearNickname(uuid, onlineTarget);
      }

      if (!this.repository.saveNickname(uuid, sanitized)) {
         return false;
      }

      this.nicknames.put(uuid, sanitized);
      if (onlineTarget != null && onlineTarget.isOnline()) {
         this.applyNickname(onlineTarget, sanitized);
      }
      return true;
   }

   public boolean clearNickname(Player target) {
      return clearNickname(target.getUniqueId(), target);
   }

   public boolean clearNickname(UUID uuid, Player onlineTarget) {
      this.repository.deleteNickname(uuid);
      this.nicknames.remove(uuid);
      if (onlineTarget != null && onlineTarget.isOnline()) {
         this.resetDisplayName(onlineTarget);
      }
      return true;
   }

   public void applyLoadedNickname(Player player) {
      String nickname = this.getNickname(player.getUniqueId());
      if (nickname == null || nickname.isBlank()) {
         this.resetDisplayName(player);
         return;
      }
      this.applyNickname(player, nickname);
   }

   private void applyNickname(Player player, String nickname) {
      String colored = LegacyColors.color(nickname);
      player.displayName(LegacyComponentSerializer.legacySection().deserialize(colored));
      player.playerListName(LegacyComponentSerializer.legacySection().deserialize(colored));
   }

   private void resetDisplayName(Player player) {
      player.displayName(LegacyComponentSerializer.legacySection().deserialize(player.getName()));
      player.playerListName(LegacyComponentSerializer.legacySection().deserialize(player.getName()));
   }

   public static String sanitize(String nickname) {
      if (nickname == null) {
         return "";
      }
      String trimmed = nickname.trim().replace('\n', ' ').replace('\r', ' ');
      if (trimmed.length() > 48) {
         trimmed = trimmed.substring(0, 48);
      }
      return trimmed;
   }

   public void applyAllOnline() {
      for (Player online : Bukkit.getOnlinePlayers()) {
         this.loadPlayer(online.getUniqueId());
         this.applyLoadedNickname(online);
      }
   }
}
