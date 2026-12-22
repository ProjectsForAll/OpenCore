package gg.drak.opencore.teams;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.ChatPrompt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * The {@code /team} menu from {@code guis/teamgui.yml}: members as heads, empty seats
 * as invite buttons, and search, sort, home and PvP controls along the bottom.
 */
final class TeamMenu extends Menu {
    private enum Sort { ROLE, NAME, ONLINE }

    private static final int[] MEMBER_SLOTS = PagedMenu.innerSlots(6);
    private static final int PER_PAGE = MEMBER_SLOTS.length;

    private final OpenCore plugin = OpenCore.getInstance();
    private final TeamModule teams = OpenCore.getInstance().getTeams();
    private final Team team;
    private final YamlConfiguration layout;
    private int page;
    private Sort sort = Sort.ROLE;
    private String search = "";

    TeamMenu(Player player, Team team) {
        super(player, Layouts.text(OpenCore.getInstance().getFiles().get("guis/teamgui.yml"), "title", "ᴛᴇᴀᴍ")
                .replace("%page%", "1").replace("%team_name%", team.getRawDisplayName()), 6);
        this.team = team;
        this.layout = plugin.getFiles().get("guis/teamgui.yml");
    }

    private ConfigurationSection item(String key) {
        return layout.getConfigurationSection("items." + key);
    }

    private int slot(String key, int fallback) {
        return Layouts.number(layout, "items." + key + ".slot", fallback);
    }

    private List<UUID> members() {
        List<UUID> list = new ArrayList<>(team.membersByRole().keySet());
        if (!search.isBlank()) {
            String lower = search.toLowerCase(Locale.ROOT);
            list.removeIf(uuid -> !team.memberName(uuid).toLowerCase(Locale.ROOT).contains(lower));
        }
        switch (sort) {
            case NAME -> list.sort(Comparator.comparing(uuid -> team.memberName(uuid).toLowerCase(Locale.ROOT)));
            case ONLINE -> list.sort(Comparator.comparing((UUID uuid) -> Bukkit.getPlayer(uuid) == null));
            default -> {
                // membersByRole() is already in role order.
            }
        }
        return list;
    }

