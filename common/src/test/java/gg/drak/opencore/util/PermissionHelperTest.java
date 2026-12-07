package gg.drak.opencore.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.bukkit.permissions.Permissible;
import org.bukkit.permissions.PermissionDefault;
import org.junit.jupiter.api.Test;

class PermissionHelperTest {
    /** Former nodes the plugin shipped with, and their {@code opencore} names. */
    private static final Map<String, String> FORMER = Map.ofEntries(
            Map.entry("donutsmpcore.staff.tp", "opencore.staff.tp"),
            Map.entry("donutsmpcore.orders.limit.5", "opencore.orders.limit.5"),
            Map.entry("donutcore.admin", "opencore.admin"),
            Map.entry("opendonut.crates.admin", "opencore.crates.admin"),
            Map.entry("donuthomes.5", "opencore.homes.5"),
            Map.entry("donuthomes.unlimited", "opencore.homes.unlimited"),
            Map.entry("donutrtp.use", "opencore.commands.rtp.default"),
            Map.entry("donutback.use.death", "opencore.commands.dback.default"),
            Map.entry("donutcredits.admin", "opencore.credits.admin"),
            Map.entry("donutitems.rename.color.hex", "opencore.commands.rename.color.hex"),
            Map.entry("donuttags.tag.vip", "opencore.tags.tag.vip"),
            Map.entry("donutalias.use.discord", "opencore.alias.use.discord"),
            Map.entry("donutcc.live.streamer", "opencore.commands.streamer.default"),
            Map.entry("donutlobby.doublejump.max.3", "opencore.lobby.doublejump.max.3"),
            Map.entry("donutpunishments.unban", "opencore.commands.unban.default"),
            Map.entry("donutinvs.restore", "opencore.commands.donutinvs.default"),
            Map.entry("donutitems.enchant", "opencore.commands.enchant.default"),
            Map.entry("opencore.back.teleportothers", "opencore.commands.back.others.teleport"),
            Map.entry("opencore.permissions.view", "opencore.commands.admin.permissions.default"),
            Map.entry("opencore.commands.admin.gui", "opencore.commands.admin.permissions.gui"),
            Map.entry("opencore.items.enchant.sharpness", "opencore.commands.enchant.sharpness"),
            Map.entry("opencore.staff.invsee.edit", "opencore.commands.invsee.edit"),
            Map.entry("donuthomes.*", "opencore.homes.*"),
            Map.entry("donutsmpcore.*", "opencore.*"));

    @Test
    void formerNamesTranslate() {
        FORMER.forEach((former, modern) -> assertEquals(modern, PermissionHelper.modern(former), former));
    }

    @Test
    void formerNamesRoundTrip() {
        FORMER.forEach((former, modern) ->
                assertTrue(PermissionHelper.legacy(modern).contains(former), modern + " -> " + PermissionHelper.legacy(modern)));
    }

    @Test
    void distinctFormerNodesNeverCollide() {
        Map<String, String> seen = new HashMap<>();
        FORMER.forEach((former, modern) -> {
            String other = seen.put(modern, former);
            assertTrue(other == null, former + " and " + other + " both map to " + modern);
        });
    }

    @Test
    void modernAndForeignNodesAreLeftAlone() {
        assertEquals("opencore.staff.tp", PermissionHelper.modern("OpenCore.Staff.TP"));
        assertEquals("luckperms.user.info", PermissionHelper.modern("luckperms.user.info"));
        assertEquals("donutsmp.other", PermissionHelper.modern("donutsmp.other"));
        assertFalse(PermissionHelper.isOwn("essentials.fly"));
        assertTrue(PermissionHelper.legacy("essentials.fly").isEmpty());
    }

    @Test
    void equivalentsListModernNameFirst() {
        List<String> names = PermissionHelper.equivalents("donuthomes.others");
        assertEquals("opencore.homes.others", names.get(0));
        assertTrue(names.contains("donuthomes.others"));
        assertTrue(names.contains("donutsmpcore.homes.others"));
    }

    @Test
    void formerGrantCounts() {
        Permissible who = permissible(Map.of("donuthomes.others", true), false);
        assertTrue(PermissionHelper.has(who, "opencore.homes.others"));
        assertTrue(PermissionHelper.has(who, "donuthomes.others"));
    }

    @Test
    void modernSettingWinsOverFormer() {
        Permissible who = permissible(Map.of("opencore.staff.tp", false, "donutsmpcore.staff.tp", true), false);
        assertFalse(PermissionHelper.has(who, "opencore.staff.tp"));
    }

    @Test
    void formerDenialCountsWhenModernIsUnset() {
        Permissible who = permissible(Map.of("donutsmpcore.staff.tp", false), true);
        assertFalse(PermissionHelper.has(who, "opencore.staff.tp"));
    }

    @Test
    void unsetFormerNodeDoesNotGrantOperators() {
        // An operator with nothing set: the modern node's default decides, which the fake
        // reports as false, as for a default: false node. The unregistered former node,
        // which Bukkit would answer true for an operator, is not consulted.
        Permissible op = permissible(Map.of(), true, Set.of("opencore.admin"));
        assertFalse(PermissionHelper.has(op, "opencore.admin"));
    }

