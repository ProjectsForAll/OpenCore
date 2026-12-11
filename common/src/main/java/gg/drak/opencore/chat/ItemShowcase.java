package gg.drak.opencore.chat;

import gg.drak.opencore.util.Text;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * The {@code [item]} chat showcase: an item's name as a chat component whose hover shows a
 * tooltip of the item's name, enchantments, lore and durability.
 *
 * <p>The tooltip is built as text rather than sent as a vanilla {@code show_item} hover,
 * since the item data that hover carries changed format in 1.20.5 and the shaded Adventure
 * cannot write it for every server version OpenCore runs on. Item and enchantment names
 * are translatable, so each player reads them in their own language.
 */
@UtilityClass
public class ItemShowcase {
    /**
     * {@code format} with {@code %item%} replaced by the item's hoverable name, and
     * {@code %amount%} by {@code amountFormat} when more than one is held (empty otherwise).
     */
    public static Component render(ItemStack item, String format, String amountFormat) {
        String amount = item.getAmount() > 1
                ? amountFormat.replace("%amount%", String.valueOf(item.getAmount()))
                : "";
        format = format.replace("%amount%", amount);
        Component name = name(item).hoverEvent(HoverEvent.showText(tooltip(item)));
        int split = format.indexOf("%item%");
        if (split < 0) {
            return Text.component(format).hoverEvent(HoverEvent.showText(tooltip(item)));
        }
        Component line = Component.empty();
        String before = format.substring(0, split);
        String after = format.substring(split + "%item%".length());
        if (!before.isEmpty()) {
            line = line.append(Text.component(before));
        }
        line = line.append(name);
        if (!after.isEmpty()) {
            line = line.append(Text.component(after));
        }
        return line;
    }

    /** The custom name, or the translated item name in aqua when enchanted and white otherwise. */
    public static Component name(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            return Component.empty().color(NamedTextColor.WHITE).append(Text.component(meta.getDisplayName()));
        }
        boolean enchanted = meta != null && (meta.hasEnchants()
                || meta instanceof EnchantmentStorageMeta stored && stored.hasStoredEnchants());
        return Component.translatable().key(translationKey(item.getType()))
                .fallback(pretty(item.getType().name()))
                .color(enchanted ? NamedTextColor.AQUA : NamedTextColor.WHITE)
                .build();
    }

    private static Component tooltip(ItemStack item) {
        List<Component> lines = new ArrayList<>();
        lines.add(name(item));
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (!meta.hasItemFlag(ItemFlag.HIDE_ENCHANTS)) {
                enchantments(meta.getEnchants(), lines);
            }
            if (meta instanceof EnchantmentStorageMeta stored) {
                enchantments(stored.getStoredEnchants(), lines);
            }
            if (meta.hasLore() && meta.getLore() != null) {
                for (String lore : meta.getLore()) {
                    lines.add(Component.empty().color(NamedTextColor.DARK_PURPLE).append(Text.component(lore)));
                }
            }
            int max = item.getType().getMaxDurability();
            if (max > 0 && !meta.isUnbreakable() && meta instanceof Damageable damageable && damageable.hasDamage()) {
                lines.add(Component.translatable("item.durability", NamedTextColor.WHITE,
                        Component.text(max - damageable.getDamage()), Component.text(max)));
            }
        }
        if (item.getAmount() > 1) {
            lines.add(Component.text("x" + item.getAmount(), NamedTextColor.GRAY));
        }
        return Component.join(JoinConfiguration.newlines(), lines);
    }

    private static void enchantments(Map<Enchantment, Integer> enchants, List<Component> lines) {
        for (Map.Entry<Enchantment, Integer> entry : enchants.entrySet()) {
            Enchantment enchantment = entry.getKey();
            int level = entry.getValue();
            String key = "enchantment." + enchantment.getKey().getNamespace() + "." + enchantment.getKey().getKey();
            Component line = Component.translatable().key(key)
                    .fallback(pretty(enchantment.getKey().getKey()))
                    .color(cursed(enchantment) ? NamedTextColor.RED : NamedTextColor.GRAY)
                    .build();
            if (level != 1 || enchantment.getMaxLevel() != 1) {
                line = line.append(Component.space()).append(level >= 1 && level <= 10
                        ? Component.translatable("enchantment.level." + level)
                        : Component.text(level));
            }
            lines.add(line);
        }
    }

    /**
     * The client translation key for {@code type}. Paper marks
     * {@link Material#getTranslationKey()} for removal, so when it is gone the key is built
     * the way vanilla names most entries: {@code block.<ns>.<id>} for blocks, {@code item.<ns>.<id>}
     * otherwise.
     */
    @SuppressWarnings("removal")
    private static String translationKey(Material type) {
        try {
            return type.getTranslationKey();
        } catch (LinkageError | UnsupportedOperationException missing) {
            return (type.isBlock() ? "block." : "item.") + type.getKey().getNamespace() + "." + type.getKey().getKey();
        }
    }

    @SuppressWarnings("deprecation")
    private static boolean cursed(Enchantment enchantment) {
        try {
            return enchantment.isCursed();
        } catch (LinkageError | UnsupportedOperationException missing) {
            return false;
        }
    }

    /** {@code DIAMOND_SWORD} or {@code fire_aspect} as {@code Diamond Sword} / {@code Fire Aspect}. */
    static String pretty(String id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.toLowerCase(Locale.ROOT).split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
