package gg.drak.opendonut.progression;

import gg.drak.opendonut.stats.StatsContainer;
import java.util.Map;
import java.util.UUID;

/** Compatibility view over the player's single {@link StatsContainer}. */
public final class ProgressionPlayerData {
   private final StatsContainer stats;

   public ProgressionPlayerData(StatsContainer stats) {
      this.stats = stats;
   }

   public ProgressionPlayerData(UUID uuid, String name) {
      this.stats = new StatsContainer(uuid, name);
   }

   public StatsContainer stats() {
      return this.stats;
   }

   public UUID getUuid() {
      return this.stats.getUuid();
   }

   public String getName() {
      return this.stats.getName();
   }

   public void setName(String name) {
      this.stats.setName(name);
   }

   public Map<ProgressionStatType, Double> getStats() {
      return this.stats.progressionSnapshot();
   }

   public Map<SkillType, Double> getSkillXp() {
      return this.stats.skillSnapshot();
   }

   public double getStat(ProgressionStatType type) {
      return this.stats.getProgression(type);
   }

   public double getSkillXp(SkillType skill) {
      return this.stats.getSkillXp(skill);
   }

   public void addStat(ProgressionStatType type, double amount) {
      this.stats.addProgression(type, amount);
   }

   public void setStat(ProgressionStatType type, double value) {
      this.stats.setProgression(type, value);
   }

   public void addSkillXp(SkillType skill, double amount) {
      this.stats.addSkillXp(skill, amount);
   }

   public long getLastStarLevel() {
      return this.stats.getLastStarLevel();
   }

   public void setLastStarLevel(long lastStarLevel) {
      this.stats.setLastStarLevel(lastStarLevel);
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

   public boolean isDirty() {
      return this.stats.isDirty();
   }

   public void markClean() {
      this.stats.markClean();
   }

   public void markDirty() {
      this.stats.markDirty();
   }
}
