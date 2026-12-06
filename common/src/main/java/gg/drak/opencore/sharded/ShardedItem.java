package gg.drak.opencore.sharded;

import gg.drak.opencore.util.Keys;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.util.Text;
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
 * and survives the item being stripped back to a plain one.
 *
 * <p>Healplate, bore and woodchopper lore is written by {@link Healplates} and
 * {@link LimitedTools}, since it shows the item's charges or uses left.
 */
public enum ShardedItem {
    VEINMINING_BOOK(Material.ENCHANTED_BOOK, ShardedItem.TOOL_COLOR + "Veinmining Book", List.of(
            "&#AAAAAADrag onto an axe, pickaxe, shears,",
            "&#AAAAAAshovel or hoe to apply it.",
            "",
            "&#FFFFFFMines a whole vein at once:",
            "&#AAAAAA• Logs (axe): up to &#FFFFFF128",
            "&#AAAAAA• Ores (pickaxe): up to &#FFFFFF64",
            "&#AAAAAA• Leaves (shears): up to &#FFFFFF64",
            "&#AAAAAA• Dirt, sand, gravel, clay (shovel): up to &#FFFFFF16",
            "&#AAAAAA• Grown crops (hoe): up to &#FFFFFF25",
            "",
            "&#AAAAAAWears off after " + ShardedItem.TOOL_COLOR + "%uses% &#AAAAAAveinmines.")),
    REPLANTING_BOOK(Material.ENCHANTED_BOOK, ShardedItem.TOOL_COLOR + "Replanting Book", List.of(
            "&#AAAAAADrag onto a hoe to apply it.",
            "",
            "&#FFFFFFCrops you break are replanted",
            "&#FFFFFFautomatically, using one seed.",
            "",
            "&#AAAAAAWears off after " + ShardedItem.TOOL_COLOR + "%uses% &#AAAAAAharvests.")),
    BORE_PICKAXE(Material.NETHERITE_PICKAXE, ShardedItem.TOOL_COLOR + "Bore Pickaxe", List.of()),
    BORE_SHOVEL(Material.NETHERITE_SHOVEL, ShardedItem.TOOL_COLOR + "Bore Shovel", List.of()),
    WOODCHOPPER_AXE(Material.NETHERITE_AXE, ShardedItem.TOOL_COLOR + "Woodchopper Axe", List.of()),
    HEALPLATE_HELMET(Material.NETHERITE_HELMET, ShardedItem.ARMOR_COLOR + "Healplate Helmet", List.of()),
    HEALPLATE_CHESTPLATE(Material.NETHERITE_CHESTPLATE, ShardedItem.ARMOR_COLOR + "Healplate Chestplate", List.of()),
    HEALPLATE_LEGGINGS(Material.NETHERITE_LEGGINGS, ShardedItem.ARMOR_COLOR + "Healplate Leggings", List.of()),
    HEALPLATE_BOOTS(Material.NETHERITE_BOOTS, ShardedItem.ARMOR_COLOR + "Healplate Boots", List.of());

    public static final String TOOL_COLOR = "&#5CE1E6";
    public static final String ARMOR_COLOR = "&#FF7A59";

    /** Holds the {@link #id()} of a sharded item. */
    public static final NamespacedKey KEY = Keys.of("sharded");
    /** The enchant level an enchant book applies. */
    private static final NamespacedKey LEVEL = Keys.of("sharded_level");

    @Getter
    private final Material material;
    private final String name;
    private final List<String> lore;

    ShardedItem(Material material, String name, List<String> lore) {
        this.material = material;
        this.name = name;
        this.lore = lore;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The name in {@code messages.yml} under {@code menus.sharded-items.<id>}, else the built-in one. */
    public String getName() {
        String configured = Lang.text("menus.sharded-items." + id() + ".name");
        return configured.isEmpty() ? name : configured;
    }

    /** The lore in {@code messages.yml} under {@code menus.sharded-items.<id>}, else the built-in one. */
    public List<String> getLore() {
        String path = "menus.sharded-items." + id() + ".lore";
        return OpenCore.getInstance().getMessages().has(path) ? Lang.lines(path) : lore;
    }

    public boolean isHealplate() {
        return name().startsWith("HEALPLATE_");
    }

    public boolean isBore() {
        return name().startsWith("BORE_");
    }

    /** Whether the item wears out into the plain netherite tool after its {@link LimitedTools} uses. */
    public boolean hasUses() {
        return isBore() || this == WOODCHOPPER_AXE;
    }

    public ItemStack create() {
        return create(1);
    }

    /**
     * The item; for an enchant book, one that applies {@code level}. Levels above 1 are shown
     * as a numeral after the name, and {@code %uses%} in the lore becomes the uses it grants.
     * Healplates start fully charged and bore and woodchopper tools with all their uses.
     */
    public ItemStack create(int level) {
        int applied = Math.max(1, level);
        CustomEnchant enchant = CustomEnchant.byBook(this);
        String uses = enchant == null ? "" : String.valueOf(enchant.maxUses(applied));
        ItemStack item = new ItemStack(material);
        Compat.editMeta(item, meta -> {
            Compat.itemName(meta, Text.legacy(applied > 1 ? name + " " + ToolEnchants.roman(applied) : name));
            meta.setLore(Text.itemLegacyLines(lore.stream().map(line -> line.replace("%uses%", uses)).toList()));
            meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id());
            if (material == Material.ENCHANTED_BOOK) {
                Compat.glint(meta);
                meta.getPersistentDataContainer().set(LEVEL, PersistentDataType.INTEGER, applied);
            }
        });
        if (isHealplate()) {
            Healplates.setCharges(item, Healplates.maxCharges());
        } else if (hasUses()) {
            LimitedTools.setUses(item, LimitedTools.maxUses(this));
        }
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

    /** Accepts {@code veinminer_book}, the id that books and crates.yml files already in use carry. */
    public static ShardedItem byId(String id) {
        if (id == null) {
            return null;
        }
        String name = id.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if (name.equals("VEINMINER_BOOK")) {
            return VEINMINING_BOOK;
        }
        try {
            return valueOf(name);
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
