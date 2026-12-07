package gg.drak.opencore.integration;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.PermissionHolder;
import net.luckperms.api.model.group.Group;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.Node;
import net.luckperms.api.node.NodeType;
import net.luckperms.api.node.types.InheritanceNode;
import net.luckperms.api.node.types.PermissionNode;

/** The only class that references LuckPerms' API. */
@UtilityClass
class LuckPermsHook {
    private static User user(UUID uuid) {
        try {
            return LuckPermsProvider.get().getUserManager().getUser(uuid);
        } catch (IllegalStateException exception) {
            return null;
        }
    }

    static String prefix(UUID uuid) {
        User user = user(uuid);
        String prefix = user == null ? null : user.getCachedData().getMetaData().getPrefix();
        return prefix == null ? "" : prefix;
    }

    static String suffix(UUID uuid) {
        User user = user(uuid);
        String suffix = user == null ? null : user.getCachedData().getMetaData().getSuffix();
        return suffix == null ? "" : suffix;
    }

    static String primaryGroup(UUID uuid) {
        User user = user(uuid);
        return user == null ? "" : user.getPrimaryGroup();
    }

    /** Whether the loaded user is in {@code group}, directly or through inheritance. */
    static boolean inGroup(UUID uuid, String group) {
        User user = user(uuid);
        return user != null && user.getInheritedGroups(user.getQueryOptions()).stream()
                .anyMatch(inherited -> inherited.getName().equalsIgnoreCase(group));
    }

    static void setGroup(UUID uuid, String group, boolean member) {
        LuckPermsProvider.get().getUserManager().modifyUser(uuid, user -> {
            InheritanceNode node = InheritanceNode.builder(group).build();
            if (member) {
                user.data().add(node);
            } else {
                user.data().remove(node);
            }
        });
    }

    /** Adds {@code group} to the player for {@code millis}, after which LuckPerms removes it. */
    static void addTemporaryGroup(UUID uuid, String group, long millis) {
        LuckPermsProvider.get().getUserManager().modifyUser(uuid, user ->
                user.data().add(InheritanceNode.builder(group).expiry(millis, TimeUnit.MILLISECONDS).build()));
    }

    static void subscribe(Object plugin, Consumer<UUID> listener) {
        LuckPerms api = LuckPermsProvider.get();
        api.getEventBus().subscribe(plugin, UserDataRecalculateEvent.class,
                event -> listener.accept(event.getUser().getUniqueId()));
    }

    /** The names of every group LuckPerms has loaded, sorted. */
    static List<String> groupNames() {
        return LuckPermsProvider.get().getGroupManager().getLoadedGroups().stream()
                .map(Group::getName).sorted().toList();
    }

    /**
     * Finds the group named {@code name}, or failing that the player, and snapshots the
     * permission nodes set on it directly without context. Completes with null when there
     * is neither.
     */
    static CompletableFuture<PermissionTarget> findTarget(String name) {
        LuckPerms api = LuckPermsProvider.get();
        return api.getGroupManager().loadGroup(name.toLowerCase(Locale.ROOT)).thenCompose(group -> {
            if (group.isPresent()) {
                Group found = group.get();
                return CompletableFuture.completedFuture(new PermissionTarget(
                        true, found.getName(), null, permissions(found)));
            }
            return api.getUserManager().lookupUniqueId(name).thenCompose(uuid -> uuid == null
                    ? CompletableFuture.<PermissionTarget>completedFuture(null)
                    : api.getUserManager().loadUser(uuid).thenApply(user -> new PermissionTarget(false,
                            user.getUsername() == null ? name : user.getUsername(), uuid, permissions(user))));
        });
    }

    /** The context-free permission nodes set directly on {@code holder}, keyed by lower-case node. */
    private static Map<String, Boolean> permissions(PermissionHolder holder) {
        Map<String, Boolean> out = new HashMap<>();
        for (PermissionNode node : holder.getNodes(NodeType.PERMISSION)) {
            if (node.getContexts().isEmpty() && !node.hasExpiry()) {
                out.put(node.getPermission().toLowerCase(Locale.ROOT), node.getValue());
            }
        }
        return out;
    }

    /**
     * Sets {@code permission} on the target to {@code value}, or unsets it when {@code value}
     * is null, then saves and tells other servers on the LuckPerms network.
     */
    static CompletableFuture<Void> setPermission(PermissionTarget target, String permission, Boolean value) {
        LuckPerms api = LuckPermsProvider.get();
        Consumer<PermissionHolder> change = holder -> {
            holder.data().clear(node -> node.getType() == NodeType.PERMISSION
                    && node.getKey().equalsIgnoreCase(permission) && node.getContexts().isEmpty() && !node.hasExpiry());
            if (value != null) {
                Node node = PermissionNode.builder(permission).value(value).build();
                holder.data().add(node);
            }
        };
        if (target.group()) {
            return api.getGroupManager().modifyGroup(target.name(), change::accept)
                    .thenRun(() -> api.getMessagingService().ifPresent(service -> service.pushUpdate()));
        }
        return api.getUserManager().modifyUser(target.uuid(), change::accept)
                .thenRun(() -> api.getMessagingService().ifPresent(service ->
                        api.getUserManager().loadUser(target.uuid()).thenAccept(service::pushUserUpdate)));
    }
}
