package gg.drak.opencore.stats;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.placeholders.PlayerValues;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/** {@code /stats (player)} — a player's statistics, laid out by {@code guis/statsgui.yml}. */
final class StatsCommand extends OcCommand {
    private static final String OTHERS = "opencore.commands.stats.others";
    private final StatsModule stats = OpenCore.getInstance().getStats();

    StatsCommand() {
        super("stats", "stats");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player viewer = player(ctx);
        if (viewer == null) {
            return;
        }
        OfflinePlayer target = viewer;
        if (argCount(ctx) >= 1 && !arg(ctx, 0).equalsIgnoreCase(viewer.getName())) {
            if (!permitted(ctx, OTHERS)) {
                return;
            }
            target = known(ctx, arg(ctx, 0)).orElse(null);
            if (target == null) {
                return;
            }
        }
        OfflinePlayer subject = target;
        plugin.getDatabase().supply(() -> values(subject)).thenAccept(values -> new StatsMenu(viewer, subject, values).open());
    }

    /** Every value the menu can show, keyed by the item keys used in {@code statsgui.yml}. Off-thread. */
    private Map<String, String> values(OfflinePlayer player) {
        PlayerValues values = plugin.getValues();
        long playtime = values.figure(player, Statistic.PLAY_ONE_MINUTE, "playtime") * 50L;
        long afk = stats.afkMillis(player);
        Map<String, String> out = new HashMap<>();
        out.put("money", values.money(player));
        out.put("shards", values.shards(player));
        out.put("kills", values.kills(player));
        out.put("deaths", values.deaths(player));
        out.put("playtime", Durations.formatShort(playtime));
        out.put("blocks_placed", Numbers.grouped(stats.counter(player.getUniqueId(), "blocks_placed")));
        out.put("blocks_broken", Numbers.grouped(stats.counter(player.getUniqueId(), "blocks_broken")));
        out.put("ffa_kills", Numbers.grouped(stats.counter(player.getUniqueId(), "ffa_kills")));
        out.put("mob_kills", Numbers.grouped(values.figure(player, Statistic.MOB_KILLS, "mob_kills")));
        out.put("afk_time", Durations.formatShort(afk));
        out.put("real_playtime", Durations.formatShort(Math.max(0, playtime - afk)));
        for (Map.Entry<String, Function<OfflinePlayer, String>> extra : stats.menuValues().entrySet()) {
            out.put(extra.getKey(), extra.getValue().apply(player));
        }
        return out;
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 && PermissionHelper.has(ctx.getCommandSender(), OTHERS) ? onlineNames(arg(ctx, 0)) : List.of();
    }

    private final class StatsMenu extends Menu {
        private final OfflinePlayer subject;
        private final Map<String, String> values;
        private final YamlConfiguration layout;

        StatsMenu(Player viewer, OfflinePlayer subject, Map<String, String> values) {
            super(viewer, Layouts.text(plugin.getFiles().get("guis/statsgui.yml"), "title", "ᴜꜱᴇʀ ѕᴛᴀᴛꜱ")
                    .replace("%player%", subject.getName() == null ? "?" : subject.getName()),
                    Layouts.number(plugin.getFiles().get("guis/statsgui.yml"), "size", 36) / 9);
            this.subject = subject;
            this.values = values;
            this.layout = plugin.getFiles().get("guis/statsgui.yml");
        }

        @Override
        protected void draw() {
            ConfigurationSection items = layout.getConfigurationSection("items");
            if (items != null) {
                for (String key : items.getKeys(false)) {
                    ConfigurationSection item = items.getConfigurationSection(key);
                    String value = values.get(key);
                    if (item == null || value == null) {
                        continue;
                    }
                    set(item.getInt("slot"), Items.from(item, "value", value, "player", subject.getName()).build());
                }
            }
            int headSlot = Layouts.number(layout, "head-slot", 4);
            if (headSlot >= 0) {
                set(headSlot, Items.head(subject).name(Lang.text("menus.stats.head", "player", subject.getName())).build());
            }
            fillEmpty(Items.blackPane());
        }
    }
}
