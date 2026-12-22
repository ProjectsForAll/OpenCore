package gg.drak.opencore.items;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.sharded.CustomEnchant;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;

/** {@code /repair}, {@code /rename}, {@code /enchant}, {@code /compact} and {@code /uncompact}. */
public final class ItemToolsModule implements Module {

    @Override
    public void enable() {
        new RepairCommand();
        new RenameCommand();
        new EnchantCommand();
        new CompactCommand();
        new UncompactCommand();
    }

    static Registry<Enchantment> enchantments() {
        return Registry.ENCHANTMENT;
    }

    static boolean repair(ItemStack item) {
        if (item == null || Compat.isEmpty(item) || !(item.getItemMeta() instanceof Damageable damageable) || damageable.getDamage() <= 0) {
            return false;
        }
        damageable.setDamage(0);
        item.setItemMeta(damageable);
        return true;
    }

    /** {@code /repair (hand|all) (player)} */
    private final class RepairCommand extends OcCommand {
        RepairCommand() {
            super("repair");
        }

        @Override
        protected void execute(CommandContext ctx) {
            boolean all = arg(ctx, 0).equalsIgnoreCase("all");
            int nameIndex = arg(ctx, 0).equalsIgnoreCase("all") || arg(ctx, 0).equalsIgnoreCase("hand") ? 1 : 0;
            Player target;
            if (argCount(ctx) > nameIndex) {
                if (!permitted(ctx, "opencore.commands.repair.others")) {
                    return;
                }
                target = online(ctx, arg(ctx, nameIndex));
            } else {
                target = player(ctx);
            }
            if (target == null || (all && !permitted(ctx, "opencore.commands.repair.all"))) {
                return;
            }
            int repaired = 0;
            if (all) {
                for (ItemStack item : target.getInventory().getContents()) {
                    if (repair(item)) {
                        repaired++;
                    }
                }
            } else if (repair(target.getInventory().getItemInMainHand())) {
                repaired = 1;
            }
            if (repaired == 0) {
                msg(ctx, "items.repair-nothing");
                return;
            }
            msg(ctx, "items.repaired", "count", repaired, "player", target.getName());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                List<String> options = new ArrayList<>(List.of("hand", "all"));
                if (PermissionHelper.has(ctx.getCommandSender(), "opencore.commands.repair.others")) {
                    options.addAll(onlineNames(""));
                }
                return filter(options, arg(ctx, 0));
            }
            return argCount(ctx) == 2 && PermissionHelper.has(ctx.getCommandSender(), "opencore.commands.repair.others")
                    ? onlineNames(arg(ctx, 1)) : List.of();
        }
    }

    /** {@code /compact}: the whole inventory. */
    private final class CompactCommand extends OcCommand {
        CompactCommand() {
            super("compact");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            msg(player, switch (Compacting.compact(player)) {
                case DONE -> "items.compacted";
                case NOTHING -> "items.compact-nothing";
                case NO_SPACE -> "items.compact-no-space";
            });
        }
    }

    /** {@code /uncompact}: the held stack. */
    private final class UncompactCommand extends OcCommand {
        UncompactCommand() {
            super("uncompact");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            msg(player, switch (Compacting.uncompact(player)) {
                case DONE -> "items.uncompacted";
                case NOTHING -> "items.uncompact-nothing";
                case NO_SPACE -> "items.compact-no-space";
            });
        }
    }

    /** {@code /rename <name>} or {@code /rename clear}. */
    private final class RenameCommand extends OcCommand {
        RenameCommand() {
            super("rename");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (Compat.isEmpty(hand)) {
                msg(player, "items.hold-item");
                return;
            }
            if (argCount(ctx) == 0) {
                msg(player, "items.rename-usage");
                return;
            }
            if (argCount(ctx) == 1 && arg(ctx, 0).equalsIgnoreCase("clear")) {
                Compat.editMeta(hand, meta -> meta.setDisplayName(null));
                msg(player, "items.rename-cleared");
                return;
            }
            String name = RenameFilter.apply(player, joinFrom(ctx, 0));
            if (Text.strip(name).isBlank() || Text.strip(name).length() > 50) {
                msg(player, "items.rename-invalid");
                return;
            }
            Compat.editMeta(hand, meta -> meta.setDisplayName(Text.itemLegacy(name)));
            msg(player, "items.renamed", "name", name);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? filter(List.of("clear"), arg(ctx, 0)) : List.of();
        }
    }

    /**
     * {@code /enchant <enchantment> (level|remove)}. Any enchantment unless
     * {@code opencore.items.enchant.<name>} is explicitly denied; levels above vanilla, or
     * enchantments that do not fit the item, need {@code opencore.items.enchant.unsafe}.
     * OpenCore's {@link CustomEnchant}s are accepted by id too, always within their own
     * levels and items, since they have no effect anywhere else.
     */
    private final class EnchantCommand extends OcCommand {
        EnchantCommand() {
            super("enchant");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            if (argCount(ctx) < 1) {
                msg(player, "items.enchant-usage");
                return;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (Compat.isEmpty(hand)) {
                msg(player, "items.hold-item");
                return;
            }
            CustomEnchant custom = CustomEnchant.byId(arg(ctx, 0));
            if (custom != null) {
                custom(ctx, player, hand, custom);
                return;
            }
            Enchantment enchantment = find(arg(ctx, 0));
            if (enchantment == null) {
                msg(player, "items.enchant-unknown", "enchant", arg(ctx, 0));
                return;
            }
            String key = enchantment.getKey().getKey();
            String node = "opencore.commands.enchant." + key;
            if (PermissionHelper.isSet(player, node) && !PermissionHelper.has(player, node)) {
                msg(player, "general.no-permission");
                return;
            }
            ItemMeta meta = hand.getItemMeta();
            String second = arg(ctx, 1).toLowerCase(Locale.ROOT);
            if (List.of("remove", "clear", "off", "0").contains(second)) {
                boolean removed = meta instanceof EnchantmentStorageMeta storage
                        ? storage.removeStoredEnchant(enchantment) : meta.removeEnchant(enchantment);
                hand.setItemMeta(meta);
                msg(player, removed ? "items.enchant-removed" : "items.enchant-missing", "enchant", key);
                return;
            }
            int level = argCount(ctx) >= 2 ? ctx.getIntArg(1).orElse(-1) : 1;
            boolean unsafe = PermissionHelper.has(player, "opencore.commands.enchant.unsafe");
            if (level < 1 || level > 255) {
                msg(player, "items.enchant-level");
                return;
            }
            if (!unsafe && level > enchantment.getMaxLevel()) {
                msg(player, "items.enchant-max", "enchant", key, "max", enchantment.getMaxLevel());
                return;
            }
            boolean book = meta instanceof EnchantmentStorageMeta;
            if (!unsafe && !book && !enchantment.canEnchantItem(hand)) {
                msg(player, "items.enchant-wrong-item", "enchant", key);
                return;
            }
            if (meta instanceof EnchantmentStorageMeta storage) {
                storage.addStoredEnchant(enchantment, level, true);
            } else {
                meta.addEnchant(enchantment, level, true);
            }
            hand.setItemMeta(meta);
            msg(player, "items.enchanted", "enchant", key, "level", level);
        }

        private void custom(CommandContext ctx, Player player, ItemStack hand, CustomEnchant enchant) {
            String node = "opencore.commands.enchant." + enchant.id();
            if (PermissionHelper.isSet(player, node) && !PermissionHelper.has(player, node)) {
                msg(player, "general.no-permission");
                return;
            }
            String second = arg(ctx, 1).toLowerCase(Locale.ROOT);
            if (List.of("remove", "clear", "off", "0").contains(second)) {
                boolean had = enchant.level(hand) > 0;
                if (had) {
                    enchant.remove(hand);
                }
                msg(player, had ? "items.enchant-removed" : "items.enchant-missing", "enchant", enchant.id());
                return;
            }
            int level = argCount(ctx) >= 2 ? ctx.getIntArg(1).orElse(-1) : 1;
            if (level < 1) {
                msg(player, "items.enchant-level");
                return;
            }
            if (level > enchant.getMaxLevel()) {
                msg(player, "items.enchant-max", "enchant", enchant.id(), "max", enchant.getMaxLevel());
                return;
            }
            if (!enchant.canApply(hand)) {
                msg(player, "items.enchant-wrong-item", "enchant", enchant.id());
                return;
            }
            enchant.apply(hand, level);
            msg(player, "items.enchanted", "enchant", enchant.id(), "level", level);
        }

        private Enchantment find(String input) {
            NamespacedKey key = NamespacedKey.fromString(input.toLowerCase(Locale.ROOT).replace(' ', '_'));
            return key == null ? null : enchantments().get(key);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                List<String> keys = new ArrayList<>();
                enchantments().forEach(enchantment -> keys.add(enchantment.getKey().getKey()));
                for (CustomEnchant custom : CustomEnchant.values()) {
                    keys.add(custom.id());
                }
                return filter(keys, arg(ctx, 0));
            }
            CustomEnchant custom = CustomEnchant.byId(arg(ctx, 0));
            if (argCount(ctx) == 2 && custom != null) {
                List<String> options = new ArrayList<>();
                for (int level = 1; level <= custom.getMaxLevel(); level++) {
                    options.add(String.valueOf(level));
                }
                options.add("remove");
                return filter(options, arg(ctx, 1));
            }
            if (argCount(ctx) == 2) {
                return filter(List.of("1", "2", "3", "4", "5", "remove"), arg(ctx, 1));
            }
            return List.of();
        }
    }
}
