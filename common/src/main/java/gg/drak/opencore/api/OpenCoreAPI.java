package gg.drak.opencore.api;

import gg.drak.opencore.api.team.ITeamManager;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Entry point for plugins that integrate with OpenCore. Present only while OpenCore
 * is enabled, so always null-check {@link #get()}.
 */
public final class OpenCoreAPI {
    private static OpenCoreAPI instance;
    @Getter @NotNull
    private final ITeamManager teamManager;

    private OpenCoreAPI(@NotNull ITeamManager teamManager) {
        this.teamManager = teamManager;
    }

    @Nullable
    public static OpenCoreAPI get() {
        return instance;
    }

    @NotNull
    public static OpenCoreAPI register(@NotNull ITeamManager teamManager) {
        instance = new OpenCoreAPI(teamManager);
        return instance;
    }

    public static void unregister() {
        instance = null;
    }
}
