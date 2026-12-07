package gg.drak.opencore.ffa;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.selection.Cuboid;
import gg.drak.opencore.selection.SelectionWand;
import gg.drak.opencore.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * {@code /ffa} sends a player to a random FFA spawn. Admins
 * ({@code opencore.ffa.admin}) manage it with:
 * <ul>
 *     <li>{@code /ffa <set <id>|remove <id>|add|go <id>|list>}: the spawns, numbered from 1</li>
 *     <li>{@code /ffa region <wand|pos1 (region-id)|pos2 (region-id)>}: the selection</li>
 *     <li>{@code /ffa region <create|redefine|delete|select|info> <region-id>} and {@code /ffa region list}</li>
 *     <li>{@code /ffa region edit <region-id> setting <setting> <value>}</li>
 *     <li>{@code /ffa region set-void-y <void-y>}: the height that kills players in or under a region ({@code unset} clears it)</li>
 * </ul>
 */
final class FfaCommand extends OcCommand {
    static final String ADMIN = "opencore.commands.ffa.admin";
    private static final List<String> ACTIONS = List.of("set", "remove", "add", "go", "list", "region");
    private static final List<String> REGION_ACTIONS = List.of("wand", "pos1", "pos2", "create", "redefine", "delete",
            "select", "edit", "info", "list", "set-void-y");

    private final FfaModule ffa;
    private final SelectionWand wand = plugin.getWand();

    FfaCommand(FfaModule ffa) {
        super("ffa", "ffa");
        this.ffa = ffa;
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (argCount(ctx) == 0) {
            join(ctx);
            return;
        }
        if (!permitted(ctx, ADMIN)) {
            return;
        }
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (action) {
            case "set" -> {
                Player player = player(ctx);
                Integer id = id(ctx, 1);
                if (player != null && id != null) {
                    msg(player, "ffa.spawn-set", "id", ffa.setSpawn(id, player.getLocation()));
                }
            }
            case "add" -> {
                Player player = player(ctx);
                if (player != null) {
                    msg(player, "ffa.spawn-set", "id", ffa.setSpawn(Integer.MAX_VALUE, player.getLocation()));
                }
            }
            case "remove" -> {
                Integer id = id(ctx, 1);
                if (id != null) {
                    msg(ctx, ffa.removeSpawn(id) ? "ffa.spawn-removed" : "ffa.spawn-unknown", "id", id);
                }
            }
            case "go" -> {
                Player player = player(ctx);
                Integer id = id(ctx, 1);
                if (player == null || id == null) {
                    return;
                }
                List<StoredLocation> spawns = ffa.spawns();
                if (id > spawns.size() || !spawns.get(id - 1).isWorldLoaded()) {
                    msg(player, "ffa.spawn-unknown", "id", id);
                    return;
                }
                Location destination = spawns.get(id - 1).toLocation();
                plugin.getTeleports().teleportNow(player, destination, success -> {
                    if (success) {
                        msg(player, "ffa.spawn-teleported", "id", id);
                    }
                });
            }
            case "list" -> {
                List<StoredLocation> spawns = ffa.spawns();
                if (spawns.isEmpty()) {
                    msg(ctx, "ffa.none");
                }
                for (int i = 0; i < spawns.size(); i++) {
                    msg(ctx, "ffa.spawn-entry", "id", i + 1, "location", spawns.get(i).describe());
                }
            }
            case "region" -> region(ctx);
            default -> msg(ctx, "ffa.usage");
        }
    }

    private void join(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        StoredLocation spawn = ffa.randomSpawn();
        if (spawn == null) {
            msg(player, "ffa.none");
            return;
        }
        plugin.getTeleports().teleport(player, spawn::toLocation, "ffa.teleported");
    }

