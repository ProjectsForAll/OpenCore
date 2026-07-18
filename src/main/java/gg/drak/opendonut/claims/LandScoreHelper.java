package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.OpenDonutAPI;
import gg.drak.opendonut.api.team.ITeam;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.UUID;

final class LandScoreHelper {
   private LandScoreHelper() {
   }

   static long calculateLandScore(ITeam team) {
      if (team == null) {
         return 0L;
      }

      long score = 0L;
      Set<UUID> members = team.getMembers();
      score += members.size() * 10L;

      for (UUID member : members) {
         score += getProgressionStars(member) * 100L;
         score += getCollectionTotal(member);
      }
      return score;
   }

   private static int getProgressionStars(UUID uuid) {
      try {
         Class<?> serviceClass = Class.forName("gg.drak.opendonut.progression.ProgressionService");
         Method getInstance = serviceClass.getMethod("getInstance");
         Object service = getInstance.invoke(null);
         if (service == null) {
            return 0;
         }
         Method getStars = serviceClass.getMethod("getStars", UUID.class);
         Object result = getStars.invoke(service, uuid);
         if (result instanceof Number number) {
            return number.intValue();
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return 0;
   }

   private static long getCollectionTotal(UUID uuid) {
      try {
         Class<?> serviceClass = Class.forName("gg.drak.opendonut.collections.CollectionsService");
         Method getInstance = serviceClass.getMethod("getInstance");
         Object service = getInstance.invoke(null);
         if (service == null) {
            return 0L;
         }
         Method getTotal = serviceClass.getMethod("getTotalCollected", UUID.class);
         Object result = getTotal.invoke(service, uuid);
         if (result instanceof Number number) {
            return number.longValue();
         }
      } catch (ReflectiveOperationException ignored) {
      }
      return 0L;
   }

   static ITeam resolveTeam(UUID playerUuid) {
      OpenDonutAPI api = OpenDonutAPI.get();
      if (api == null) {
         return null;
      }
      return api.getTeamManager().getTeamByPlayer(playerUuid);
   }
}