    @Test
    void formerDenialTurnsOffADefaultGrant() {
        // Bukkit reports a default: true node as set and granted for everyone.
        withRegistry(Map.of("opencore.commands.rtp.default", PermissionDefault.TRUE), () -> {
            Permissible denied = permissible(Map.of("opencore.commands.rtp.default", true, "donutrtp.use", false), false);
            assertFalse(PermissionHelper.has(denied, "opencore.commands.rtp.default"));
            Permissible deniedEarlier = permissible(Map.of("opencore.commands.rtp.default", true, "opencore.rtp.use", false), false);
            assertFalse(PermissionHelper.has(deniedEarlier, "opencore.commands.rtp.default"));
            Permissible plain = permissible(Map.of("opencore.commands.rtp.default", true), false);
            assertTrue(PermissionHelper.has(plain, "opencore.commands.rtp.default"));
        });
    }

    @Test
    void formerDenialLeavesANonDefaultGrantAlone() {
        withRegistry(Map.of("opencore.staff.tp", PermissionDefault.FALSE), () -> {
            Permissible who = permissible(Map.of("opencore.staff.tp", true, "donutsmpcore.staff.tp", false), false);
            assertTrue(PermissionHelper.has(who, "opencore.staff.tp"));
        });
    }

    @Test
    void isSetSeesFormerNames() {
        Permissible who = permissible(Map.of("donutitems.enchant.sharpness", false), false);
        assertTrue(PermissionHelper.isSet(who, "opencore.items.enchant.sharpness"));
        assertFalse(PermissionHelper.isSet(who, "opencore.items.enchant.unbreaking"));
    }

    @Test
    void earlierOpencoreNameCounts() {
        Permissible granted = permissible(Map.of("opencore.rtp.use", true), false);
        assertTrue(PermissionHelper.has(granted, "opencore.commands.rtp.default"));
        Permissible denied = permissible(Map.of("opencore.staff.tp", false), true);
        assertFalse(PermissionHelper.has(denied, "opencore.commands.tpo.default"));
        assertEquals("opencore.rtp.use", PermissionHelper.legacy("opencore.commands.rtp.default").get(0));
        assertTrue(PermissionHelper.legacy("opencore.commands.rtp.default").contains("donutrtp.use"));
    }

    @Test
    void sharedEarlierNameCountsForEveryCurrentNode() {
        Permissible who = permissible(Map.of("opencore.workbench", false), true);
        assertFalse(PermissionHelper.has(who, "opencore.commands.anvil.default"));
        assertFalse(PermissionHelper.has(who, "opencore.commands.workbench.default"));
        Permissible admin = permissible(Map.of("donutcore.admin", true), false);
        assertTrue(PermissionHelper.has(admin, "opencore.commands.eco.default"));
        assertTrue(PermissionHelper.has(admin, "opencore.commands.leaderboard.admin"));
        // No single current node replaces a shared earlier name, so it is left as it is.
        assertEquals("opencore.workbench", PermissionHelper.modern("opencore.workbench"));
        assertEquals("opencore.homes.others", PermissionHelper.modern("opencore.homes.others"));
    }

    @Test
    void earlierNamesNeverNameACurrentNode() {
        for (String before : PermissionHelper.RENAMED.values()) {
            assertFalse(PermissionHelper.RENAMED.containsKey(before), before);
            assertTrue(PermissionHelper.earlier(before) == null, before + " looks like a renamed node");
        }
        for (String now : PermissionHelper.RENAMED.keySet()) {
            assertEquals("opencore." + now, PermissionHelper.modern("opencore." + now), now);
        }
    }

    @Test
    void unchangedNodesHaveNoEarlierName() {
        assertEquals("opencore.homes.5", PermissionHelper.modern("opencore.homes.5"));
        assertEquals("donuthomes.5", PermissionHelper.legacy("opencore.homes.5").get(0));
        assertEquals("opencore.rtp.bypass-cooldown", PermissionHelper.modern("donutrtp.bypass-cooldown"));
    }

    private static void withRegistry(Map<String, PermissionDefault> defaults, Runnable test) {
        Function<String, PermissionDefault> previous = PermissionHelper.defaults;
        PermissionHelper.defaults = defaults::get;
        try {
            test.run();
        } finally {
            PermissionHelper.defaults = previous;
        }
    }

    private static Permissible permissible(Map<String, Boolean> set, boolean op) {
        return permissible(set, op, Set.of());
    }

    /**
     * A permissible whose explicitly set nodes are {@code set}. Unset nodes answer like
     * Bukkit's unregistered ones ({@code op}), except {@code defaultFalse}, which answer false.
     */
    private static Permissible permissible(Map<String, Boolean> set, boolean op, Set<String> defaultFalse) {
        Set<String> denied = new HashSet<>(defaultFalse);
        return (Permissible) Proxy.newProxyInstance(Permissible.class.getClassLoader(), new Class<?>[]{Permissible.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "isPermissionSet" -> set.containsKey(args[0].toString());
                    case "hasPermission" -> {
                        String node = args[0].toString();
                        yield set.containsKey(node) ? set.get(node) : !denied.contains(node) && op;
                    }
                    case "isOp" -> op;
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }
}