    private void region(CommandContext ctx) {
        String action = arg(ctx, 1).toLowerCase(Locale.ROOT);
        String id = arg(ctx, 2).toLowerCase(Locale.ROOT);
        switch (action) {
            case "wand" -> {
                Player player = player(ctx);
                if (player != null) {
                    player.getInventory().addItem(wand.wand());
                    msg(player, "selection.wand-given");
                }
            }
            case "pos1", "pos2" -> corner(ctx, action.equals("pos1") ? 0 : 1, id);
            case "create", "redefine" -> {
                Player player = player(ctx);
                if (player == null || !validId(ctx, id)) {
                    return;
                }
                boolean exists = ffa.region(id) != null;
                if (action.equals("create") && exists) {
                    msg(player, "ffa.region-exists", "region", id);
                    return;
                }
                if (action.equals("redefine") && !exists) {
                    msg(player, "ffa.region-unknown", "region", id);
                    return;
                }
                Cuboid selection = selection(player);
                if (selection == null) {
                    msg(player, "selection.missing");
                    return;
                }
                ffa.defineRegion(id, selection);
                msg(player, exists ? "ffa.region-redefined" : "ffa.region-created", "region", id, "area", selection.describe());
            }
            case "delete" -> {
                if (ffa.region(id) == null) {
                    msg(ctx, "ffa.region-unknown", "region", id);
                    return;
                }
                ffa.deleteRegion(id);
                msg(ctx, "ffa.region-deleted", "region", id);
            }
            case "select" -> {
                Player player = player(ctx);
                FfaRegion region = ffa.region(id);
                if (player == null) {
                    return;
                }
                if (region == null) {
                    msg(player, "ffa.region-unknown", "region", id);
                    return;
                }
                if (!wand.select(player, region.getArea())) {
                    msg(player, "ffa.world-not-loaded");
                    return;
                }
                boolean worldEdit = Integrations.worldEdit() && WorldEditSelections.set(player, region.getArea());
                msg(player, worldEdit ? "ffa.region-selected-worldedit" : "ffa.region-selected", "region", id);
            }
            case "edit" -> edit(ctx, id);
            case "set-void-y" -> setVoidY(ctx, arg(ctx, 2));
            case "info" -> {
                FfaRegion region = ffa.region(id);
                if (region == null) {
                    msg(ctx, "ffa.region-unknown", "region", id);
                    return;
                }
                msg(ctx, "ffa.region-info", "region", id, "area", region.getArea().describe());
                for (RegionSetting setting : RegionSetting.values()) {
                    msg(ctx, "ffa.region-setting-entry", "setting", setting.key(), "value", region.value(setting),
                            "default", region.isSet(setting) ? "" : " (default)");
                }
            }
            case "list" -> {
                if (ffa.regions().isEmpty()) {
                    msg(ctx, "ffa.region-none");
                }
                for (FfaRegion region : ffa.regions()) {
                    msg(ctx, "ffa.region-entry", "region", region.getId(), "area", region.getArea().describe());
                }
            }
            default -> msg(ctx, "ffa.region-usage");
        }
    }