    @Override
    protected void draw() {
        if (!team.isMember(getPlayer().getUniqueId())) {
            getPlayer().closeInventory();
            return;
        }
        List<UUID> members = members();
        int seats = Math.max(members.size(), teams.maxMembers());
        int pages = Math.max(1, (seats + PER_PAGE - 1) / PER_PAGE);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < PER_PAGE; i++) {
            int index = page * PER_PAGE + i;
            if (index < members.size()) {
                UUID uuid = members.get(index);
                set(MEMBER_SLOTS[i], memberIcon(uuid), Click.of(() -> manage(uuid)));
            } else if (index < teams.maxMembers() && search.isBlank()) {
                set(MEMBER_SLOTS[i], Items.from(item("invite")).build(), Click.of(this::invite));
            }
        }
        Object[] placeholders = {"team_name", team.getRawDisplayName(), "page", page + 1};
        set(slot("search", 46), Items.from(item("search"), placeholders)
                .lore(search.isBlank() ? Lang.lines("menus.team.search-lore") : Lang.lines("menus.team.searching-lore", "search", search))
                .build(), Click.of(() -> {
                    if (!search.isBlank()) {
                        search = "";
                        refresh();
                        return;
                    }
                    ChatPrompt.ask(getPlayer(), Lang.text("menus.team.prompt-search"), text -> {
                        search = text;
                        open();
                    });
                }));
        set(slot("sort", 47), Items.from(item("sort"), placeholders)
                .lore(Lang.lines("menus.team.sort-lore", "sort", Lang.text("menus.team.sort-" + sort.name().toLowerCase(Locale.ROOT)))).build(),
                Click.of(() -> {
                    sort = Sort.values()[(sort.ordinal() + 1) % Sort.values().length];
                    refresh();
                }));
        if (page > 0) {
            set(slot("back", 48), Items.from(item("back"), placeholders).build(), Click.of(() -> {
                page--;
                refresh();
            }));
        }
        set(slot("info", 49), Items.from(item("info"), placeholders).build(), Click.of(this::refresh));
        if (page < pages - 1) {
            set(slot("next", 50), Items.from(item("next"), placeholders).build(), Click.of(() -> {
                page++;
                refresh();
            }));
        }
        set(slot("home", 51), Items.from(item("home"), placeholders).build(), Click.of(() -> {
            getPlayer().closeInventory();
            TeamCommand.home(getPlayer(), team);
        }));
        set(slot("pvp", 52), Items.from(item("pvp"), placeholders)
                .lore(Lang.lines("menus.team.pvp-lore", "state", Lang.either(team.isPvpEnabled(), "menus.team.pvp-on", "menus.team.pvp-off"),
                        "action", team.canTogglePvP(getPlayer().getUniqueId()) ? Lang.text("menus.team.click-to-toggle") : ""))
                .build(), Click.of(() -> {
                    if (team.canTogglePvP(getPlayer().getUniqueId())) {
                        teams.setPvp(team, !team.isPvpEnabled());
                        refresh();
                    }
                }));
    }

    private org.bukkit.inventory.ItemStack memberIcon(UUID uuid) {
        Team.Role role = team.role(uuid);
        boolean online = Bukkit.getPlayer(uuid) != null;
        List<String> lore = new ArrayList<>();
        lore.addAll(Lang.lines("menus.team.member.lore", "role", plugin.getMessages().raw("teams.role-" + role.name().toLowerCase(Locale.ROOT)),
                "status", Lang.either(online, "menus.team.online", "menus.team.offline")));
        if (canManage(uuid)) {
            lore.addAll(Lang.lines("menus.team.member.manage-lore"));
        }
        return Items.head(uuid, team.memberName(uuid)).name(Lang.text("menus.team.member.name", "player", team.memberName(uuid))).lore(lore).build();
    }

    private boolean canManage(UUID target) {
        UUID self = getPlayer().getUniqueId();
        return !target.equals(self) && team.canKick(self) && team.role(self).ordinal() < team.role(target).ordinal();
    }

    private void invite() {
        if (!team.canInvite(getPlayer().getUniqueId())) {
            plugin.getMessages().send(getPlayer(), "teams.no-rank");
            return;
        }
        ChatPrompt.ask(getPlayer(), Lang.text("menus.team.prompt-invite"), text ->
                getPlayer().performCommand("team invite " + text));
    }

    private void manage(UUID target) {
        if (canManage(target)) {
            new ManageMenu(target).open();
        }
    }

    private final class ManageMenu extends Menu {
        private final UUID target;

        ManageMenu(UUID target) {
            super(TeamMenu.this.getPlayer(), Lang.text("menus.team.manage-title", "player", team.memberName(target)), 3);
            this.target = target;
        }

        @Override
        protected void draw() {
            fillEmpty(Items.blackPane());
            boolean leader = team.isLeader(getPlayer().getUniqueId());
            String name = team.memberName(target);
            set(4, Items.head(target, name).name(Lang.text("menus.team.member.name", "player", name)).build());
            if (leader) {
                boolean manager = team.role(target) == Team.Role.MANAGER;
                set(10, Items.of(manager ? Material.IRON_INGOT : Material.GOLD_INGOT)
                        .name(Lang.either(manager, "menus.team.demote", "menus.team.promote")).build(),
                        Click.of(() -> run((manager ? "team demote " : "team promote ") + name)));
                set(12, Items.of(Material.GOLDEN_HELMET).name(Lang.text("menus.team.make-leader.name"))
                        .lore(Lang.lines("menus.team.make-leader.lore")).build(), event -> {
                            if (event.isShiftClick()) {
                                run("team transfer " + name);
                            }
                        });
            }
            set(16, Items.of(Material.BARRIER).name(Lang.text("menus.team.kick.name")).lore(Lang.lines("menus.team.kick.lore", "player", name)).build(),
                    event -> {
                        if (event.isShiftClick()) {
                            run("team kick " + name);
                        }
                    });
            set(22, Items.back(), Click.of(() -> TeamMenu.this.open()));
        }

        private void run(String command) {
            getPlayer().performCommand(command);
            TeamMenu.this.open();
        }
    }
}
