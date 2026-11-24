package gg.drak.opendonut.homes;

import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.homes.CmiHomes.CmiHome;
import gg.drak.opendonut.homes.CmiHomes.CmiPlayer;
import host.plas.bou.commands.CommandContext;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
 * OpenDonut homes, skipping names a player already uses. See {@link CmiHomes}.
 */
final class CmiHomesCommand extends OdCommand {
    CmiHomesCommand() {
        super("cmihomes", "homes");
    }

    @Override
    protected void execute(CommandContext ctx) {
        File file = CmiHomes.databaseFile();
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
        plugin.getDatabase().supply(() -> CmiHomes.read(file, targetId, targetName)).thenAccept(found -> {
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
        plugin.getDatabase().supply(() -> CmiHomes.importHomes(file, all ? null : uuid, all ? null : who))
                .thenAccept(result -> msg(sender, "homes.cmi-imported", "players", result.players(), "homes", result.homes()));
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
            super(player, Lang.text("menus.homes.cmi-title", "player", cmi.name()), 6);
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
            if (cmi.homes().isEmpty()) {
                set(22, Items.of(Material.BARRIER).name(Lang.text("menus.homes.cmi-none")).build());
            }
        }

        @Override
        protected ItemStack render(CmiHome home) {
            boolean bed = home.name().equalsIgnoreCase("bed") || home.name().equalsIgnoreCase("b");
            return Items.of(bed ? Material.RED_BED : Material.LIGHT_BLUE_BED)
                    .name(Lang.either(bed, "menus.homes.cmi-bed-name", "menus.homes.cmi-name", "home", home.name()))
                    .lore(Lang.lines("menus.homes.other-lore", "location", home.location().describe()))
                    .build();
        }

        @Override
        protected void onClick(CmiHome home, InventoryClickEvent event) {
            if (home.location().toLocation() == null) {
                msg(getPlayer(), "homes.world-not-loaded");
                return;
            }
            getPlayer().closeInventory();
            plugin.getTeleports().teleport(getPlayer(), home.location()::toLocation, "teleport.teleported-home",
                    "home", home.name().toLowerCase(Locale.ROOT));
        }
    }
}
