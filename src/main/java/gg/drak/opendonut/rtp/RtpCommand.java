package gg.drak.opendonut.rtp;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/** {@code /rtp (world)} — opens the destination menu, or goes straight to a named destination. */
final class RtpCommand extends OdCommand {
    private final RtpModule rtp;

    RtpCommand(DonutSMPCore plugin, RtpModule rtp) {
        super(plugin, "rtp", "rtp");
        this.rtp = rtp;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) >= 1) {
            RtpWorld world = rtp.world(arg(ctx, 0).toLowerCase(java.util.Locale.ROOT));
            if (world == null) {
                msg(player, "rtp.world-not-exist");
                return;
            }
            rtp.randomTeleport(player, world);
            return;
        }
        new RtpMenu(player).open();
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? filter(rtp.worlds().stream().filter(rtp::available).map(RtpWorld::key).toList(), arg(ctx, 0)) : List.of();
    }

    private final class RtpMenu extends Menu {
        private final YamlConfiguration layout;

        RtpMenu(Player player) {
            super(player, plugin.files().get("guis/donutrtpgui.yml").getString("gui.title", "ʀᴀɴᴅᴏᴍ ᴛᴇʟᴇᴘᴏʀᴛ"),
                    plugin.files().get("guis/donutrtpgui.yml").getInt("gui.size", 27) / 9);
            this.layout = plugin.files().get("guis/donutrtpgui.yml");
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
                            Click.of(() -> {
                                getPlayer().closeInventory();
                                rtp.randomTeleport(getPlayer(), world);
                            }));
                }
            }
            ConfigurationSection background = layout.getConfigurationSection("gui.background");
            fillEmpty(background == null ? Items.blackPane()
                    : Items.filler(Items.material(background.getString("material"), org.bukkit.Material.BLACK_STAINED_GLASS_PANE)));
        }
    }
}
