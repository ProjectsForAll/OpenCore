package gg.drak.opencore.rtp;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /rtp (<world> (quadrant))}. With no arguments it opens the destination menu, with a
 * destination the quadrant menu for it, and with both it teleports straight away. Players who
 * have been in the destination's world before are first offered a return to where they last were.
 */
final class RtpCommand extends OcCommand {
    private static final String LAYOUT = "guis/donutrtpgui.yml";

    private final RtpModule rtp = OpenCore.getInstance().getRtp();

    RtpCommand() {
        super("rtp", "rtp");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            new WorldMenu(player).open();
            return;
        }
        RtpWorld world = rtp.world(arg(ctx, 0).toLowerCase(Locale.ROOT));
        if (world == null) {
            msg(player, "rtp.world-not-exist");
            return;
        }
        if (argCount(ctx) == 1) {
            openDestination(player, world);
            return;
        }
        // "+x +z" arrives as two arguments; the quadrant is everything after the destination.
        StringBuilder typed = new StringBuilder();
        for (int i = 1; i < argCount(ctx); i++) {
            typed.append(arg(ctx, i));
        }
        Quadrant quadrant = Quadrant.parse(typed.toString());
        if (quadrant == null) {
            msg(player, "rtp.quadrant-not-exist");
            return;
        }
        rtp.randomTeleport(player, world, quadrant);
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(rtp.worlds().stream().filter(rtp::available).map(RtpWorld::key).toList(), arg(ctx, 0));
        }
        if (argCount(ctx) == 2) {
            return filter(Arrays.stream(Quadrant.values()).map(Quadrant::getId).toList(), arg(ctx, 1));
        }
        return List.of();
    }

    private void openDestination(Player player, RtpWorld world) {
        if (!rtp.available(world)) {
            msg(player, "rtp.world-disabled");
            return;
        }
        StoredLocation last = rtp.lastLocation(player, world);
        if (last != null) {
            new ReturnMenu(player, world, last).open();
        } else {
            new QuadrantMenu(player, world).open();
        }
    }

    private YamlConfiguration layout() {
        return plugin.getFiles().get(LAYOUT);
    }

    private static ItemStack background(ConfigurationSection section) {
        return section == null ? Items.blackPane()
                : Items.filler(Items.material(section.getString("material"), Material.BLACK_STAINED_GLASS_PANE));
    }

    /** The first screen: one button per destination. */
    private final class WorldMenu extends Menu {
        private final YamlConfiguration layout = layout();

        WorldMenu(Player player) {
            super(player, Layouts.text(layout(), "gui.title", "ʀᴀɴᴅᴏᴍ ᴛᴇʟᴇᴘᴏʀᴛ"), Layouts.number(layout(), "gui.size", 27) / 9);
        }

        @Override
        protected void draw() {
            ConfigurationSection buttons = layout.getConfigurationSection("buttons");
            if (buttons != null) {
                for (String key : buttons.getKeys(false)) {
                    ConfigurationSection button = buttons.getConfigurationSection(key);
                    RtpWorld world = rtp.world(key);
                    if (button == null || world == null) {
                        continue;
                    }
                    int players = world.world() == null ? 0 : world.world().getPlayers().size();
                    set(button.getInt("slot"), Items.from(button, "players", players, "ping", getPlayer().getPing()).build(),
                            Click.of(() -> openDestination(getPlayer(), world)));
                }
            }
            fillEmpty(background(layout.getConfigurationSection("gui.background")));
        }
    }

    /** Shown before the quadrants to players who have been in the destination's world before. */
    private final class ReturnMenu extends Menu {
        private final YamlConfiguration layout = layout();
        private final RtpWorld world;
        private final StoredLocation last;

        ReturnMenu(Player player, RtpWorld world, StoredLocation last) {
            super(player, Layouts.text(layout(), "last-location.title", "ʀᴛᴘ » %world%").replace("%world%", displayName(world)),
                    Layouts.number(layout(), "last-location.size", 27) / 9);
            this.world = world;
            this.last = last;
        }

        @Override
        protected void draw() {
            Object[] placeholders = {"world", displayName(world), "x", (int) Math.floor(last.x()),
                    "y", (int) Math.floor(last.y()), "z", (int) Math.floor(last.z()), "ping", getPlayer().getPing()};
            button("return", 11, placeholders, () -> {
                getPlayer().closeInventory();
                rtp.returnToLast(getPlayer(), world, last);
            });
            button("continue", 15, placeholders, () -> new QuadrantMenu(getPlayer(), world).open());
            int back = Layouts.number(layout, "last-location.back-slot", 22);
            if (back >= 0 && back < size()) {
                set(back, Items.back(), Click.of(() -> new WorldMenu(getPlayer()).open()));
            }
            fillEmpty(background(layout.getConfigurationSection("last-location.background")));
        }

        private void button(String key, int slot, Object[] placeholders, Runnable action) {
            ConfigurationSection button = layout.getConfigurationSection("last-location.buttons." + key);
            if (button != null) {
                set(Layouts.number(button, "slot", slot), Items.from(button, placeholders).build(), Click.of(action));
            }
        }
    }

    /** The last screen: the destination's four quadrants, laid out with north at the top. */
    private final class QuadrantMenu extends Menu {
        private final YamlConfiguration layout = layout();
        private final RtpWorld world;

        QuadrantMenu(Player player, RtpWorld world) {
            super(player, Layouts.text(layout(), "quadrants.title", "ʀᴛᴘ » %world%").replace("%world%", displayName(world)),
                    Layouts.number(layout(), "quadrants.size", 36) / 9);
            this.world = world;
        }

        @Override
        protected void draw() {
            // All four quadrants are always offered; a layout without a quadrants section
            // (one written before quadrants existed) falls back to a 2x2 block in the middle.
            for (Quadrant quadrant : Quadrant.values()) {
                ConfigurationSection button = button(quadrant);
                Object[] placeholders = {"world", displayName(world), "quadrant", quadrant.getId(),
                        "compass", quadrant.getCompass(), "players", rtp.players(world, quadrant),
                        "ping", getPlayer().getPing()};
                int slot = button != null ? button.getInt("slot") : defaultSlot(quadrant);
                ItemStack item = button != null ? Items.from(button, placeholders).build()
                        : Items.of(Material.MAP).name(Lang.text("menus.rtp.quadrant.name", placeholders))
                        .lore(Lang.lines("menus.rtp.quadrant.lore", placeholders))
                        .build();
                set(slot, item, Click.of(() -> {
                    getPlayer().closeInventory();
                    rtp.randomTeleport(getPlayer(), world, quadrant);
                }));
            }
            int back = Layouts.number(layout, "quadrants.back-slot", 31);
            if (back >= 0 && back < size()) {
                set(back, Items.back(), Click.of(() -> new WorldMenu(getPlayer()).open()));
            }
            fillEmpty(background(layout.getConfigurationSection("quadrants.background")));
        }

        /** The layout entry for {@code quadrant}, keyed by any name {@link Quadrant#parse} accepts. */
        private ConfigurationSection button(Quadrant quadrant) {
            ConfigurationSection buttons = layout.getConfigurationSection("quadrants.buttons");
            if (buttons == null) {
                return null;
            }
            for (String key : buttons.getKeys(false)) {
                if (Quadrant.parse(key) == quadrant) {
                    return buttons.getConfigurationSection(key);
                }
            }
            return null;
        }

        private static int defaultSlot(Quadrant quadrant) {
            return switch (quadrant) {
                case MINUS_X_MINUS_Z -> 12;
                case PLUS_X_MINUS_Z -> 14;
                case MINUS_X_PLUS_Z -> 21;
                case PLUS_X_PLUS_Z -> 23;
            };
        }
    }

    /** The destination's name for titles: {@code quadrants.world-names.<id>}, else its id. */
    private String displayName(RtpWorld world) {
        return Layouts.text(layout(), "quadrants.world-names." + world.key(), world.key());
    }
}
