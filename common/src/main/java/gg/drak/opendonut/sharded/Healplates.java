package gg.drak.opendonut.sharded;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Text;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Healplate charges and timing ({@code healplate.*} in config.yml). Every piece holds up
 * to {@link #maxCharges()} charges; each time the regeneration triggers, every worn piece
 * with charges left spends one, and pieces at 0 stop counting towards the regeneration
 * level until they are recharged in {@code /healplate}. A piece without stored charges
 * counts as full.
 *
 * <p>A healplate's lore is entirely its own, so it is rewritten whole whenever the
 * charges change and the timing text always matches the config.
 */
@UtilityClass
public class Healplates {
    private static final NamespacedKey CHARGES = new NamespacedKey(OpenDonut.getInstance(), "healplate_charges");

    public static int maxCharges() {
        return Math.max(1, OpenDonut.getInstance().getConf().integer("healplate.max-charges", 100));
    }

    /** Shards to refill one piece to full, whatever it has left. */
    public static long rechargeCost() {
        return Math.max(0, OpenDonut.getInstance().getConf().number("healplate.recharge-cost", 50));
    }

    public static int regenSeconds() {
        return Math.max(1, OpenDonut.getInstance().getConf().integer("healplate.regen-seconds", 3));
    }

    public static int cooldownSeconds() {
        return Math.max(0, OpenDonut.getInstance().getConf().integer("healplate.cooldown-seconds", 15));
    }

    public static boolean isHealplate(ItemStack item) {
        ShardedItem sharded = ShardedItem.of(item);
        return sharded != null && sharded.isHealplate();
    }

    public static int charges(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }
        int max = maxCharges();
        int stored = item.getItemMeta().getPersistentDataContainer().getOrDefault(CHARGES, PersistentDataType.INTEGER, max);
        return Math.max(0, Math.min(max, stored));
    }

    public static boolean isFull(ItemStack item) {
        return charges(item) >= maxCharges();
    }

    public static void setCharges(ItemStack item, int charges) {
        int max = maxCharges();
        int value = Math.max(0, Math.min(max, charges));
        Compat.editMeta(item, meta -> {
            meta.getPersistentDataContainer().set(CHARGES, PersistentDataType.INTEGER, value);
            meta.setLore(Text.itemLegacyLines(lore(value, max)));
        });
    }

    /** Takes the healplate data off a copy of {@code item}; the caller clears the sharded tag and lore. */
    static void clear(ItemStack item) {
        Compat.editMeta(item, meta -> meta.getPersistentDataContainer().remove(CHARGES));
    }

    private static List<String> lore(int charges, int max) {
        String color = charges <= 0 ? "#FF5555" : "#FFFFFF";
        return List.of(
                "#FFFFFFGetting hit gives you Regeneration",
                "#FFFFFFfor " + regenSeconds() + " seconds #AAAAAA(" + cooldownSeconds() + " second cooldown).",
                "",
                "#AAAAAA1-2 pieces: #FFFFFFRegeneration I",
                "#AAAAAA3 pieces: #FFFFFFRegeneration II",
                "#AAAAAA4 pieces: #FFFFFFRegeneration III",
                "",
                "#AAAAAACharges: " + color + charges + "#AAAAAA/" + max,
                "#AAAAAAEach regeneration uses one charge.",
                "#AAAAAARecharge with " + ShardedItem.ARMOR_COLOR + "/healplate#AAAAAA.",
                "",
                "#FF5555Lost if a player kills you while worn.");
    }
}
