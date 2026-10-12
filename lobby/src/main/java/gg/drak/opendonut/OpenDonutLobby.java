package gg.drak.opendonut;

/**
 * OpenDonut's lobby edition: the shared core without the survival systems. It keeps chat,
 * display names and nicknames, the main spawn, warps, TPA, double jump, staff and moderation
 * tools, the information menus ({@code /guide}, {@code /store}, {@code /discord}), stats and
 * leaderboards. With {@code stats.database} pointed at the survival servers' shared stats
 * database and {@code record} off, {@code /stats} and the leaderboards show their figures.
 */
public final class OpenDonutLobby extends OpenDonut {
    @Override
    public boolean survival() {
        return false;
    }

    @Override
    protected void addEditionModules() {
    }
}
