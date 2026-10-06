package gg.drak.opendonut.rtp;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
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
 * destination the quadrant menu for it, and with both it teleports straight away.
 */
final class RtpCommand extends OdCommand {
    private static final String LAYOUT = "guis/donutrtpgui.yml";

    private final RtpModule rtp = OpenDonut.getInstance().getRtp();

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
            openQuadrants(player, world);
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

    private void openQuadrants(Player player, RtpWorld world) {
        if (!rtp.available(world)) {
            msg(player, "rtp.world-disabled");
            return;
        }
        new QuadrantMenu(player, world).open();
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
            super(player, layout().getString("gui.title", "ʀᴀɴᴅᴏᴍ ᴛᴇʟᴇᴘᴏʀᴛ"), layout().getInt("gui.size", 27) / 9);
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
                            Click.of(() -> openQuadrants(getPlayer(), world)));
                }
            }
            fillEmpty(background(layout.getConfigurationSection("gui.background")));
        }
    }

    /** The second screen: the destination's four quadrants, laid out with north at the top. */
    private final class QuadrantMenu extends Menu {
        private final YamlConfiguration layout = layout();
        private final RtpWorld world;

        QuadrantMenu(Player player, RtpWorld world) {
            super(player, layout().getString("quadrants.title", "ʀᴛᴘ » %world%").replace("%world%", displayName(world)),
                    layout().getInt("quadrants.size", 36) / 9);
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
                        : Items.of(Material.MAP).name("#1FFD98" + quadrant.getId() + " &7(" + quadrant.getCompass() + ")")
                        .lore("&fClick to teleport to this quadrant", "", "&7Players: &b" + rtp.players(world, quadrant))
                        .build();
                set(slot, item, Click.of(() -> {
                    getPlayer().closeInventory();
                    rtp.randomTeleport(getPlayer(), world, quadrant);
                }));
            }
            int back = layout.getInt("quadrants.back-slot", 31);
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
        return layout().getString("quadrants.world-names." + world.key(), world.key());
    }
}
