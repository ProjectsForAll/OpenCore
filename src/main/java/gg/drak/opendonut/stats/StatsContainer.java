package gg.drak.opendonut.stats;

import gg.drak.opendonut.progression.ProgressionStatType;
import gg.drak.opendonut.progression.SkillType;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Master copy of every collection and progression value for one player (online or offline).
 * Identified by Minecraft UUID; {@link StatsRegistry} keeps exactly one instance per player.
 */
public final class StatsContainer {
   private final UUID uuid;
   private volatile String name;
   private final EnumMap<ProgressionStatType, Double> progression = new EnumMap<>(ProgressionStatType.class);
   private final EnumMap<SkillType, Double> skills = new EnumMap<>(SkillType.class);
   private final ConcurrentHashMap<String, Long> collections = new ConcurrentHashMap<>();
   private final Set<String> claims = ConcurrentHashMap.newKeySet();
   private final Object lock = new Object();
   private volatile boolean dirty;
   private volatile boolean hydrated;
   private volatile boolean claimsLoaded;
   private volatile long lastVanillaRefreshMs;
   /** Last derived star level persisted for notification de-duplication. */
   private volatile long lastStarLevel = -1L;

   public StatsContainer(UUID uuid, String name) {
      this.uuid = uuid;
      this.name = name == null ? "" : name;
      for (ProgressionStatType type : ProgressionStatType.values()) {
         this.progression.put(type, 0.0D);
      }
      for (SkillType skill : SkillType.values()) {
         this.skills.put(skill, 0.0D);
      }
   }

   public UUID getUuid() {
      return this.uuid;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      if (name == null || name.isBlank()) {
         return;
      }
      if (!name.equals(this.name)) {
         this.name = name;
         this.dirty = true;
      }
   }

   public boolean isHydrated() {
      return this.hydrated;
   }

   public void setHydrated(boolean hydrated) {
      this.hydrated = hydrated;
   }

   public boolean isClaimsLoaded() {
      return this.claimsLoaded;
   }

   public boolean isDirty() {
      return this.dirty;
   }

   public void markDirty() {
      this.dirty = true;
   }

   public void markClean() {
      this.dirty = false;
   }

   public long getLastVanillaRefreshMs() {
      return this.lastVanillaRefreshMs;
   }

   public void markVanillaRefreshed() {
      this.lastVanillaRefreshMs = System.currentTimeMillis();
   }

   public long getLastStarLevel() {
      return this.lastStarLevel;
   }

   public void setLastStarLevel(long lastStarLevel) {
      long safe = Math.max(-1L, lastStarLevel);
      if (this.lastStarLevel != safe) {
         this.lastStarLevel = safe;
         this.dirty = true;
      }
   }

   /** @deprecated use {@link #getLastStarLevel()}. */
   @Deprecated
   public long getLastNotifiedStars() {
      return this.getLastStarLevel();
   }

   /** @deprecated use {@link #setLastStarLevel(long)}. */
   @Deprecated
   public void setLastNotifiedStars(long lastNotifiedStars) {
      this.setLastStarLevel(lastNotifiedStars);
   }

   public double getProgression(ProgressionStatType type) {
      if (type == null) {
         return 0.0D;
      }
      synchronized (this.lock) {
         return this.progression.getOrDefault(type, 0.0D);
      }
   }

   public void setProgression(ProgressionStatType type, double value) {
      if (type == null) {
         return;
      }
      double safe = finiteNonNegative(value);
      synchronized (this.lock) {
         Double previous = this.progression.put(type, safe);
         if (previous == null || Double.compare(previous, safe) != 0) {
            this.dirty = true;
         }
      }
   }

   public void addProgression(ProgressionStatType type, double amount) {
      if (type == null || amount == 0.0D || !Double.isFinite(amount)) {
         return;
      }
      synchronized (this.lock) {
         double current = this.progression.getOrDefault(type, 0.0D);
         double updated = current + amount;
         if (!Double.isFinite(updated)) {
            updated = amount > 0.0D ? Double.MAX_VALUE : 0.0D;
         } else {
            updated = Math.max(0.0D, updated);
         }
         this.progression.put(type, updated);
         this.dirty = true;
      }
   }

   public void applyProgression(Map<ProgressionStatType, Double> values, boolean skipAlwaysTracked) {
      this.applyProgression(values, skipAlwaysTracked, true);
   }

   /** Apply read-through values without making them eligible for persistence. */
   public void applyProgressionReadThrough(Map<ProgressionStatType, Double> values, boolean skipAlwaysTracked) {
      this.applyProgression(values, skipAlwaysTracked, false);
   }

   private void applyProgression(
      Map<ProgressionStatType, Double> values, boolean skipAlwaysTracked, boolean markDirty
   ) {
      if (values == null || values.isEmpty()) {
         return;
      }
      synchronized (this.lock) {
         for (Map.Entry<ProgressionStatType, Double> entry : values.entrySet()) {
            ProgressionStatType type = entry.getKey();
            if (type == null || (skipAlwaysTracked && type.isAlwaysTracked())) {
               continue;
            }
            double safe = finiteNonNegative(entry.getValue() == null ? 0.0D : entry.getValue());
            Double previous = this.progression.put(type, safe);
            if (markDirty && (previous == null || Double.compare(previous, safe) != 0)) {
               this.dirty = true;
            }
         }
      }
   }

