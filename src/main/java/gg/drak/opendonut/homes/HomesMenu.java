package gg.drak.opendonut.homes;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.teams.Team;
import gg.drak.opendonut.util.ChatPrompt;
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
    private final DonutSMPCore plugin;
    private final HomesModule homes;
    private final YamlConfiguration layout;

    HomesMenu(DonutSMPCore plugin, HomesModule homes, Player player) {
        super(player, plugin.files().get("guis/donuthomesgui.yml").getString("gui.title", "ʜᴏᴍᴇѕ"),
                plugin.files().get("guis/donuthomesgui.yml").getInt("gui.rows", 4));
        this.plugin = plugin;
        this.homes = homes;
        this.layout = plugin.files().get("guis/donuthomesgui.yml");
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
                    plugin.messages().send(player, "homes.set", "number", number);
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
            set(layout.getInt("slots.all-homes", 31), item("all-homes", "count", owned.size()),
                    Click.of(() -> new AllHomes(player).open()));
        }
        fillEmpty(Items.blackPane());
    }

    private void drawTeam() {
        if (!plugin.conf().feature("teams")) {
            return;
        }
        Player player = getPlayer();
        Team team = homes.teams().teamOf(player.getUniqueId());
        int bannerSlot = layout.getInt("slots.team-banner", 10);
        int dyeSlot = layout.getInt("slots.team-dye", 19);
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
        ChatPrompt.ask(player, plugin.messages().raw("homes.rename-prompt"), text -> {
            String name = text.trim();
            if (name.length() > homes.maxNameLength() || !HomesModule.validName(name)) {
                plugin.messages().send(player, "homes.invalid-name", "max", homes.maxNameLength());
            } else {
                homes.rename(player, home, name);
                plugin.messages().send(player, "homes.renamed", "name", name);
            }
            new HomesMenu(plugin, homes, player).open();
        });
    }

    private final class DeleteConfirm extends Menu {
        private final HomesModule.Home home;

        DeleteConfirm(HomesModule.Home home) {
            super(HomesMenu.this.getPlayer(),
                    layout.getString("delete-confirm.title", "ᴄᴏɴꜰɪʀᴍ ᴅᴇʟᴇᴛᴇ"), layout.getInt("delete-confirm.rows", 3));
            this.home = home;
        }

        @Override
        protected void draw() {
            ConfigurationSection section = layout.getConfigurationSection("delete-confirm");
            Object[] placeholders = {"number", home.slot(), "name", home.name() == null ? "" : " (" + home.name() + ")"};
            fillEmpty(Items.blackPane());
            set(section.getInt("cancel.slot", 11), Items.from(section.getConfigurationSection("cancel"), placeholders).build(),
                    Click.of(() -> new HomesMenu(plugin, homes, getPlayer()).open()));
            set(section.getInt("home-display.slot", 13), Items.from(section.getConfigurationSection("home-display"), placeholders).build());
            set(section.getInt("confirm.slot", 15), Items.from(section.getConfigurationSection("confirm"), placeholders).build(),
                    Click.of(() -> {
                        homes.delete(getPlayer().getUniqueId(), home.slot());
                        plugin.messages().send(getPlayer(), "homes.deleted", "home", home.label());
                        new HomesMenu(plugin, homes, getPlayer()).open();
                    }));
        }
    }

    private final class TeamDeleteConfirm extends Menu {
        TeamDeleteConfirm() {
            super(HomesMenu.this.getPlayer(), layout.getString("team-delete-confirm.title", "ᴄᴏɴꜰɪʀᴍ ᴅᴇʟᴇᴛᴇ"),
                    layout.getInt("team-delete-confirm.rows", 3));
        }

        @Override
        protected void draw() {
            ConfigurationSection section = layout.getConfigurationSection("team-delete-confirm");
            fillEmpty(Items.blackPane());
            set(section.getInt("cancel.slot", 11), Items.from(section.getConfigurationSection("cancel")).build(),
                    Click.of(() -> new HomesMenu(plugin, homes, getPlayer()).open()));
            set(section.getInt("team-home-icon.slot", 13), Items.from(section.getConfigurationSection("team-home-icon")).build());
            set(section.getInt("confirm.slot", 15), Items.from(section.getConfigurationSection("confirm")).build(),
                    Click.of(() -> {
                        getPlayer().performCommand("team delhome");
                        new HomesMenu(plugin, homes, getPlayer()).open();
                    }));
        }
    }

    /** Every home, for players with more than the main menu shows. */
    private final class AllHomes extends PagedMenu<HomesModule.Home> {
        AllHomes(Player player) {
            super(player, layout.getString("all-homes-title", "#37A2FFᴀʟʟ ʜᴏᴍᴇѕ"), 6);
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
            border(Items.blackPane());
            set(49, Items.back(), Click.of(() -> new HomesMenu(plugin, homes, getPlayer()).open()));
        }

        @Override
        protected ItemStack render(HomesModule.Home home) {
            return Items.from(layout.getConfigurationSection("items.existing-bed"),
                            "number", home.slot(), "name", home.name() == null ? "" : " (" + home.name() + ")")
                    .lore("#AAAAAA" + home.location().describe(), "", "#FFFFFFLeft-click: teleport",
                            "#FFFFFFShift-click: rename", "#FF5555Right-click: delete")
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
