package gg.drak.opendonut.api;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import gg.drak.opendonut.api.team.ITeamManager;

/**
 * Public API surface for other plugins that integrate with OpenDonut.
 * Register via {@link #register(ITeamManager)} during plugin startup.
 */
public final class OpenDonutAPI {
   private static OpenDonutAPI instance;
   private final ITeamManager teamManager;

   private OpenDonutAPI(@NotNull ITeamManager teamManager) {
      this.teamManager = teamManager;
   }

   @Nullable
   public static OpenDonutAPI get() {
      return instance;
   }

   @NotNull
   public ITeamManager getTeamManager() {
      return this.teamManager;
   }

   @NotNull
   public static OpenDonutAPI register(@NotNull ITeamManager teamManager) {
      instance = new OpenDonutAPI(teamManager);
      return instance;
   }

   public static void unregister() {
      instance = null;
   }
}
