package gg.drak.opencore.warps;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.YamlFile;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Server warps kept in {@code data/warps.yml}: {@code /warp (name)} for players,
 * {@code /setwarp <name>} and {@code /delwarp <name>} for admins. A warp may name a
 * permission a player needs to use it.
 */
public final class WarpModule implements Module {
    private final OpenCore plugin = OpenCore.getInstance();
    private YamlFile data;

    @Override
    public void enable() {
        data = new YamlFile("data/warps.yml", false);
        new WarpCommand();
        new SetWarpCommand();
        new DelWarpCommand();
    }

    @Override
    public void reload() {
        data.reload();
    }

    @Override
    public void reloadStoredData() {
        reload();
    }

    record Warp(String name, StoredLocation location, Material icon, String permission) {
        boolean allowed(Player player) {
            return permission == null || permission.isBlank() || PermissionHelper.has(player, permission);
        }
    }

    List<Warp> warps() {
        List<Warp> out = new ArrayList<>();
        ConfigurationSection section = data.getYaml().getConfigurationSection("warps");
        if (section == null) {
            return out;
        }
        for (String name : section.getKeys(false)) {
            Warp warp = warp(name);
            if (warp != null) {
                out.add(warp);
            }
        }
        out.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return out;
    }

    Warp warp(String name) {
        ConfigurationSection section = data.getYaml().getConfigurationSection("warps." + name.toLowerCase(Locale.ROOT));
        if (section == null) {
            return null;
        }
        StoredLocation location = StoredLocation.parse(section.getString("location"));
        if (location == null) {
            return null;
        }
        return new Warp(section.getName(), location, Items.material(section.getString("icon"), Material.ENDER_PEARL),
                section.getString("permission"));
    }

    void teleport(Player player, Warp warp) {
        if (!warp.allowed(player)) {
            plugin.getMessages().send(player, "general.no-permission");
            return;
        }
        plugin.getTeleports().teleport(player, warp.location()::toLocation, "teleport.teleported-warp", "name", warp.name());
    }

    private final class WarpCommand extends OcCommand {
        WarpCommand() {
            super("warp", "warps");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            if (argCount(ctx) == 0) {
                if (warps().isEmpty()) {
                    msg(player, "warps.none");
                } else {
                    new WarpMenu(player).open();
                }
                return;
            }
            Warp warp = warp(arg(ctx, 0));
            if (warp == null) {
                msg(player, "warps.unknown", "name", arg(ctx, 0));
                return;
            }
            teleport(player, warp);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) != 1 || !(ctx.getCommandSender() instanceof Player player)) {
                return List.of();
            }
            return filter(warps().stream().filter(w -> w.allowed(player)).map(Warp::name).toList(), arg(ctx, 0));
        }
    }

    private final class SetWarpCommand extends OcCommand {
        SetWarpCommand() {
            super("setwarp");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            String name = arg(ctx, 0).toLowerCase(Locale.ROOT);
            if (!name.matches("[a-z0-9_-]{1,32}")) {
                msg(player, "warps.usage-set");
                return;
            }
            String path = "warps." + name;
            data.getYaml().set(path + ".location", StoredLocation.of(player.getLocation()).serialize());
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (!hand.getType().isAir()) {
                data.getYaml().set(path + ".icon", hand.getType().name());
            }
            if (argCount(ctx) >= 2) {
                data.getYaml().set(path + ".permission", arg(ctx, 1));
            }
            data.save();
            msg(player, "warps.set", "name", name);
        }
    }

    private final class DelWarpCommand extends OcCommand {
        DelWarpCommand() {
            super("delwarp");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Warp warp = warp(arg(ctx, 0));
            if (warp == null) {
                msg(ctx, "warps.unknown", "name", arg(ctx, 0));
                return;
            }
            data.getYaml().set("warps." + warp.name(), null);
            data.save();
            msg(ctx, "warps.deleted", "name", warp.name());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? filter(warps().stream().map(Warp::name).toList(), arg(ctx, 0)) : List.of();
        }
    }

    private final class WarpMenu extends PagedMenu<Warp> {
        WarpMenu(Player player) {
            super(player, Lang.text("menus.warps.title"), 6);
        }

        @Override
        protected List<Warp> entries() {
            return warps().stream().filter(warp -> warp.allowed(getPlayer())).toList();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
        }

        @Override
        protected ItemStack render(Warp warp) {
            return Items.of(warp.icon()).name(Lang.text("menus.warps.warp.name", "warp", warp.name()))
                    .lore(Lang.lines("menus.warps.warp.lore", "location", warp.location().describe())).build();
        }

        @Override
        protected void onClick(Warp warp, InventoryClickEvent event) {
            getPlayer().closeInventory();
            teleport(getPlayer(), warp);
        }
    }
}
