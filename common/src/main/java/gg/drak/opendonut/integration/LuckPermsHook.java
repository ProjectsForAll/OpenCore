package gg.drak.opendonut.integration;

import java.util.UUID;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.event.user.UserDataRecalculateEvent;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.types.InheritanceNode;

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

    static void subscribe(Object plugin, Consumer<UUID> listener) {
        LuckPerms api = LuckPermsProvider.get();
        api.getEventBus().subscribe(plugin, UserDataRecalculateEvent.class,
                event -> listener.accept(event.getUser().getUniqueId()));
    }
}
