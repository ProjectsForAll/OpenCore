package gg.drak.opendonut.api;

import gg.drak.opendonut.api.team.ITeamManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Entry point for plugins that integrate with OpenDonut. Present only while OpenDonut
 * is enabled, so always null-check {@link #get()}.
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
        return teamManager;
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
