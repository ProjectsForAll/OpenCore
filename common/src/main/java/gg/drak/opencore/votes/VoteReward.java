package gg.drak.opencore.votes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.gui.Items;
import host.plas.bou.scheduling.TaskManager;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * One entry of a reward list in {@code voting.yml}. Placeholders in {@code value}
 * are filled when the reward is given.
 */
record VoteReward(Type type, String value, double count) {
    enum Type {
        /** Runs a command as the player receiving the reward, with their permissions. */
        COMMAND_PLAYER,
        /** Runs a command from the console. A plain {@code COMMAND} in the file means this too. */
        COMMAND_CONSOLE,
        ITEM,
        EXP,
        VALUE;

        static Type parse(String name) {
            String key = name.trim().toUpperCase(Locale.ROOT);
            return key.equals("COMMAND") ? COMMAND_CONSOLE : valueOf(key);
        }
    }

    /**
     * Reads a reward. The lookups pass their own fallback because the one-argument ones would
     * fill a missing key from the bundled file's reward of the same number.
     *
     * @throws IllegalArgumentException saying what is wrong with the entry
     */
    static VoteReward parse(ConfigurationSection section) {
        String typeName = section.getString("type", "");
        Type type;
        try {
            type = Type.parse(typeName);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("unknown type '" + typeName
                    + "' (use COMMAND_PLAYER, COMMAND_CONSOLE, ITEM, EXP or VALUE)");
        }
        String value = section.getString("value", "").trim();
        double count = section.getDouble("count", 1);
        if (!(type == Type.VALUE ? count > 0 : count >= 1)) {
            throw new IllegalArgumentException("count must be " + (type == Type.VALUE ? "above 0" : "at least 1"));
        }
        if (type != Type.EXP && value.isEmpty()) {
            throw new IllegalArgumentException("value is missing");
        }
        if (value.indexOf('%') < 0) {
            if (type == Type.ITEM) {
                material(value);
            } else if (type == Type.VALUE) {
                currency(value);
            }
        }
        return new VoteReward(type, value, count);
    }

    /**
     * Gives the reward; runs on the player's thread.
     *
     * @param current the votes counted towards the next vote party
     * @param needed  the votes a vote party needs
     */
    void give(Player player, String service, long current, int needed) {
        OpenCore plugin = OpenCore.getInstance();
        String filled = Messages.fill(player, value, "voter", player.getName(), "service", service,
                "current", current, "needed", needed,
                "server-name", plugin.getConf().string("server.name.normal", "OpenCore"));
        switch (type) {
            case COMMAND_PLAYER -> run(player, filled);
            // Console commands belong to the global region on Folia, not the player's.
            case COMMAND_CONSOLE -> TaskManager.runTask(() -> run(Bukkit.getConsoleSender(), filled));
            case ITEM -> giveItems(player, material(filled), (int) count);
            case EXP -> player.giveExp((int) count);
            case VALUE -> {
                if (!currency(filled).deposit(player, count)) {
                    throw new IllegalStateException("could not pay " + count + " " + filled
                            + "; is the currency switched on in features.yml?");
                }
            }
        }
    }

    private void run(CommandSender sender, String filled) {
        String command = filled.startsWith("/") ? filled.substring(1) : filled;
        for (int i = 0; i < (int) count; i++) {
            Bukkit.dispatchCommand(sender, command);
        }
    }

    private static Material material(String name) {
        Material material = Items.material(name, null);
        if (material == null || material == Material.AIR) {
            throw new IllegalArgumentException("unknown item '" + name + "'");
        }
        return material;
    }

    private static VoteCurrency currency(String name) {
        VoteCurrency currency = VoteCurrency.parse(name);
        if (currency == null) {
            throw new IllegalArgumentException("unknown value '" + name
                    + "' (use VOTE_TOKENS, MONEY, SHARDS, GEMS or CREDITS)");
        }
        return currency;
    }

    /** Gives stack-sized pieces, dropping what does not fit. */
    private static void giveItems(Player player, Material material, int amount) {
        for (int left = amount; left > 0; ) {
            int size = Math.min(left, material.getMaxStackSize());
            left -= size;
            for (ItemStack overflow : player.getInventory().addItem(new ItemStack(material, size)).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), overflow);
            }
        }
    }
}
