package gg.drak.opendonut.community;

import java.util.Locale;

public enum CommunityGoalType {
   MINING("block", "blocks"),
   KILLING("entity", "entities"),
   BOTH("target", "targets");

   private final String targetKey;
   private final String targetLabel;

   CommunityGoalType(String targetKey, String targetLabel) {
      this.targetKey = targetKey;
      this.targetLabel = targetLabel;
   }

   public String targetKey() {
      return this.targetKey;
   }

   public String targetLabel() {
      return this.targetLabel;
   }

   public boolean supports(CommunityGoalType activity) {
      return activity == MINING
         ? this == MINING || this == BOTH
         : activity == KILLING && (this == KILLING || this == BOTH);
   }

   public static CommunityGoalType parseSetupCategory(String raw) {
      if (raw == null || raw.isBlank()) {
         return null;
      }
      return switch (raw.trim().toLowerCase(Locale.ROOT)) {
         case "mining", "block", "blocks" -> MINING;
         case "killing", "kill", "entity", "entities" -> KILLING;
         default -> null;
      };
   }

   public static CommunityGoalType parse(String raw) {
      if (raw == null || raw.isBlank()) {
         return null;
      }
      try {
         return valueOf(raw.trim().toUpperCase(Locale.ROOT));
      } catch (IllegalArgumentException ignored) {
         return null;
      }
   }
}
