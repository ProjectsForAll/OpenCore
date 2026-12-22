package gg.drak.opencore.homes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.teams.Team;
import gg.drak.opencore.util.ChatPrompt;
import java.util.List;
import java.util.TreeMap;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /homes}, laid out by {@code guis/donuthomesgui.yml}: a bed (teleport) and a dye
 * (delete) for each of the first homes, the team home banner and dye, and an
 * "all homes" button when a player can have more homes than fit.
 */
final class HomesMenu extends Menu {
    private final OpenCore plugin = OpenCore.getInstance();
    private final HomesModule homes = OpenCore.getInstance().getHomes();
    private final YamlConfiguration layout;

    HomesMenu(Player player) {
        super(player, Layouts.text(OpenCore.getInstance().getFiles().get("guis/donuthomesgui.yml"), "gui.title", "ʜᴏᴍᴇѕ"),
                Layouts.number(OpenCore.getInstance().getFiles().get("guis/donuthomesgui.yml"), "gui.rows", 4));
        this.layout = plugin.getFiles().get("guis/donuthomesgui.yml");
    }

    private ItemStack item(String key, Object... placeholders) {
        return Items.from(layout.getConfigurationSection("items." + key), placeholders).build();
    }

    @Override
    protected void draw() {
        Player player = getPlayer();
        TreeMap<Integer, HomesModule.Home> owned = homes.homes(player.getUniqueId());
        int limit = homes.limit(player);
        List<Integer> beds = layout.getIntegerList("slots.beds");
        List<Integer> dyes = layout.getIntegerList("slots.dyes");
        for (int i = 0; i < beds.size(); i++) {
            int number = i + 1;
            HomesModule.Home home = owned.get(number);
            Object[] placeholders = {"number", number, "name", home == null || home.name() == null ? "" : " (" + home.name() + ")"};
            Integer bedSlot = beds.get(i);
            Integer dyeSlot = i < dyes.size() ? dyes.get(i) : null;
            if (home != null) {
                set(bedSlot, item("existing-bed", placeholders), event -> {
                    if (event.isShiftClick()) {
                        rename(home);
                    } else {
                        player.closeInventory();
                        homes.teleport(player, home);
                    }
                });
                if (dyeSlot != null) {
                    set(dyeSlot, item("existing-dye", placeholders), Click.of(() -> new DeleteConfirm(home).open()));
                }
            } else if (number <= limit) {
                Click create = Click.of(() -> {
                    homes.set(player, number, null, player.getLocation());
                    plugin.getMessages().send(player, "homes.set", "number", number);
                    refresh();
                });
                set(bedSlot, item("empty-bed", placeholders), create);
                if (dyeSlot != null) {
                    set(dyeSlot, item("empty-dye", placeholders), create);
                }
            } else {
                set(bedSlot, item("no-permission-bed", placeholders));
                if (dyeSlot != null) {
                    set(dyeSlot, item("no-permission-dye", placeholders));
                }
            }
        }
        drawTeam();
        int shown = beds.size();
        if (owned.size() > shown || limit > shown) {
            set(Layouts.number(layout, "slots.all-homes", 31), item("all-homes", "count", owned.size()),
                    Click.of(() -> new AllHomes(player).open()));
        }
        fillEmpty(Items.blackPane());
    }

    private void drawTeam() {
        if (!plugin.getConf().feature("teams")) {
            return;
        }
        Player player = getPlayer();
        Team team = homes.getTeams().teamOf(player.getUniqueId());
        int bannerSlot = Layouts.number(layout, "slots.team-banner", 10);
        int dyeSlot = Layouts.number(layout, "slots.team-dye", 19);
        if (team == null) {
            set(bannerSlot, item("team-banner-no-team"));
            set(dyeSlot, item("team-dye-no-team"));
            return;
        }
        boolean manage = team.canSetHome(player.getUniqueId());
        Click setHome = Click.of(() -> {
            if (manage) {
                player.performCommand("team sethome");
                refresh();
            }
        });
        if (team.hasTeamHome()) {
            set(bannerSlot, item("team-banner-has-home"), Click.of(() -> {
                player.closeInventory();
                player.performCommand("team home");
            }));
            set(dyeSlot, item(manage ? "team-dye-has-home-manageable" : "team-dye-has-home-no-permission"),
                    manage ? Click.of(() -> new TeamDeleteConfirm().open()) : null);
        } else {
            set(bannerSlot, item("team-banner-no-home"), setHome);
            set(dyeSlot, item("team-dye-no-home"), setHome);
        }
    }

