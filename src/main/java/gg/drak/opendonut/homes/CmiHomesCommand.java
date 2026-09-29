package gg.drak.opendonut.homes;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import java.io.File;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /cmihomes (player)} shows homes from a legacy CMI SQLite database
 * ({@code cmi-homes.database-path}); {@code /cmihomes import <player|all>} copies them into
 * OpenDonut homes, skipping names a player already uses.
 */
final class CmiHomesCommand extends OdCommand {
    private final HomesModule homes;

    CmiHomesCommand(DonutSMPCore plugin, HomesModule homes) {
        super(plugin, "cmihomes", "homes");
        this.homes = homes;
    }

    record CmiHome(String name, StoredLocation location) {
    }

    record CmiPlayer(UUID uuid, String name, List<CmiHome> homes) {
    }

    @Override
    protected void execute(CommandContext ctx) {
        File file = new File(plugin.getServer().getWorldContainer(),
                plugin.conf().string("cmi-homes.database-path", "plugins/CMI/cmi.sqlite.db"));
        if (!file.isFile()) {
            msg(ctx, "homes.cmi-unavailable", "path", file.getPath());
            return;
        }
        if (arg(ctx, 0).equalsIgnoreCase("import")) {
            runImport(ctx, file, arg(ctx, 1));
            return;
        }
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        String targetName = argCount(ctx) >= 1 ? arg(ctx, 0) : player.getName();
        UUID targetId = argCount(ctx) >= 1
                ? gg.drak.opendonut.util.Players.known(targetName).map(OfflinePlayer::getUniqueId).orElse(null)
                : player.getUniqueId();
        plugin.database().supply(() -> read(file, targetId, targetName)).thenAccept(found -> {
            if (found.isEmpty()) {
                msg(player, "homes.cmi-none", "player", targetName);
                return;
            }
            new Viewer(player, found.get(0)).open();
        });
    }

    private void runImport(CommandContext ctx, File file, String who) {
        CommandSender sender = ctx.getCommandSender();
        if (who.isBlank()) {
            msg(sender, "homes.cmi-usage");
            return;
        }
        boolean all = who.equalsIgnoreCase("all");
        UUID uuid = all ? null : gg.drak.opendonut.util.Players.known(who).map(OfflinePlayer::getUniqueId).orElse(null);
        plugin.database().supply(() -> {
            List<CmiPlayer> players = read(file, all ? null : uuid, all ? null : who);
            int count = 0;
            for (CmiPlayer cmi : players) {
                if (cmi.uuid() == null) {
                    continue;
                }
                for (CmiHome home : cmi.homes()) {
                    homes.importHome(cmi.uuid(), home.name(), home.location());
                    count++;
                }
            }
            return new int[]{players.size(), count};
        }).thenAccept(result -> msg(sender, "homes.cmi-imported", "players", result[0], "homes", result[1]));
    }

