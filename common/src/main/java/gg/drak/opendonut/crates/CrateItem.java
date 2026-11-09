package gg.drak.opendonut.crates;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.sharded.ShardedItem;
import gg.drak.opendonut.util.Text;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

/**
 * One reward in a crate, bought for {@code price} of the crate type's currency. {@code custom}
 * names a {@link ShardedItem} and replaces {@code material}, with {@code level} for an enchant
 * book. A {@code display-name} of {@code "null"} (or none) and an empty {@code lore} leave the
 * item's own name and lore alone.
 */
record CrateItem(String key, Material material, ShardedItem custom, int level, int min, int max, long price,
                 String displayName, List<String> lore) {

    /** The reward, or null when it names neither a sharded item nor an item this server version has. */
    static CrateItem parse(String key, ConfigurationSection section, long defaultPrice) {
        ShardedItem custom = ShardedItem.byId(section.getString("custom"));
        Material material = Items.material(section.getString("material"), null);
        if (custom == null && material == null) {
            return null;
        }
        int min = Math.max(1, section.getInt("count.min", section.getInt("count", 1)));
        int max = Math.max(min, section.getInt("count.max", min));
        String name = section.getString("display-name");
        if (name != null && (name.isBlank() || name.equalsIgnoreCase("null"))) {
            name = null;
        }
        List<String> lore = section.getStringList("lore");
        return new CrateItem(key, material, custom, Math.max(1, section.getInt("level", 1)), min, max,
                Math.max(0, section.getLong("price", defaultPrice)), name, lore.isEmpty() ? null : lore);
    }

    int roll() {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    boolean inRange(int amount) {
        return amount >= min && amount <= max;
    }

    /** One of this item (amount 1), with the crate's colour filled into the name and lore. */
    ItemStack create(Crate crate) {
        ItemStack item = custom != null ? custom.create(level) : new ItemStack(material);
        if (displayName != null) {
            Compat.editMeta(item, meta -> meta.setDisplayName(Text.itemLegacy(crate.colored(displayName))));
        }
        if (lore != null) {
            Compat.editMeta(item, meta -> meta.setLore(Text.itemLegacyLines(lore.stream().map(crate::colored).toList())));
        }
        return item;
    }
}
