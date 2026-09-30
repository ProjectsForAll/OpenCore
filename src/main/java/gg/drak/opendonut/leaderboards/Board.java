package gg.drak.opendonut.leaderboards;

import gg.drak.opendonut.progression.StarsFormula;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.Numbers;
import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

/** A ranked statistic: which stats column it sorts by and how its values read. */
@RequiredArgsConstructor
public enum Board {
    MONEY("money", Material.EMERALD, "#00FF00ᴍᴏɴᴇʏ"),
    SHARDS("shards", Material.AMETHYST_SHARD, "#A503FCѕʜᴀʀᴅѕ"),
    KILLS("kills", Material.DIAMOND_SWORD, "#FF0000ᴋɪʟʟѕ"),
    DEATHS("deaths", Material.SKELETON_SKULL, "#FC7703ᴅᴇᴀᴛʜѕ"),
    PLAYTIME("playtime", Material.CLOCK, "#FFE600ᴘʟᴀʏᴛɪᴍᴇ"),
    MOB_KILLS("mob_kills", Material.ZOMBIE_HEAD, "#00FC88ᴍᴏʙ ᴋɪʟʟѕ"),
    BLOCKS_BROKEN("blocks_broken", Material.DIAMOND_PICKAXE, "#38C1FCʙʟᴏᴄᴋѕ ʙʀᴏᴋᴇɴ"),
    BLOCKS_PLACED("blocks_placed", Material.GRASS_BLOCK, "#38C1FCʙʟᴏᴄᴋѕ ᴘʟᴀᴄᴇᴅ"),
    /** Ranked by total progression XP, shown as the star level it gives. */
    STARS("star_xp", Material.NETHER_STAR, "#FFD700ѕᴛᴀʀѕ");

    @Getter
    private final String column;
    @Getter
    private final Material icon;
    @Getter
    private final String title;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String format(double value) {
        return switch (this) {
            case MONEY -> Numbers.money(value);
            case SHARDS -> Numbers.compact(value);
            case PLAYTIME -> Durations.formatShort((long) value * 50L);
            case STARS -> "★ " + StarsFormula.starsFromTotalXp(value);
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
