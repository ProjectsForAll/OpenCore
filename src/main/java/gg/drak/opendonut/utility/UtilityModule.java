package gg.drak.opendonut.utility;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.MenuType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Small player utilities: {@code /trashcan}, the virtual workbenches, {@code /nv},
 * {@code /ping} and {@code /discord}.
 */
public final class UtilityModule implements Module {
    private final DonutSMPCore plugin;

    public UtilityModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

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

    /** A workstation menu that opens without a block nearby. */
    enum Station {
        CRAFTING("craft", MenuType.CRAFTING, "Crafting", "crafting", "workbench"),
        ANVIL("anvil", MenuType.ANVIL, "Repair & Name", "anvil"),
        STONECUTTER("stonecutter", MenuType.STONECUTTER, "Stonecutter", "stonecutter"),
        SMITHING("smith", MenuType.SMITHING, "Upgrade Gear", "smithing", "smith"),
        GRINDSTONE("grindstone", MenuType.GRINDSTONE, "Repair & Disenchant", "grindstone"),
        LOOM("loom", MenuType.LOOM, "Loom", "loom"),
        CARTOGRAPHY("cartography", MenuType.CARTOGRAPHY_TABLE, "Cartography Table", "cartography"),
        ENCHANTING("enchanting", MenuType.ENCHANTMENT, "Enchant", "enchanting", "etable");

        private final String command;
        private final MenuType.Typed<?, ?> type;
        private final String title;
        private final String[] names;

        Station(String command, MenuType.Typed<?, ?> type, String title, String... names) {
            this.command = command;
            this.type = type;
            this.title = title;
            this.names = names;
        }

        void open(Player player) {
            var builder = type.builder();
            if (builder instanceof org.bukkit.inventory.view.builder.LocationInventoryViewBuilder<?> located) {
                located.checkReachable(false).title(Text.component(title)).build(player).open();
            } else {
                builder.title(Text.component(title)).build(player).open();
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
            super(UtilityModule.this.plugin, name, "workbenches");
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
            station.open(player);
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
            super(UtilityModule.this.plugin, "trashcan");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                player.openInventory(Bukkit.createInventory(null, 36, Text.component(plugin.messages().raw("utility.trash-title"))));
            }
        }
    }

    /** {@code /nv} */
    private final class NightVision extends OdCommand {
        NightVision() {
            super(UtilityModule.this.plugin, "nv", "cmd:nightvision");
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
            super(UtilityModule.this.plugin, "ping", "cmd:ping");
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
            super(UtilityModule.this.plugin, "discord", "cmd:discord");
        }

        @Override
        protected void execute(CommandContext ctx) {
            String link = plugin.conf().string("discord-link", "");
            for (String line : plugin.messages().lines("utility.discord", "link", link)) {
                ctx.getCommandSender().sendMessage(Text.component(line).clickEvent(ClickEvent.openUrl(link)));
            }
        }
    }
}
