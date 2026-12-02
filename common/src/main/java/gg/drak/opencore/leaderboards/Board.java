package gg.drak.opencore.leaderboards;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.Numbers;
import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

/**
 * A ranked statistic: which stats column it sorts by and how its values read. An external
 * board is ranked by a feature outside the stats module, and exists only once that feature
 * registers a {@link LeaderboardsModule.Source} for it.
 */
@RequiredArgsConstructor
public enum Board {
    MONEY("money", Material.EMERALD, "&#00FF00ᴍᴏɴᴇʏ"),
    SHARDS("shards", Material.AMETHYST_SHARD, "&#A503FCѕʜᴀʀᴅѕ"),
    /** Ranked from the gems balance store; shown only while the gems module runs. */
    GEMS("gems", Material.EMERALD_BLOCK, "&#00FFAAɢᴇᴍѕ"),
    /** Ranked from the credits balance store; shown only while the credits module runs. */
    CREDITS("credits", Material.SUNFLOWER, "&#FFAA00ᴄʀᴇᴅɪᴛѕ"),
    KILLS("kills", Material.DIAMOND_SWORD, "&#FF0000ᴋɪʟʟѕ"),
    DEATHS("deaths", Material.SKELETON_SKULL, "&#FC7703ᴅᴇᴀᴛʜѕ"),
    PLAYTIME("playtime", Material.CLOCK, "&#FFE600ᴘʟᴀʏᴛɪᴍᴇ"),
    MOB_KILLS("mob_kills", Material.ZOMBIE_HEAD, "&#00FC88ᴍᴏʙ ᴋɪʟʟѕ"),
    FFA_KILLS("ffa_kills", Material.IRON_SWORD, "&#FF5555ꜰꜰᴀ ᴋɪʟʟѕ"),
    BLOCKS_BROKEN("blocks_broken", Material.DIAMOND_PICKAXE, "&#38C1FCʙʟᴏᴄᴋѕ ʙʀᴏᴋᴇɴ"),
    BLOCKS_PLACED("blocks_placed", Material.GRASS_BLOCK, "&#38C1FCʙʟᴏᴄᴋѕ ᴘʟᴀᴄᴇᴅ"),
    /** Ranked by total progression XP, shown as the star level it gives. */
    STARS("star_xp", Material.NETHER_STAR, "&#FFD700ѕᴛᴀʀѕ", true);

    @Getter
    private final String column;
    @Getter
    private final Material icon;
    private final String title;
    @Getter
    private final boolean external;

    Board(String column, Material icon, String title) {
        this(column, icon, title, false);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The title in {@code messages.yml} under {@code menus.leaderboards.boards}, else the built-in one. */
    public String getTitle() {
        String configured = Lang.text("menus.leaderboards.boards." + id());
        return configured.isEmpty() ? title : configured;
    }

    public String format(double value) {
        if (external) {
            LeaderboardsModule.Source source = OpenCore.getInstance().getLeaderboards().source(this);
            if (source != null) {
                return source.format(value);
            }
        }
        return switch (this) {
            case MONEY -> Numbers.money(value);
            case SHARDS, GEMS, CREDITS -> Numbers.compact(value);
            case PLAYTIME -> Durations.formatShort((long) value * 50L);
            default -> Numbers.grouped((long) value);
        };
    }

    public static Board byId(String id) {
        if (id == null) {
            return null;
        }
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
