package gg.drak.opendonut.tags;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /tag} admin commands:
 * {@code create <id> <display>}, {@code set <id> <display>}, {@code remove <id>},
 * {@code grant <player> <id>}, {@code revoke <player> <id>}, {@code list},
 * {@code group create <group>}, {@code group add|remove <group> <id>},
 * {@code group grant <player> <group>}.
 */
final class TagCommand extends OdCommand {
    private static final String ID_PATTERN = "[a-z0-9_-]+";
    private final TagModule tags;

    TagCommand(DonutSMPCore plugin, TagModule tags) {
        super(plugin, "tag", "tags");
        this.tags = tags;
    }

    @Override
    protected void execute(CommandContext ctx) {
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "create", "set" -> define(ctx, sub.equals("create"));
            case "remove" -> {
                String id = arg(ctx, 1).toLowerCase(Locale.ROOT);
                if (!tags.exists(id)) {
                    msg(ctx, "tags.unknown");
                    return;
                }
                tags.remove(id);
                msg(ctx, "tags.removed", "id", id);
            }
            case "grant", "revoke" -> grant(ctx, sub.equals("grant"));
            case "list" -> msg(ctx, "tags.list", "tags", String.join(", ", tags.ids()), "groups", String.join(", ", tags.groupIds()));
            case "group" -> group(ctx);
            default -> msg(ctx, "tags.usage");
        }
    }

    private void define(CommandContext ctx, boolean create) {
        if (argCount(ctx) < 3) {
            msg(ctx, "tags.usage");
            return;
        }
        String id = arg(ctx, 1).toLowerCase(Locale.ROOT);
        if (!id.matches(ID_PATTERN)) {
            msg(ctx, "tags.invalid-id");
            return;
        }
        if (create == tags.exists(id)) {
            msg(ctx, create ? "tags.exists" : "tags.unknown");
            return;
        }
        String display = unquote(joinFrom(ctx, 2));
        tags.create(id, display);
        msg(ctx, create ? "tags.created" : "tags.updated", "id", id, "tag", display);
    }

    private void grant(CommandContext ctx, boolean grant) {
        if (argCount(ctx) < 3) {
            msg(ctx, "tags.usage");
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        String id = arg(ctx, 2).toLowerCase(Locale.ROOT);
        if (!tags.exists(id)) {
            msg(ctx, "tags.unknown");
            return;
        }
        if (!grant) {
            tags.revoke(target.getUniqueId(), id);
            msg(ctx, "tags.revoked", "id", id, "player", target.getName());
            return;
        }
        if (tags.grant(target.getUniqueId(), id)) {
            msg(ctx, "tags.granted", "id", id, "player", target.getName());
            Player online = target.getPlayer();
            if (online != null) {
                msg(online, "tags.received");
            }
        } else {
            msg(ctx, "tags.already-granted");
        }
    }

    private void group(CommandContext ctx) {
        String action = arg(ctx, 1).toLowerCase(Locale.ROOT);
        switch (action) {
            case "create" -> {
                String group = arg(ctx, 2).toLowerCase(Locale.ROOT);
                if (!group.matches(ID_PATTERN)) {
                    msg(ctx, "tags.invalid-id");
                    return;
                }
                if (tags.groupExists(group)) {
                    msg(ctx, "tags.group-exists");
                    return;
                }
                tags.createGroup(group);
                msg(ctx, "tags.group-created", "group", group);
            }
            case "add", "remove" -> {
                String group = arg(ctx, 2).toLowerCase(Locale.ROOT);
                String id = arg(ctx, 3).toLowerCase(Locale.ROOT);
                if (!tags.groupExists(group)) {
                    msg(ctx, "tags.group-unknown");
                    return;
                }
                if (!tags.exists(id)) {
                    msg(ctx, "tags.unknown");
                    return;
                }
                boolean changed = action.equals("add") ? tags.addToGroup(group, id) : tags.removeFromGroup(group, id);
                msg(ctx, changed ? (action.equals("add") ? "tags.group-added" : "tags.group-removed") : "tags.no-change",
                        "group", group, "id", id);
            }
            case "grant" -> {
                OfflinePlayer target = known(ctx, arg(ctx, 2)).orElse(null);
                if (target == null) {
                    return;
                }
                String group = arg(ctx, 3).toLowerCase(Locale.ROOT);
                if (!tags.groupExists(group)) {
                    msg(ctx, "tags.group-unknown");
                    return;
                }
                int granted = 0;
                for (String id : tags.tagsInGroup(group)) {
                    if (tags.grant(target.getUniqueId(), id)) {
                        granted++;
                    }
                }
                msg(ctx, "tags.group-granted", "count", granted, "group", group, "player", target.getName());
                Player online = target.getPlayer();
                if (online != null && granted > 0) {
                    msg(online, "tags.received");
                }
            }
            default -> msg(ctx, "tags.usage");
        }
    }

    private static String unquote(String text) {
        String trimmed = text.trim();
        if (trimmed.length() >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            return trimmed.substring(1, trimmed.length() - 1);
        }
        return trimmed;
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        return switch (argCount(ctx)) {
            case 1 -> filter(List.of("create", "set", "remove", "grant", "revoke", "list", "group"), arg(ctx, 0));
            case 2 -> switch (sub) {
                case "set", "remove" -> filter(tags.ids(), arg(ctx, 1));
                case "grant", "revoke" -> onlineNames(arg(ctx, 1));
                case "group" -> filter(List.of("create", "add", "remove", "grant"), arg(ctx, 1));
                default -> List.of();
            };
            case 3 -> switch (sub) {
                case "grant", "revoke" -> filter(tags.ids(), arg(ctx, 2));
                case "group" -> arg(ctx, 1).equalsIgnoreCase("grant") ? onlineNames(arg(ctx, 2)) : filter(tags.groupIds(), arg(ctx, 2));
                default -> List.of();
            };
            case 4 -> sub.equals("group")
                    ? (arg(ctx, 1).equalsIgnoreCase("grant") ? filter(tags.groupIds(), arg(ctx, 3)) : filter(tags.ids(), arg(ctx, 3)))
                    : List.of();
            default -> List.of();
        };
    }
}
