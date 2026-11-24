package gg.drak.opendonut.server;

import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.rules.Rule;
import gg.drak.opendonut.toggles.WitherStructure;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityDamageByBlockEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.player.PlayerInteractEvent;

/**
 * The server-wide settings in {@code /serversettings}.
 *
 * <p>Each allow/deny/unset setting follows {@link Rule}: deny blocks, allow overrides a
 * block from a plugin that ran earlier, unset leaves vanilla and other plugins alone. The
 * block and entity halves of an explosion setting are separate: denying only one keeps
 * the other, and denying both stops the explosion. Listeners run at HIGH, ahead of the
 * essentials edition's {@code /withertoggle} and {@code /explosiontoggle}, so those still
 * block even when a setting here allows.
 */
public final class ServerSettingsModule implements Module, Listener {
    private static final int FIRE_RADIUS = 2;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<ServerSetting, Rule> rules = new EnumMap<>(ServerSetting.class);
    private final Map<ServerSetting, Boolean> switches = new EnumMap<>(ServerSetting.class);
    /** Stored switches this edition has a feature for; every other setting is always listed. */
    private final Set<ServerSetting> offered = EnumSet.noneOf(ServerSetting.class);
    private String table;

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        table = db.table("server_settings");
        db.schema("CREATE TABLE IF NOT EXISTS " + table + " (setting_key VARCHAR(64) NOT NULL PRIMARY KEY, "
                + "setting_value VARCHAR(32) NOT NULL)");
        load();
        plugin.registerListener(this);
    }

    @Override
    public void reloadStoredData() {
        load();
    }

    private void load() {
        Map<ServerSetting, Rule> loaded = new EnumMap<>(ServerSetting.class);
        Map<ServerSetting, Boolean> loadedSwitches = new EnumMap<>(ServerSetting.class);
        try {
            plugin.getDatabase().query("SELECT setting_key, setting_value FROM " + table, row -> {
                for (ServerSetting setting : ServerSetting.values()) {
                    if (!setting.key().equals(row.getString(1))) {
                        continue;
                    }
                    Rule rule = Rule.parse(row.getString(2));
                    if (setting.isRule() && rule != null) {
                        loaded.put(setting, rule);
                    } else if (setting.isStored()) {
                        loadedSwitches.put(setting, "on".equalsIgnoreCase(row.getString(2)));
                    }
                }
                return null;
            });
        } catch (RuntimeException exception) {
            plugin.logSevere("Could not load server settings", exception);
        }
        synchronized (rules) {
            rules.clear();
            rules.putAll(loaded);
            switches.clear();
            switches.putAll(loadedSwitches);
        }
    }

    /** Lists a stored switch in {@code /serversettings}; editions call this for their features. */
    public void offer(ServerSetting setting) {
        synchronized (rules) {
            offered.add(setting);
        }
    }

    /** The settings {@code /serversettings} shows, in declaration order. */
    public List<ServerSetting> listed() {
        synchronized (rules) {
            return Arrays.stream(ServerSetting.values()).filter(setting -> !setting.isStored() || offered.contains(setting)).toList();
        }
    }

    public Rule rule(ServerSetting setting) {
        synchronized (rules) {
            return rules.getOrDefault(setting, setting.defaultRule());
        }
    }

    public void setRule(ServerSetting setting, Rule rule) {
        synchronized (rules) {
            rules.put(setting, rule);
        }
        Database db = plugin.getDatabase();
        db.run(() -> db.update(db.upsert(table, new String[]{"setting_key"}, new String[]{"setting_value"}),
                setting.key(), rule.code()));
    }

    /** The current value of an on/off setting. */
    public boolean enabled(ServerSetting setting) {
        return switch (setting) {
            case WHITELIST -> Bukkit.hasWhitelist();
            case MAINTENANCE -> plugin.getMaintenance().isEnabled();
            default -> {
                synchronized (rules) {
                    yield setting.isStored() && switches.getOrDefault(setting, setting.defaultOn());
                }
            }
        };
    }

    /** Switches an on/off setting; turning maintenance on kicks everyone it doesn't allow. */
    public void setEnabled(ServerSetting setting, boolean on) {
        switch (setting) {
            case WHITELIST -> Bukkit.setWhitelist(on);
            case MAINTENANCE -> plugin.getMaintenance().setEnabled(on, null);
            default -> {
                if (setting.isStored()) {
                    synchronized (rules) {
                        switches.put(setting, on);
                    }
                    Database db = plugin.getDatabase();
                    db.run(() -> db.update(db.upsert(table, new String[]{"setting_key"}, new String[]{"setting_value"}),
                            setting.key(), on ? "on" : "off"));
                }
            }
        }
    }

    // ---- trampling -----------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onTrample(EntityChangeBlockEvent event) {
        if (event.getBlock().getType() == Material.FARMLAND && event.getTo() == Material.DIRT) {
            rule(ServerSetting.ALLOW_TRAMPLE).apply(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    @SuppressWarnings("deprecation")
    public void onPlayerTrample(PlayerInteractEvent event) {
        if (event.getAction() == Action.PHYSICAL && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.FARMLAND) {
            rule(ServerSetting.ALLOW_TRAMPLE).apply(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onMobTrample(EntityInteractEvent event) {
        if (event.getBlock().getType() == Material.FARMLAND) {
            rule(ServerSetting.ALLOW_TRAMPLE).apply(event);
        }
    }

    // ---- withers -------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onWitherBuild(BlockPlaceEvent event) {
        if (rule(ServerSetting.WITHER_TOGGLE) != Rule.DENY || !WitherStructure.isWitherPart(event.getBlockPlaced().getType())
                || !WitherStructure.isCompleteNear(event.getBlockPlaced())) {
            return;
        }
        event.setCancelled(true);
        plugin.getMessages().send(event.getPlayer(), "server-settings.wither-blocked");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onWitherSpawn(CreatureSpawnEvent event) {
        if (event.getEntityType() == EntityType.WITHER && event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.BUILD_WITHER) {
            rule(ServerSetting.WITHER_TOGGLE).apply(event);
        }
    }

    // ---- explosions ----------------------------------------------------------------------

    private enum Source {
        TNT(ServerSetting.TNT_BLOCK_DAMAGE, ServerSetting.TNT_ENTITY_DAMAGE),
        CRYSTAL(ServerSetting.CRYSTAL_BLOCK_DAMAGE, ServerSetting.CRYSTAL_ENTITY_DAMAGE),
        BED(ServerSetting.BED_BLOCK_DAMAGE, ServerSetting.BED_ENTITY_DAMAGE),
        ANCHOR(ServerSetting.ANCHOR_BLOCK_DAMAGE, ServerSetting.ANCHOR_ENTITY_DAMAGE);

        private final ServerSetting blocks;
        private final ServerSetting entities;

        Source(ServerSetting blocks, ServerSetting entities) {
            this.blocks = blocks;
            this.entities = entities;
        }

        static Source of(Entity entity) {
            if (entity instanceof TNTPrimed || entity instanceof ExplosiveMinecart) {
                return TNT;
            }
            return entity instanceof EnderCrystal ? CRYSTAL : null;
        }

        static Source of(BlockState state) {
            if (state == null) {
                return null;
            }
            if (Tag.BEDS.isTagged(state.getType())) {
                return BED;
            }
            return state.getType() == Material.RESPAWN_ANCHOR ? ANCHOR : null;
        }
    }

    private boolean deniesBoth(Source source) {
        return rule(source.blocks) == Rule.DENY && rule(source.entities) == Rule.DENY;
    }

    /** Applies the block half of {@code source} to an explosion and its block list. */
    private void explosion(Source source, Cancellable event, java.util.List<Block> blocks, Location location) {
        if (Integrations.inDuelArena(location)) {
            // OpenDuels kits fight with crystals, beds, anchors and TNT, and arenas restore their blocks.
            return;
        }
        if (deniesBoth(source)) {
            event.setCancelled(true);
            blocks.clear();
            return;
        }
        Rule rule = rule(source.blocks);
        if (rule == Rule.DENY) {
            blocks.clear();
        } else if (rule == Rule.ALLOW) {
            event.setCancelled(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrime(ExplosionPrimeEvent event) {
        Source source = Source.of(event.getEntity());
        if (source != null && deniesBoth(source) && !Integrations.inDuelArena(event.getEntity().getLocation())) {
            event.setCancelled(true);
            // A cancelled prime leaves the primed TNT behind, still live.
            event.getEntity().remove();
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityExplode(EntityExplodeEvent event) {
        Source source = Source.of(event.getEntity());
        if (source != null) {
            explosion(source, event, event.blockList(), event.getLocation());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockExplode(BlockExplodeEvent event) {
        Source source = Source.of(explodedState(event));
        if (source != null) {
            explosion(source, event, event.blockList(), event.getBlock().getLocation());
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        Source source = Source.of(event.getDamager());
        if (source != null && !duelFighter(event.getEntity())) {
            rule(source.entities).apply(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockDamage(EntityDamageByBlockEvent event) {
        Source source = Source.of(damagerState(event));
        if (source != null && !duelFighter(event.getEntity())) {
            rule(source.entities).apply(event);
        }
    }

    private static boolean duelFighter(Entity entity) {
        return entity instanceof Player player && Integrations.inDuelMatch(player);
    }

    /**
     * The block that exploded, as it was before it turned to air. Servers before 1.20.4
     * cannot tell, so bed and respawn anchor explosions there fall under no rule.
     */
    private static BlockState explodedState(BlockExplodeEvent event) {
        Object state = Compat.call(event, "getExplodedBlockState");
        return state instanceof BlockState blockState ? blockState : null;
    }

    private static BlockState damagerState(EntityDamageByBlockEvent event) {
        Object state = Compat.call(event, "getDamagerBlockState");
        if (state instanceof BlockState blockState) {
            return blockState;
        }
        return state == Compat.MISSING && event.getDamager() != null ? event.getDamager().getState() : null;
    }

    // ---- fire ----------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.HIGH)
    public void onIgnite(BlockIgniteEvent event) {
        Player igniter = event.getPlayer();
        Rule rule = rule(ServerSetting.LIGHT_FIRE_NEAR_PLAYERS);
        if (igniter == null || rule == Rule.UNSET || !nearOtherPlayer(event.getBlock(), igniter)) {
            return;
        }
        rule.apply(event);
        if (rule == Rule.DENY) {
            plugin.getMessages().send(igniter, "server-settings.fire-blocked");
        }
    }

    private static boolean nearOtherPlayer(Block block, Player igniter) {
        for (Player other : block.getWorld().getPlayers()) {
            if (other.equals(igniter) || other.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            Location at = other.getLocation();
            if (Math.abs(at.getBlockX() - block.getX()) <= FIRE_RADIUS && Math.abs(at.getBlockY() - block.getY()) <= FIRE_RADIUS
                    && Math.abs(at.getBlockZ() - block.getZ()) <= FIRE_RADIUS) {
                return true;
            }
        }
        return false;
    }
}
