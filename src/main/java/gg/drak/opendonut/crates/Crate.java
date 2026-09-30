package gg.drak.opendonut.crates;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/**
 * A crate from {@code crates.yml}. {@code <color>} in any of its text is replaced with
 * the crate's {@code color}.
 */
record Crate(String id, boolean enabled, boolean hologram, CrateType type, String color, String displayName,
             List<String> lore, List<CrateItem> items) {

    static Crate parse(String id, ConfigurationSection section) {
        CrateType type = CrateType.byName(section.getString("type"));
        if (type == null) {
            return null;
        }
        List<CrateItem> items = new ArrayList<>();
        ConfigurationSection itemSection = section.getConfigurationSection("items");
        if (itemSection != null) {
            for (String key : itemSection.getKeys(false)) {
                ConfigurationSection item = itemSection.getConfigurationSection(key);
                if (item != null) {
                    items.add(CrateItem.parse(key, item));
                }
            }
        }
        return new Crate(id, section.getBoolean("enabled", true), section.getBoolean("hologram", true), type,
                section.getString("color", "#FFFFFF"), section.getString("display-name", id), section.getStringList("lore"),
                List.copyOf(items));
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
