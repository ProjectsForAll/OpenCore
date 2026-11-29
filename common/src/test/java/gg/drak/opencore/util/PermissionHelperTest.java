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
            Map.entry("donutrtp.use", "opencore.rtp.use"),
            Map.entry("donutback.use.death", "opencore.back.use.death"),
            Map.entry("donutcredits.admin", "opencore.credits.admin"),
            Map.entry("donutitems.rename.color.hex", "opencore.items.rename.color.hex"),
            Map.entry("donuttags.tag.vip", "opencore.tags.tag.vip"),
            Map.entry("donutalias.use.discord", "opencore.alias.use.discord"),
            Map.entry("donutcc.live.streamer", "opencore.cc.live.streamer"),
            Map.entry("donutlobby.doublejump.max.3", "opencore.lobby.doublejump.max.3"),
            Map.entry("donutpunishments.unban", "opencore.punishments.unban"),
            Map.entry("donutinvs.restore", "opencore.invs.restore"),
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
        withRegistry(Map.of("opencore.rtp.use", PermissionDefault.TRUE), () -> {
            Permissible denied = permissible(Map.of("opencore.rtp.use", true, "donutrtp.use", false), false);
            assertFalse(PermissionHelper.has(denied, "opencore.rtp.use"));
            Permissible plain = permissible(Map.of("opencore.rtp.use", true), false);
            assertTrue(PermissionHelper.has(plain, "opencore.rtp.use"));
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
