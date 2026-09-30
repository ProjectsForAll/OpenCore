package gg.drak.opendonut.sharded;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Text;
import java.util.List;
import java.util.Locale;
import lombok.Getter;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * The sharded items handed out by the shard crates. Each is tagged with its id under
 * {@link #KEY}, so it is recognised no matter how it is renamed or enchanted. The label is
 * set as the item name (not a custom display name), so an anvil rename stays on top of it
 * and survives a healplate being stripped.
 */
public enum ShardedItem {
    VEINMINER_BOOK(Material.ENCHANTED_BOOK, ShardedItem.TOOL_COLOR + "Veinminer Book", List.of(
            "#AAAAAADrag onto an axe, pickaxe, shears,",
            "#AAAAAAshovel or hoe to apply it.",
            "",
            "#FFFFFFMines a whole vein at once:",
            "#AAAAAA• Logs (axe): up to #FFFFFF128",
            "#AAAAAA• Ores (pickaxe): up to #FFFFFF64",
            "#AAAAAA• Leaves (shears): up to #FFFFFF64",
            "#AAAAAA• Dirt, sand, gravel, clay (shovel): up to #FFFFFF16",
            "#AAAAAA• Grown crops (hoe): up to #FFFFFF25",
            "",
            "#AAAAAAWears off after " + ShardedItem.TOOL_COLOR + "%uses% #AAAAAAblocks.")),
    REPLANTING_BOOK(Material.ENCHANTED_BOOK, ShardedItem.TOOL_COLOR + "Replanting Book", List.of(
            "#AAAAAADrag onto a hoe to apply it.",
            "",
            "#FFFFFFCrops you break are replanted",
            "#FFFFFFautomatically, using one seed.",
            "",
            "#AAAAAANever wears off.")),
    BORE_PICKAXE(Material.NETHERITE_PICKAXE, ShardedItem.TOOL_COLOR + "Bore Pickaxe", List.of(
            "#FFFFFFBreaks a #AAAAAA3x3 #FFFFFFarea facing you.")),
    BORE_SHOVEL(Material.NETHERITE_SHOVEL, ShardedItem.TOOL_COLOR + "Bore Shovel", List.of(
            "#FFFFFFDigs a #AAAAAA3x3 #FFFFFFarea facing you.")),
    HEALPLATE_HELMET(Material.NETHERITE_HELMET, ShardedItem.ARMOR_COLOR + "Healplate Helmet", Healplate.LORE),
    HEALPLATE_CHESTPLATE(Material.NETHERITE_CHESTPLATE, ShardedItem.ARMOR_COLOR + "Healplate Chestplate", Healplate.LORE),
    HEALPLATE_LEGGINGS(Material.NETHERITE_LEGGINGS, ShardedItem.ARMOR_COLOR + "Healplate Leggings", Healplate.LORE),
    HEALPLATE_BOOTS(Material.NETHERITE_BOOTS, ShardedItem.ARMOR_COLOR + "Healplate Boots", Healplate.LORE);

    public static final String TOOL_COLOR = "#5CE1E6";
    public static final String ARMOR_COLOR = "#FF7A59";
    /** Kept outside the enum's own statics, which are not yet set while its constants are built. */
    private static final class Healplate {
        static final List<String> LORE = List.of(
            "#FFFFFFGetting hit gives you Regeneration",
            "#FFFFFFfor 5 seconds #AAAAAA(10 second cooldown).",
            "",
            "#AAAAAA1-2 pieces: #FFFFFFRegeneration I",
            "#AAAAAA3 pieces: #FFFFFFRegeneration II",
            "#AAAAAA4 pieces: #FFFFFFRegeneration III",
            "",
            "#FF5555Lost if a player kills you while worn.");
    }

    /** Holds the {@link #id()} of a sharded item. */
    public static final NamespacedKey KEY = new NamespacedKey(OpenDonut.getInstance(), "sharded");
    /** The enchant level an enchant book applies. */
    private static final NamespacedKey LEVEL = new NamespacedKey(OpenDonut.getInstance(), "sharded_level");

    @Getter
    private final Material material;
    @Getter
    private final String name;
    @Getter
    private final List<String> lore;

    ShardedItem(Material material, String name, List<String> lore) {
        this.material = material;
        this.name = name;
        this.lore = lore;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public boolean isHealplate() {
        return name().startsWith("HEALPLATE_");
    }

    public ItemStack create() {
        return create(1);
    }

    /**
     * The item; for an enchant book, one that applies {@code level}. Levels above 1 are shown
     * as a numeral after the name, and {@code %uses%} in the lore becomes the uses it grants.
     */
    public ItemStack create(int level) {
        int applied = Math.max(1, level);
        String uses = String.valueOf(applied * ToolEnchants.VEINMINER_USES_PER_LEVEL);
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.itemName(Text.component(applied > 1 ? name + " " + ToolEnchants.roman(applied) : name));
            meta.lore(Text.itemLines(lore.stream().map(line -> line.replace("%uses%", uses)).toList()));
            meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id());
            if (material == Material.ENCHANTED_BOOK) {
                meta.setEnchantmentGlintOverride(true);
                meta.getPersistentDataContainer().set(LEVEL, PersistentDataType.INTEGER, applied);
            }
        });
        return item;
    }

    /** The level an enchant book applies; 1 for books made without one. */
    public static int level(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 1;
        }
        return Math.max(1, item.getItemMeta().getPersistentDataContainer().getOrDefault(LEVEL, PersistentDataType.INTEGER, 1));
    }

    /** The sharded item {@code item} is, or null. */
    public static ShardedItem of(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        return byId(item.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING));
    }

    public static ShardedItem byId(String id) {
        if (id == null) {
            return null;
        }
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /** The armor slot a healplate piece is worn in, or null for anything else. */
    public EquipmentSlot armorSlot() {
        return switch (this) {
            case HEALPLATE_HELMET -> EquipmentSlot.HEAD;
            case HEALPLATE_CHESTPLATE -> EquipmentSlot.CHEST;
            case HEALPLATE_LEGGINGS -> EquipmentSlot.LEGS;
            case HEALPLATE_BOOTS -> EquipmentSlot.FEET;
            default -> null;
        };
    }
}
