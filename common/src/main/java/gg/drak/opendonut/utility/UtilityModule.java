package gg.drak.opendonut.utility;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Small player utilities: {@code /trashcan}, the virtual workbenches, {@code /nv},
 * {@code /ping} and {@code /discord}.
 */
public final class UtilityModule implements Module {
    private final OpenDonut plugin = OpenDonut.getInstance();

    @Override
    public void enable() {
        new Trash();
        new Workbench("workbench", null);
        for (Station station : Station.values()) {
            new Workbench(station.command, station);
        }
        new NightVision();
        new Ping();
        new Discord();
    }

    /**
     * A workstation menu that opens without a block nearby. Servers from 1.21 open any
     * station through {@code MenuType}; older Paper has a method per station, and older
     * Spigot can only open the crafting and enchanting tables.
     */
    enum Station {
        CRAFTING("craft", "CRAFTING", "openWorkbench", "Crafting", "crafting", "workbench"),
        ANVIL("anvil", "ANVIL", "openAnvil", "Repair & Name", "anvil"),
        STONECUTTER("stonecutter", "STONECUTTER", "openStonecutter", "Stonecutter", "stonecutter"),
        SMITHING("smith", "SMITHING", "openSmithingTable", "Upgrade Gear", "smithing", "smith"),
        GRINDSTONE("grindstone", "GRINDSTONE", "openGrindstone", "Repair & Disenchant", "grindstone"),
        LOOM("loom", "LOOM", "openLoom", "Loom", "loom"),
        CARTOGRAPHY("cartography", "CARTOGRAPHY_TABLE", "openCartographyTable", "Cartography Table", "cartography"),
        ENCHANTING("enchanting", "ENCHANTMENT", "openEnchanting", "Enchant", "enchanting", "etable");

        private final String command;
        /** The {@code org.bukkit.inventory.MenuType} constant. */
        private final String menuType;
        /** The {@code HumanEntity} method that opens it at no location, on servers that have one. */
        private final String opener;
        private final String title;
        private final String[] names;

        Station(String command, String menuType, String opener, String title, String... names) {
            this.command = command;
            this.menuType = menuType;
            this.opener = opener;
            this.title = title;
            this.names = names;
        }

        /** Opens the station; false when this server cannot open it without a block. */
        boolean open(Player player) {
            Object type = menuType();
            if (type != null) {
                Object builder = Compat.call(type, "builder");
                if (builder != Compat.MISSING) {
                    Object reachable = Compat.call(builder, "checkReachable", false);
                    if (reachable != Compat.MISSING) {
                        builder = reachable;
                    }
                    Object titled = Compat.call(builder, "title", Text.legacy(title));
                    if (titled != Compat.MISSING) {
                        builder = titled;
                    }
                    Object view = Compat.call(builder, "build", player);
                    if (view instanceof InventoryView inventoryView) {
                        player.openInventory(inventoryView);
                        return true;
                    }
                }
            }
            Object opened = Compat.call(player, opener, null, true);
            return opened != Compat.MISSING && opened != null;
        }

        private Object menuType() {
            try {
                return Class.forName("org.bukkit.inventory.MenuType").getField(menuType).get(null);
            } catch (ReflectiveOperationException | LinkageError missing) {
                return null;
            }
        }

        static Station byName(String name) {
            String key = name.toLowerCase(Locale.ROOT);
            return Arrays.stream(values()).filter(s -> Arrays.asList(s.names).contains(key)).findFirst().orElse(null);
        }
    }

    /** {@code /workbench <type>} and the fixed shortcuts ({@code /craft}, {@code /anvil} ...). */
    private final class Workbench extends OdCommand {
        private final Station fixed;

        Workbench(String name, Station fixed) {
            super(name, "workbenches");
            this.fixed = fixed;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            Station station = fixed != null ? fixed : Station.byName(arg(ctx, 0));
            if (station == null) {
                msg(player, "utility.workbench-usage");
                return;
            }
            if (!station.open(player)) {
                msg(player, "utility.workbench-unavailable");
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (fixed != null || argCount(ctx) != 1) {
                return List.of();
            }
            return filter(Arrays.stream(Station.values()).flatMap(s -> Arrays.stream(s.names)).toList(), arg(ctx, 0));
        }
    }

    /** {@code /trashcan} — a chest that deletes whatever is left in it on close. */
    private final class Trash extends OdCommand {
        Trash() {
            super("trashcan");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                player.openInventory(Bukkit.createInventory(null, 36, Text.legacy(plugin.getMessages().raw("utility.trash-title"))));
            }
        }
    }

    /** {@code /nv} */
    private final class NightVision extends OdCommand {
        NightVision() {
            super("nv", "cmd:nightvision");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            if (player.hasPotionEffect(PotionEffectType.NIGHT_VISION)) {
                player.removePotionEffect(PotionEffectType.NIGHT_VISION);
                msg(player, "utility.nv-off");
            } else {
                player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, PotionEffect.INFINITE_DURATION, 0, false, false));
                msg(player, "utility.nv-on");
            }
        }
    }

    /** {@code /ping (player)} */
    private final class Ping extends OdCommand {
        Ping() {
            super("ping", "cmd:ping");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player target = argCount(ctx) >= 1 ? online(ctx, arg(ctx, 0)) : player(ctx);
            if (target == null) {
                return;
            }
            if (target.equals(ctx.getCommandSender())) {
                msg(ctx, "utility.ping-self", "ping", target.getPing());
            } else {
                msg(ctx, "utility.ping-other", "player", target.getName(), "ping", target.getPing());
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /discord} */
    private final class Discord extends OdCommand {
        Discord() {
            super("discord", "cmd:discord");
        }

        @Override
        protected void execute(CommandContext ctx) {
            String link = plugin.getConf().string("discord-link", "");
            for (String line : plugin.getMessages().lines("utility.discord", "link", link)) {
                Text.send(ctx.getCommandSender(), Text.component(line).clickEvent(ClickEvent.openUrl(link)));
            }
        }
    }
}
