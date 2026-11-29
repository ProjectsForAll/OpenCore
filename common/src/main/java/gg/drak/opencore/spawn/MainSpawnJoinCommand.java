package gg.drak.opencore.spawn;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import host.plas.bou.commands.CommandContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** {@code /mainspawnjoin} — a menu toggling whether every join lands at the main spawn. */
final class MainSpawnJoinCommand extends OcCommand {
    private final SpawnModule spawns = OpenCore.getInstance().getSpawns();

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
            super(player, Lang.text("menus.main-spawn-join.title"), 3);
        }

        @Override
        protected void draw() {
            boolean on = spawns.isMainSpawnOnJoin();
            set(11, Items.of(Material.COMPASS)
                    .name(Lang.text("menus.main-spawn-join.spawn.name"))
                    .lore(spawns.getMainSpawn() == null
                            ? Lang.lines("menus.main-spawn-join.spawn.unset-lore")
                            : Lang.lines("menus.main-spawn-join.spawn.lore", "location", spawns.getMainSpawn().describe()))
                    .build());
            set(15, Items.of(on ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name(Lang.either(on, "menus.main-spawn-join.toggle.name-on", "menus.main-spawn-join.toggle.name-off"))
                    .lore(Lang.lines("menus.main-spawn-join.toggle.lore"))
                    .build(), Click.of(() -> {
                        boolean now = spawns.toggleMainSpawnOnJoin();
                        msg(getPlayer(), now ? "spawn.main-join-enabled" : "spawn.main-join-disabled");
                        refresh();
                    }));
            fillEmpty(Items.blackPane());
        }
    }
}
