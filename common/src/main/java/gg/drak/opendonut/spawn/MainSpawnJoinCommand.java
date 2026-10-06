package gg.drak.opendonut.spawn;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import host.plas.bou.commands.CommandContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** {@code /mainspawnjoin} — a menu toggling whether every join lands at the main spawn. */
final class MainSpawnJoinCommand extends OdCommand {
    private final SpawnModule spawns = OpenDonut.getInstance().getSpawns();

    MainSpawnJoinCommand() {
        super("mainspawnjoin");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            new MainSpawnJoinMenu(player).open();
        }
    }

    private final class MainSpawnJoinMenu extends Menu {
        MainSpawnJoinMenu(Player player) {
            super(player, "ᴍᴀɪɴ ѕᴘᴀᴡɴ ᴏɴ ᴊᴏɪɴ", 3);
        }

        @Override
        protected void draw() {
            boolean on = spawns.isMainSpawnOnJoin();
            set(11, Items.of(Material.COMPASS)
                    .name("#38C1FCᴍᴀɪɴ ѕᴘᴀᴡɴ")
                    .lore(spawns.getMainSpawn() == null
                            ? "#FF5555Not set — use /setmainspawn"
                            : "#FFFFFF" + spawns.getMainSpawn().describe())
                    .build());
            set(15, Items.of(on ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name(on ? "#00FC88ѕᴇɴᴅ ᴏɴ ᴇᴠᴇʀʏ ᴊᴏɪɴ: ᴏɴ" : "#FF5555ѕᴇɴᴅ ᴏɴ ᴇᴠᴇʀʏ ᴊᴏɪɴ: ᴏꜰꜰ")
                    .lore("#AAAAAAWhen on, players are sent to the",
                            "#AAAAAAmain spawn every time they join.",
                            "",
                            "#FFFFFFClick to toggle")
                    .build(), Click.of(() -> {
                        boolean now = spawns.toggleMainSpawnOnJoin();
                        msg(getPlayer(), now ? "spawn.main-join-enabled" : "spawn.main-join-disabled");
                        refresh();
                    }));
            fillEmpty(Items.blackPane());
        }
    }
}