   public Map<ProgressionStatType, Double> progressionSnapshot() {
      synchronized (this.lock) {
         return new EnumMap<>(this.progression);
      }
   }

   public double totalWeightedXp() {
      synchronized (this.lock) {
         double total = 0.0D;
         for (ProgressionStatType type : ProgressionStatType.values()) {
            total += this.progression.getOrDefault(type, 0.0D) * type.getWeight();
         }
         return total;
      }
   }

   public double getSkillXp(SkillType skill) {
      if (skill == null) {
         return 0.0D;
      }
      synchronized (this.lock) {
         return this.skills.getOrDefault(skill, 0.0D);
      }
   }

   public void setSkillXp(SkillType skill, double value) {
      if (skill == null) {
         return;
      }
      double safe = finiteNonNegative(value);
      synchronized (this.lock) {
         Double previous = this.skills.put(skill, safe);
         if (previous == null || Double.compare(previous, safe) != 0) {
            this.dirty = true;
         }
      }
   }

   public void addSkillXp(SkillType skill, double amount) {
      if (skill == null || amount == 0.0D || !Double.isFinite(amount)) {
         return;
      }
      synchronized (this.lock) {
         double current = this.skills.getOrDefault(skill, 0.0D);
         double updated = current + amount;
         if (!Double.isFinite(updated)) {
            updated = amount > 0.0D ? Double.MAX_VALUE : 0.0D;
         } else {
            updated = Math.max(0.0D, updated);
         }
         this.skills.put(skill, updated);
         this.dirty = true;
      }
   }

   public void applySkills(Map<SkillType, Double> values) {
      if (values == null || values.isEmpty()) {
         return;
      }
      synchronized (this.lock) {
         for (Map.Entry<SkillType, Double> entry : values.entrySet()) {
            if (entry.getKey() == null) {
               continue;
            }
            this.skills.put(entry.getKey(), finiteNonNegative(entry.getValue() == null ? 0.0D : entry.getValue()));
         }
      }
   }

   public Map<SkillType, Double> skillSnapshot() {
      synchronized (this.lock) {
         return new EnumMap<>(this.skills);
      }
   }

   public long getCollection(String collectionId) {
      if (collectionId == null) {
         return 0L;
      }
      return this.collections.getOrDefault(collectionId, 0L);
   }

   public void setCollection(String collectionId, long amount) {
      if (collectionId == null) {
         return;
      }
      long safe = Math.max(0L, amount);
      Long previous = this.collections.put(collectionId, safe);
      if (previous == null || previous != safe) {
         this.dirty = true;
      }
   }

   public long addCollection(String collectionId, long delta) {
      if (collectionId == null || delta == 0L) {
         return this.getCollection(collectionId);
      }
      long updated = this.collections.merge(collectionId, delta, Long::sum);
      if (updated < 0L) {
         this.collections.put(collectionId, 0L);
         updated = 0L;
      }
      this.dirty = true;
      return updated;
   }

   public void applyCollections(Map<String, Long> values) {
      this.applyCollections(values, true);
   }

   /** Apply read-through values without making them eligible for persistence. */
   public void applyCollectionsReadThrough(Map<String, Long> values) {
      this.applyCollections(values, false);
   }

   private void applyCollections(Map<String, Long> values, boolean markDirty) {
      if (values == null || values.isEmpty()) {
         return;
      }
      for (Map.Entry<String, Long> entry : values.entrySet()) {
         if (entry.getKey() == null) {
            continue;
         }
         long safe = Math.max(0L, entry.getValue() == null ? 0L : entry.getValue());
         Long previous = this.collections.put(entry.getKey(), safe);
         if (markDirty && (previous == null || previous != safe)) {
            this.dirty = true;
         }
      }
   }

   public Map<String, Long> collectionSnapshot() {
      return new HashMap<>(this.collections);
   }

   public long totalCollected() {
      long total = 0L;
      for (long amount : this.collections.values()) {
         total += amount;
      }
      return total;
   }

   public long totalCollected(Iterable<String> collectionIds) {
      if (collectionIds == null) {
         return 0L;
      }
      long total = 0L;
      for (String id : collectionIds) {
         total += this.getCollection(id);
      }
      return total;
   }

   public boolean isClaimed(String claimKey) {
      return claimKey != null && this.claims.contains(claimKey);
   }

   public void addClaim(String claimKey) {
      if (claimKey != null) {
         this.claims.add(claimKey);
      }
   }

   public void setClaims(Set<String> loaded) {
      this.claims.clear();
      if (loaded != null) {
         this.claims.addAll(loaded);
      }
      this.claimsLoaded = true;
   }

   public Set<String> claimsSnapshot() {
      return Collections.unmodifiableSet(new HashSet<>(this.claims));
   }

   private static double finiteNonNegative(double value) {
      return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
   }
}