    /**
     * Reads CMI users. With {@code uuid} and {@code name} both null, every user is read.
     * Runs on the database thread.
     */
    private List<CmiPlayer> read(File file, UUID uuid, String name) throws SQLException {
        List<CmiPlayer> out = new ArrayList<>();
        try (Connection connection = open(file)) {
            String table = table(connection);
            if (table == null) {
                return out;
            }
            String where = uuid != null ? " WHERE player_uuid = ? OR player_uuid = ?"
                    : name != null ? " WHERE LOWER(username) = LOWER(?)" : "";
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT player_uuid, username, Homes FROM " + table + where)) {
                if (uuid != null) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, uuid.toString().replace("-", ""));
                } else if (name != null) {
                    statement.setString(1, name);
                }
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        out.add(new CmiPlayer(parseUuid(rows.getString(1)), rows.getString(2), parseHomes(rows.getString(3))));
                    }
                }
            }
        }
        return out;
    }

    private static Connection open(File file) throws SQLException {
        try {
            Driver driver = (Driver) Class.forName("org.sqlite.JDBC").getDeclaredConstructor().newInstance();
            return driver.connect("jdbc:sqlite:" + file.getAbsolutePath(), new Properties());
        } catch (ReflectiveOperationException exception) {
            throw new SQLException("The SQLite driver is not available", exception);
        }
    }

    private static String table(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('CMI_users', 'users')");
             ResultSet rows = statement.executeQuery()) {
            String found = null;
            while (rows.next()) {
                found = rows.getString(1);
                if ("CMI_users".equalsIgnoreCase(found)) {
                    return found;
                }
            }
            return found;
        }
    }

    private static UUID parseUuid(String text) {
        if (text == null) {
            return null;
        }
        String value = text.trim();
        if (value.length() == 32) {
            value = value.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5");
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /**
     * CMI stores homes either as JSON ({@code {"name":["world:x:y:z:pitch:yaw", ...]}}) or
     * in the older {@code name%%world:x:y:z:pitch:yaw;...} form.
     */
    static List<CmiHome> parseHomes(String raw) {
        List<CmiHome> homes = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return homes;
        }
        String text = raw.trim();
        if (text.startsWith("{")) {
            int index = 0;
            while ((index = text.indexOf('"', index)) >= 0) {
                int nameEnd = text.indexOf('"', index + 1);
                int arrayStart = nameEnd < 0 ? -1 : text.indexOf('[', nameEnd);
                int arrayEnd = arrayStart < 0 ? -1 : text.indexOf(']', arrayStart);
                if (arrayEnd < 0) {
                    break;
                }
                String name = text.substring(index + 1, nameEnd);
                String body = text.substring(arrayStart + 1, arrayEnd);
                int q1 = body.indexOf('"');
                int q2 = q1 < 0 ? -1 : body.indexOf('"', q1 + 1);
                if (q2 > q1) {
                    StoredLocation location = parseLocation(body.substring(q1 + 1, q2));
                    if (location != null) {
                        homes.add(new CmiHome(name, location));
                    }
                }
                index = arrayEnd + 1;
            }
            return homes;
        }
        for (String entry : text.split(";")) {
            int separator = entry.indexOf("%%");
            if (separator > 0) {
                StoredLocation location = parseLocation(entry.substring(separator + 2));
                if (location != null) {
                    homes.add(new CmiHome(entry.substring(0, separator), location));
                }
            }
        }
        return homes;
    }

    private static StoredLocation parseLocation(String text) {
        String[] parts = text.split(":");
        if (parts.length < 4) {
            return null;
        }
        try {
            float pitch = parts.length > 4 ? Float.parseFloat(parts[4]) : 0F;
            float yaw = parts.length > 5 ? Float.parseFloat(parts[5]) : 0F;
            return new StoredLocation(parts[0], Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                    Double.parseDouble(parts[3]), yaw, pitch);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("import"));
            options.addAll(onlineNames(""));
            return filter(options, arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("import")) {
            List<String> options = new ArrayList<>(List.of("all"));
            options.addAll(onlineNames(""));
            return filter(options, arg(ctx, 1));
        }
        return List.of();
    }

    private final class Viewer extends PagedMenu<CmiHome> {
        private final CmiPlayer cmi;

        Viewer(Player player, CmiPlayer cmi) {
            super(player, "#37A2FFᴄᴍɪ ʜᴏᴍᴇѕ: #FFFFFF" + cmi.name(), 6);
            this.cmi = cmi;
        }

        @Override
        protected List<CmiHome> entries() {
            return cmi.homes();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            border(Items.blackPane());
            if (cmi.homes().isEmpty()) {
                set(22, Items.of(Material.BARRIER).name("#FF5555No CMI homes").build());
            }
        }

        @Override
        protected ItemStack render(CmiHome home) {
            boolean bed = home.name().equalsIgnoreCase("bed") || home.name().equalsIgnoreCase("b");
            return Items.of(bed ? Material.RED_BED : Material.LIGHT_BLUE_BED)
                    .name(bed ? "#FF5555Bed Home" : "#37A2FF" + home.name())
                    .lore("#AAAAAA" + home.location().describe(), "", "#00FC88Click to teleport")
                    .build();
        }

        @Override
        protected void onClick(CmiHome home, InventoryClickEvent event) {
            if (home.location().toLocation() == null) {
                msg(getPlayer(), "homes.world-not-loaded");
                return;
            }
            getPlayer().closeInventory();
            plugin.teleports().teleport(getPlayer(), home.location()::toLocation, "teleport.teleported-home",
                    "home", home.name().toLowerCase(Locale.ROOT));
        }
    }
}