    /** Sets a selection corner at the player's feet, or that corner of {@code id} when the region exists. */
    private void corner(CommandContext ctx, int index, String id) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        Location at = Compat.blockLocation(player.getLocation());
        String coords = at.getBlockX() + ", " + at.getBlockY() + ", " + at.getBlockZ();
        if (id.isEmpty()) {
            wand.corner(player, index, at);
            msg(player, index == 0 ? "selection.pos1" : "selection.pos2", "coords", coords);
            return;
        }
        FfaRegion region = ffa.region(id);
        if (region == null) {
            msg(player, "ffa.region-unknown", "region", id);
            return;
        }
        Cuboid area = region.getArea();
        if (!area.world().equals(at.getWorld().getName())) {
            msg(player, "ffa.region-other-world", "region", id);
            return;
        }
        Location other = index == 0
                ? new Location(at.getWorld(), area.maxX(), area.maxY(), area.maxZ())
                : new Location(at.getWorld(), area.minX(), area.minY(), area.minZ());
        Cuboid updated = Cuboid.of(at, other);
        ffa.defineRegion(id, updated);
        msg(player, "ffa.region-redefined", "region", id, "area", updated.describe());
    }

    private void setVoidY(CommandContext ctx, String input) {
        if (input.equalsIgnoreCase("unset")) {
            ffa.setVoidY(null);
            msg(ctx, "ffa.void-y-cleared");
            return;
        }
        try {
            int y = Integer.parseInt(input);
            ffa.setVoidY(y);
            msg(ctx, "ffa.void-y-set", "y", y);
        } catch (NumberFormatException exception) {
            Integer current = ffa.voidY();
            msg(ctx, "ffa.void-y-usage", "current", current == null ? "unset" : current);
        }
    }

    private void edit(CommandContext ctx, String id) {
        FfaRegion region = ffa.region(id);
        if (region == null) {
            msg(ctx, id.isEmpty() ? "ffa.region-usage" : "ffa.region-unknown", "region", id);
            return;
        }
        RegionSetting setting = RegionSetting.byKey(arg(ctx, 4));
        if (!arg(ctx, 3).equalsIgnoreCase("setting") || setting == null) {
            msg(ctx, "ffa.setting-usage", "settings", String.join(", ",
                    Arrays.stream(RegionSetting.values()).map(RegionSetting::key).toList()));
            return;
        }
        String value = setting.normalize(arg(ctx, 5));
        if (value == null) {
            msg(ctx, "ffa.setting-invalid", "setting", setting.key(), "values", String.join(", ", setting.suggestions()));
            return;
        }
        ffa.setSetting(region, setting, value);
        msg(ctx, "ffa.setting-set", "region", id, "setting", setting.key(), "value", value);
    }

    /** The wand selection, or the WorldEdit selection when the wand has none. */
    private Cuboid selection(Player player) {
        Cuboid selection = wand.selection(player);
        if (selection == null && Integrations.worldEdit()) {
            selection = WorldEditSelections.get(player);
        }
        return selection;
    }

    private boolean validId(CommandContext ctx, String id) {
        if (id.matches("[a-z0-9_-]{1,64}")) {
            return true;
        }
        msg(ctx, "ffa.region-usage");
        return false;
    }

    /** A spawn id of 1 or more at {@code index}, or null after telling the sender it is invalid. */
    private Integer id(CommandContext ctx, int index) {
        try {
            int id = Integer.parseInt(arg(ctx, index));
            if (id >= 1) {
                return id;
            }
        } catch (NumberFormatException ignored) {
            // Falls through to the message below.
        }
        msg(ctx, "ffa.invalid-id");
        return null;
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (!PermissionHelper.has(ctx.getCommandSender(), ADMIN)) {
            return List.of();
        }
        int count = argCount(ctx);
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (count == 1) {
            return filter(ACTIONS, arg(ctx, 0));
        }
        if (!action.equals("region")) {
            if (count == 2 && List.of("set", "remove", "go").contains(action)) {
                int size = ffa.spawns().size() + (action.equals("set") ? 1 : 0);
                return filter(IntStream.rangeClosed(1, size).mapToObj(String::valueOf).toList(), arg(ctx, 1));
            }
            return List.of();
        }
        String regionAction = arg(ctx, 1).toLowerCase(Locale.ROOT);
        List<String> ids = ffa.regions().stream().map(FfaRegion::getId).toList();
        if (count == 2) {
            return filter(REGION_ACTIONS, arg(ctx, 1));
        }
        if (count == 3) {
            if (regionAction.equals("set-void-y")) {
                Player player = ctx.getCommandSender() instanceof Player sender ? sender : null;
                List<String> values = new ArrayList<>(List.of("unset"));
                if (player != null) {
                    values.add(0, String.valueOf(player.getLocation().getBlockY()));
                }
                return filter(values, arg(ctx, 2));
            }
            return List.of("wand", "list", "create").contains(regionAction) ? List.of() : filter(ids, arg(ctx, 2));
        }
        if (!regionAction.equals("edit")) {
            return List.of();
        }
        if (count == 4) {
            return filter(List.of("setting"), arg(ctx, 3));
        }
        if (count == 5) {
            return filter(Arrays.stream(RegionSetting.values()).map(RegionSetting::key).toList(), arg(ctx, 4));
        }
        RegionSetting setting = RegionSetting.byKey(arg(ctx, 4));
        return count == 6 && setting != null ? filter(new ArrayList<>(setting.suggestions()), arg(ctx, 5)) : List.of();
    }
}
