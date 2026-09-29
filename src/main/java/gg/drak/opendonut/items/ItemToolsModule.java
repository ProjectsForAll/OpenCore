package gg.drak.opendonut.items;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.util.Text;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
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

/** {@code /repair}, {@code /rename} and {@code /enchant}. */
public final class ItemToolsModule implements Module {
    private final DonutSMPCore plugin;

    public ItemToolsModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        new RepairCommand();
        new RenameCommand();
        new EnchantCommand();
    }

    static Registry<Enchantment> enchantments() {
        return RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT);
    }

    static boolean repair(ItemStack item) {
        if (item == null || item.isEmpty() || !(item.getItemMeta() instanceof Damageable damageable) || damageable.getDamage() <= 0) {
            return false;
        }
        damageable.setDamage(0);
        item.setItemMeta(damageable);
        return true;
    }

    /** {@code /repair (hand|all) (player)} */
    private final class RepairCommand extends OdCommand {
        RepairCommand() {
            super(ItemToolsModule.this.plugin, "repair");
        }

        @Override
        protected void execute(CommandContext ctx) {
            boolean all = arg(ctx, 0).equalsIgnoreCase("all");
            int nameIndex = arg(ctx, 0).equalsIgnoreCase("all") || arg(ctx, 0).equalsIgnoreCase("hand") ? 1 : 0;
            Player target;
            if (argCount(ctx) > nameIndex) {
                if (!permitted(ctx, "donutsmpcore.repair.others")) {
                    return;
                }
                target = online(ctx, arg(ctx, nameIndex));
            } else {
                target = player(ctx);
            }
            if (target == null || (all && !permitted(ctx, "donutsmpcore.repair.all"))) {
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
                if (ctx.getCommandSender().hasPermission("donutsmpcore.repair.others")) {
                    options.addAll(onlineNames(""));
                }
                return filter(options, arg(ctx, 0));
            }
            return argCount(ctx) == 2 && ctx.getCommandSender().hasPermission("donutsmpcore.repair.others")
                    ? onlineNames(arg(ctx, 1)) : List.of();
        }
    }

    /** {@code /rename <name>} or {@code /rename clear}. */
    private final class RenameCommand extends OdCommand {
        RenameCommand() {
            super(ItemToolsModule.this.plugin, "rename");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            ItemStack hand = player.getInventory().getItemInMainHand();
            if (hand.isEmpty()) {
                msg(player, "items.hold-item");
                return;
            }
            if (argCount(ctx) == 0) {
                msg(player, "items.rename-usage");
                return;
            }
            if (argCount(ctx) == 1 && arg(ctx, 0).equalsIgnoreCase("clear")) {
                hand.editMeta(meta -> meta.displayName(null));
                msg(player, "items.rename-cleared");
                return;
            }
            String name = RenameFilter.apply(player, joinFrom(ctx, 0));
            if (Text.strip(name).isBlank() || Text.strip(name).length() > 50) {
                msg(player, "items.rename-invalid");
                return;
            }
            hand.editMeta(meta -> meta.displayName(Text.item(name)));
            msg(player, "items.renamed", "name", name);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? filter(List.of("clear"), arg(ctx, 0)) : List.of();
        }
    }

    /**
     * {@code /enchant <enchantment> (level|remove)}. Any enchantment unless
     * {@code donutitems.enchant.<name>} is explicitly denied; levels above vanilla, or
     * enchantments that do not fit the item, need {@code donutitems.enchant.unsafe}.
     */
    private final class EnchantCommand extends OdCommand {
        EnchantCommand() {
            super(ItemToolsModule.this.plugin, "enchant");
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
            if (hand.isEmpty()) {
                msg(player, "items.hold-item");
                return;
            }
            Enchantment enchantment = find(arg(ctx, 0));
            if (enchantment == null) {
                msg(player, "items.enchant-unknown", "enchant", arg(ctx, 0));
                return;
            }
            String key = enchantment.getKey().getKey();
            String node = "donutitems.enchant." + key;
            if (player.isPermissionSet(node) && !player.hasPermission(node)) {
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
            boolean unsafe = player.hasPermission("donutitems.enchant.unsafe");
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

        private Enchantment find(String input) {
            NamespacedKey key = NamespacedKey.fromString(input.toLowerCase(Locale.ROOT).replace(' ', '_'));
            return key == null ? null : enchantments().get(key);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                List<String> keys = new ArrayList<>();
                enchantments().forEach(enchantment -> keys.add(enchantment.getKey().getKey()));
                return filter(keys, arg(ctx, 0));
            }
            if (argCount(ctx) == 2) {
                return filter(List.of("1", "2", "3", "4", "5", "remove"), arg(ctx, 1));
            }
            return List.of();
        }
    }
}
