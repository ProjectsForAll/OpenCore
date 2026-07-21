package gg.drak.opendonut.stream;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class StreamerService {
   private static StreamerService instance;

   private final StreamerRepository repository;
   private final ConcurrentHashMap<UUID, String> streamers = new ConcurrentHashMap<>();

   public StreamerService(StreamerRepository repository) {
      this.repository = repository;
      this.streamers.putAll(repository.loadAll());
      instance = this;
   }

   public static StreamerService getInstance() {
      return instance;
   }

   public boolean isStreamer(UUID uuid) {
      return uuid != null && this.streamers.containsKey(uuid);
   }

   public String getName(UUID uuid) {
      return uuid == null ? null : this.streamers.get(uuid);
   }

   public List<Map.Entry<UUID, String>> list() {
      ArrayList<Map.Entry<UUID, String>> entries = new ArrayList<>(this.streamers.entrySet());
      entries.sort(Comparator.comparing(entry -> entry.getValue() == null ? "" : entry.getValue().toLowerCase(Locale.ROOT)));
      return entries;
   }

   public List<String> names(String prefix) {
      String needle = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      ArrayList<String> names = new ArrayList<>();
      for (String name : this.streamers.values()) {
         if (name != null && name.toLowerCase(Locale.ROOT).startsWith(needle)) {
            names.add(name);
         }
      }
      names.sort(String.CASE_INSENSITIVE_ORDER);
      return names;
   }

   public boolean add(UUID uuid, String playerName) {
      if (uuid == null || playerName == null || playerName.isBlank()) {
         return false;
      }
      if (!this.repository.add(uuid, playerName)) {
         return false;
      }
      this.streamers.put(uuid, playerName);
      return true;
   }

   public boolean remove(UUID uuid) {
      if (uuid == null || !this.streamers.containsKey(uuid)) {
         return false;
      }
      this.repository.remove(uuid);
      this.streamers.remove(uuid);
      return true;
   }

   public int size() {
      return this.streamers.size();
   }
}