    private void rename(HomesModule.Home home) {
        Player player = getPlayer();
        ChatPrompt.ask(player, plugin.getMessages().raw("homes.rename-prompt"), text -> {
            String name = text.trim();
            if (name.length() > homes.maxNameLength() || !HomesModule.validName(name)) {
                plugin.getMessages().send(player, "homes.invalid-name", "max", homes.maxNameLength());
            } else {
                homes.rename(player, home, name);
                plugin.getMessages().send(player, "homes.renamed", "name", name);
            }
            new HomesMenu(player).open();
        });
    }

    private final class DeleteConfirm extends Menu {
        private final HomesModule.Home home;

        DeleteConfirm(HomesModule.Home home) {
            super(HomesMenu.this.getPlayer(),
                    Layouts.text(layout, "delete-confirm.title", "ᴄᴏɴꜰɪʀᴍ ᴅᴇʟᴇᴛᴇ"), Layouts.number(layout, "delete-confirm.rows", 3));
            this.home = home;
        }

        @Override
        protected void draw() {
            ConfigurationSection section = layout.getConfigurationSection("delete-confirm");
            Object[] placeholders = {"number", home.slot(), "name", home.name() == null ? "" : " (" + home.name() + ")"};
            fillEmpty(Items.blackPane());
            set(Layouts.number(section, "cancel.slot", 11), Items.from(section.getConfigurationSection("cancel"), placeholders).build(),
                    Click.of(() -> new HomesMenu(getPlayer()).open()));
            set(Layouts.number(section, "home-display.slot", 13), Items.from(section.getConfigurationSection("home-display"), placeholders).build());
            set(Layouts.number(section, "confirm.slot", 15), Items.from(section.getConfigurationSection("confirm"), placeholders).build(),
                    Click.of(() -> {
                        homes.delete(getPlayer().getUniqueId(), home.slot());
                        plugin.getMessages().send(getPlayer(), "homes.deleted", "home", home.label());
                        new HomesMenu(getPlayer()).open();
                    }));
        }
    }

    private final class TeamDeleteConfirm extends Menu {
        TeamDeleteConfirm() {
            super(HomesMenu.this.getPlayer(), Layouts.text(layout, "team-delete-confirm.title", "ᴄᴏɴꜰɪʀᴍ ᴅᴇʟᴇᴛᴇ"),
                    Layouts.number(layout, "team-delete-confirm.rows", 3));
        }

        @Override
        protected void draw() {
            ConfigurationSection section = layout.getConfigurationSection("team-delete-confirm");
            fillEmpty(Items.blackPane());
            set(Layouts.number(section, "cancel.slot", 11), Items.from(section.getConfigurationSection("cancel")).build(),
                    Click.of(() -> new HomesMenu(getPlayer()).open()));
            set(Layouts.number(section, "team-home-icon.slot", 13), Items.from(section.getConfigurationSection("team-home-icon")).build());
            set(Layouts.number(section, "confirm.slot", 15), Items.from(section.getConfigurationSection("confirm")).build(),
                    Click.of(() -> {
                        getPlayer().performCommand("team delhome");
                        new HomesMenu(getPlayer()).open();
                    }));
        }
    }

    /** Every home, for players with more than the main menu shows. */
    private final class AllHomes extends PagedMenu<HomesModule.Home> {
        AllHomes(Player player) {
            super(player, Layouts.text(layout, "all-homes-title", "&#37A2FFᴀʟʟ ʜᴏᴍᴇѕ"), 6);
        }

        @Override
        protected List<HomesModule.Home> entries() {
            return homes.list(getPlayer().getUniqueId());
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected void drawChrome() {
            set(49, Items.back(), Click.of(() -> new HomesMenu(getPlayer()).open()));
        }

        @Override
        protected ItemStack render(HomesModule.Home home) {
            return Items.from(layout.getConfigurationSection("items.existing-bed"),
                            "number", home.slot(), "name", home.name() == null ? "" : " (" + home.name() + ")")
                    .lore(Lang.lines("menus.homes.own-lore", "location", home.location().describe()))
                    .build();
        }

        @Override
        protected void onClick(HomesModule.Home home, InventoryClickEvent event) {
            if (event.isShiftClick()) {
                rename(home);
            } else if (event.isRightClick()) {
                new DeleteConfirm(home).open();
            } else {
                getPlayer().closeInventory();
                homes.teleport(getPlayer(), home);
            }
        }
    }
}
