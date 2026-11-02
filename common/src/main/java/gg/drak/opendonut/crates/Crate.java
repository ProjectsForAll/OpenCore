package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;
import org.bukkit.configuration.ConfigurationSection;

/**
 * A crate from {@code crates.yml}. {@code <color>} in any of its text is replaced with
 * the crate's {@code color}.
 */
record Crate(String id, boolean enabled, boolean hologram, CrateType type, String color, String displayName,
             List<String> hologramLines, List<CrateItem> items) {

    /** The crate, or null without a valid type; {@code defaultPrice} is per type, for rewards without a {@code price}. */
    static Crate parse(String id, ConfigurationSection section, ToLongFunction<CrateType> defaultPrice) {
        CrateType type = CrateType.byName(section.getString("type"));
        if (type == null) {
            return null;
        }
        List<CrateItem> items = new ArrayList<>();
        ConfigurationSection itemSection = section.getConfigurationSection("items");
        if (itemSection != null) {
            for (String key : itemSection.getKeys(false)) {
                ConfigurationSection item = itemSection.getConfigurationSection(key);
                if (item == null) {
                    continue;
                }
                CrateItem parsed = CrateItem.parse(key, item, defaultPrice.applyAsLong(type));
                if (parsed == null) {
                    // Items newer than the server (such as 26.3's on a 26.2 server) are left out, not sold as stone.
                    OpenDonut.getInstance().logWarning("crates.yml: reward '" + key + "' in crate '" + id
                            + "' is not a sharded item or an item on this server version; skipped.");
                    continue;
                }
                items.add(parsed);
            }
        }
        return new Crate(id, section.getBoolean("enabled", true), section.getBoolean("hologram", true), type,
                section.getString("color", "#FFFFFF"), section.getString("display-name", id),
                List.copyOf(section.getStringList("hologram-lines")), List.copyOf(items));
    }

    String colored(String text) {
        return text == null ? "" : text.replace("<color>", color);
    }

    CrateItem item(String key) {
        for (CrateItem item : items) {
            if (item.key().equals(key)) {
                return item;
            }
        }
        return null;
    }
}
