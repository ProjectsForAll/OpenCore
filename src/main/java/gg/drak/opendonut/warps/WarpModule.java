package gg.drak.opendonut.warps;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.util.StoredLocation;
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
    private final DonutSMPCore plugin;
    private YamlFile data;

    public WarpModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        data = new YamlFile(plugin, "data/warps.yml", false);
        new WarpCommand();
        new SetWarpCommand();
        new DelWarpCommand();
    }

    @Override
    public void reload() {
        data.reload();
    }

    record Warp(String name, StoredLocation location, Material icon, String permission) {
        boolean allowed(Player player) {
            return permission == null || permission.isBlank() || player.hasPermission(permission);
        }
    }

    List<Warp> warps() {
        List<Warp> out = new ArrayList<>();
        ConfigurationSection section = data.yaml().getConfigurationSection("warps");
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
        ConfigurationSection section = data.yaml().getConfigurationSection("warps." + name.toLowerCase(Locale.ROOT));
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
            plugin.messages().send(player, "general.no-permission");
            return;
        }
        plugin.teleports().teleport(player, warp.location()::toLocation, "teleport.teleported-warp", "name", warp.name());
    }

    private final class WarpCommand extends OdCommand {
        WarpCommand() {
            super(WarpModule.this.plugin, "warp", "warps");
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

    private final class SetWarpCommand extends OdCommand {
        SetWarpCommand() {
            super(WarpModule.this.plugin, "setwarp");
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
            data.yaml().set(path + ".location", StoredLocation.of(player.getLocation()).serialize());
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (!hand.getType().isAir()) {
                data.yaml().set(path + ".icon", hand.getType().name());
            }
            if (argCount(ctx) >= 2) {
                data.yaml().set(path + ".permission", arg(ctx, 1));
            }
            data.save();
            msg(player, "warps.set", "name", name);
        }
    }

    private final class DelWarpCommand extends OdCommand {
        DelWarpCommand() {
            super(WarpModule.this.plugin, "delwarp");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Warp warp = warp(arg(ctx, 0));
            if (warp == null) {
                msg(ctx, "warps.unknown", "name", arg(ctx, 0));
                return;
            }
            data.yaml().set("warps." + warp.name(), null);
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
            super(player, "#54C0F4ᴡᴀʀᴘѕ", 6);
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
            border(Items.blackPane());
        }

        @Override
        protected ItemStack render(Warp warp) {
            return Items.of(warp.icon()).name("#54C0F4" + warp.name())
                    .lore("#AAAAAA" + warp.location().describe(), "", "#FFFFFFClick to warp").build();
        }

        @Override
        protected void onClick(Warp warp, InventoryClickEvent event) {
            getPlayer().closeInventory();
            teleport(getPlayer(), warp);
        }
    }
}
