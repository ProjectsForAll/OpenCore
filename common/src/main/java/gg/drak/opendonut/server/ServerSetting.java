package gg.drak.opendonut.server;

import gg.drak.opendonut.config.Lang;
import gg.drak.opendonut.rules.Rule;
import org.bukkit.Material;

/**
 * A server-wide setting in {@code /serversettings}. Rule settings and stored switches are
 * kept in the {@code server_settings} table; {@link #WHITELIST} is the server's own
 * whitelist and {@link #MAINTENANCE} lives in {@code maintenance.yml}.
 *
 * <p>A stored switch belongs to a feature only some editions have, so it is listed only
 * once that edition offers it through {@link ServerSettingsModule#offer(ServerSetting)}.
 */
public enum ServerSetting {
    ALLOW_TRAMPLE("allow-trample", Material.FARMLAND, Rule.DENY, "Trampling farmland"),
    WITHER_TOGGLE("wither-toggle", Material.WITHER_SKELETON_SKULL, Rule.UNSET, "Building withers"),
    TNT_BLOCK_DAMAGE("tnt-block-damage", Material.TNT, Rule.UNSET, "TNT breaking blocks"),
    TNT_ENTITY_DAMAGE("tnt-entity-damage", Material.TNT, Rule.UNSET, "TNT hurting players and mobs"),
    CRYSTAL_BLOCK_DAMAGE("crystal-block-damage", Material.END_CRYSTAL, Rule.UNSET, "End crystals breaking blocks"),
    CRYSTAL_ENTITY_DAMAGE("crystal-entity-damage", Material.END_CRYSTAL, Rule.UNSET, "End crystals hurting players and mobs"),
    BED_BLOCK_DAMAGE("bed-block-damage", Material.RED_BED, Rule.UNSET, "Exploding beds breaking blocks"),
    BED_ENTITY_DAMAGE("bed-entity-damage", Material.RED_BED, Rule.UNSET, "Exploding beds hurting players and mobs"),
    ANCHOR_BLOCK_DAMAGE("anchor-block-damage", Material.RESPAWN_ANCHOR, Rule.UNSET, "Respawn anchors breaking blocks"),
    ANCHOR_ENTITY_DAMAGE("anchor-entity-damage", Material.RESPAWN_ANCHOR, Rule.UNSET, "Respawn anchors hurting players and mobs"),
    LIGHT_FIRE_NEAR_PLAYERS("light-fire-near-players", Material.FLINT_AND_STEEL, Rule.UNSET,
            "Lighting fire within 2 blocks of another player"),
    WHITELIST("whitelist", Material.PAPER, null, "The server whitelist"),
    MAINTENANCE("maintenance", Material.BARRIER, null, "Maintenance mode"),
    PROGRESSION_SYNC_STATS("progression-sync-stats", Material.NETHER_STAR, true,
            "Progression counts players' vanilla statistics"),
    COLLECTIONS_SYNC_STATS("collections-sync-stats", Material.BOOKSHELF, true,
            "Collections count players' vanilla statistics"),
    SLAYER_SYNC_STATS("slayer-sync-stats", Material.IRON_SWORD, true,
            "Slayer counts players' vanilla kill statistics");

    private final String key;
    private final Material icon;
    /** The default for an allow/deny/unset setting; null for an on/off one. */
    private final Rule defaultRule;
    private final String description;
    /** The default of a stored switch; null for every other kind. */
    private final Boolean defaultOn;

    ServerSetting(String key, Material icon, Rule defaultRule, String description) {
        this.key = key;
        this.icon = icon;
        this.defaultRule = defaultRule;
        this.description = description;
        this.defaultOn = null;
    }

    ServerSetting(String key, Material icon, boolean defaultOn, String description) {
        this.key = key;
        this.icon = icon;
        this.defaultRule = null;
        this.description = description;
        this.defaultOn = defaultOn;
    }

    public String key() {
        return key;
    }

    public Material icon() {
        return icon;
    }

    public Rule defaultRule() {
        return defaultRule;
    }

    /** The text in {@code messages.yml} under {@code menus.server-settings.descriptions}, else the built-in one. */
    public String description() {
        String configured = Lang.text("menus.server-settings.descriptions." + key);
        return configured.isEmpty() ? description : configured;
    }

    public boolean isRule() {
        return defaultRule != null;
    }

    /** Whether this is an on/off switch kept in the {@code server_settings} table. */
    public boolean isStored() {
        return defaultOn != null;
    }

    public boolean defaultOn() {
        return Boolean.TRUE.equals(defaultOn);
    }
}
