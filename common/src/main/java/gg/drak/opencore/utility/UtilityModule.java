package gg.drak.opencore.utility;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Players;
import gg.drak.opencore.util.Sounds;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryView;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Small player utilities: {@code /trashcan}, the virtual workbenches, {@code /nv},
 * {@code /ping}, {@code /pling} and {@code /discord}.
 */
public final class UtilityModule implements Module {
    private final OpenCore plugin = OpenCore.getInstance();

    @Override
    public void enable() {
        new Trash();
        new Workbench("workbench", null);
        for (Station station : Station.values()) {
            new Workbench(station.command, station);
        }
        new NightVision();
        new Ping();
        new Pling();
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
    private final class Workbench extends OcCommand {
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
    private final class Trash extends OcCommand {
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
    private final class NightVision extends OcCommand {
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
    private final class Ping extends OcCommand {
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

    /**
     * {@code /pling (player) (volume) (pitch)}: plays the {@code pling} sound for a player
     * and tells them who pinged them. With no player, or when the first argument is a
     * number and no online player has that name, the sender is the target. Volume and
     * pitch fall back to {@code pling.volume} and {@code pling.pitch}.
     */
    private final class Pling extends OcCommand {
        static final String OTHERS = "opencore.commands.pling.others";

        Pling() {
            super("pling", "cmd:pling");
        }

        @Override
        protected void execute(CommandContext ctx) {
            int index = 0;
            Player target = null;
            if (argCount(ctx) > index && (Players.exact(arg(ctx, index)) != null || number(arg(ctx, index)) == null)) {
                target = online(ctx, arg(ctx, index++));
                if (target == null) {
                    return;
                }
            }
            if (target == null) {
                target = player(ctx);
                if (target == null) {
                    return;
                }
            }
            if (!target.equals(ctx.getCommandSender()) && !permitted(ctx, OTHERS)) {
                return;
            }
            Float volume = level(ctx, index++, "pling.volume");
            Float pitch = level(ctx, index++, "pling.pitch");
            if (volume == null || pitch == null || argCount(ctx) > index) {
                msg(ctx, "utility.pling-usage");
                return;
            }
            Sound sound = Sounds.byName(plugin.getConf().string("pling.sound", "BLOCK_NOTE_BLOCK_PLING"));
            if (sound == null) {
                msg(ctx, "utility.pling-unknown-sound");
                return;
            }
            SoundCategory category = Sounds.category(plugin.getConf().string("pling.category", "MASTER"), SoundCategory.MASTER);
            target.playSound(target.getLocation(), sound, category, volume, pitch);
            msg(target, "utility.pling-pinged", "player", ctx.getCommandSender().getName());
            if (!target.equals(ctx.getCommandSender())) {
                msg(ctx, "utility.pling-sent", "player", target.getName());
            }
        }

        /** The argument at {@code index} as a non-negative level, the config default when absent, or null when invalid. */
        private Float level(CommandContext ctx, int index, String path) {
            if (argCount(ctx) <= index) {
                return (float) Math.max(0, plugin.getConf().decimal(path, 1.0));
            }
            Double given = number(arg(ctx, index));
            return given == null || given < 0 || given > Float.MAX_VALUE ? null : given.floatValue();
        }

        /** A plain decimal such as {@code 0.5}, or null when the text is not a finite number. */
        private static Double number(String text) {
            try {
                double value = Double.parseDouble(text.trim());
                return Double.isFinite(value) ? value : null;
            } catch (NumberFormatException notNumber) {
                return null;
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 && PermissionHelper.has(ctx.getCommandSender(), OTHERS) ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /discord} */
    private final class Discord extends OcCommand {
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
