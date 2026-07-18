package gg.drak.opendonut.progression;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

public final class ProgressionPlayerData {
   private final UUID uuid;
   private String name;
   private long stars;
   private double countedExperience;
   private final EnumMap<ProgressionStatType, Double> stats;
   private final EnumMap<SkillType, Double> skillXp;
   private volatile boolean dirty;

   public ProgressionPlayerData(UUID uuid, String name) {
      this.uuid = uuid;
      this.name = name == null ? "" : name;
      this.stats = new EnumMap<>(ProgressionStatType.class);
      this.skillXp = new EnumMap<>(SkillType.class);
      for (ProgressionStatType type : ProgressionStatType.values()) {
         this.stats.put(type, 0.0D);
      }
      for (SkillType skill : SkillType.values()) {
         this.skillXp.put(skill, 0.0D);
      }
   }

   public UUID getUuid() {
      return this.uuid;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      if (name != null && !name.equals(this.name)) {
         this.name = name;
         this.dirty = true;
      }
   }

   public long getStars() {
      return this.stars;
   }

   public void setStars(long stars) {
      this.stars = Math.max(0L, stars);
      this.dirty = true;
   }

   public double getCountedExperience() {
      return this.countedExperience;
   }

   public void setCountedExperience(double countedExperience) {
      this.countedExperience = Math.max(0.0D, countedExperience);
      this.dirty = true;
   }

   public Map<ProgressionStatType, Double> getStats() {
      return this.stats;
   }

   public Map<SkillType, Double> getSkillXp() {
      return this.skillXp;
   }

   public double getStat(ProgressionStatType type) {
      return this.stats.getOrDefault(type, 0.0D);
   }

   public double getSkillXp(SkillType skill) {
      return this.skillXp.getOrDefault(skill, 0.0D);
   }

   public void addStat(ProgressionStatType type, double amount) {
      if (amount == 0.0D) {
         return;
      }
      this.stats.merge(type, amount, Double::sum);
      this.dirty = true;
   }

   public void setStat(ProgressionStatType type, double value) {
      this.stats.put(type, Math.max(0.0D, value));
      this.dirty = true;
   }

   public void addSkillXp(SkillType skill, double amount) {
      if (amount == 0.0D) {
         return;
      }
      this.skillXp.merge(skill, amount, Double::sum);
      this.dirty = true;
   }

   public boolean isDirty() {
      return this.dirty;
   }

   public void markClean() {
      this.dirty = false;
   }

   public void markDirty() {
      this.dirty = true;
   }
}
