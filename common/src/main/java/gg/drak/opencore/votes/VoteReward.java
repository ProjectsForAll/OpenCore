package gg.drak.opencore.votes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.gui.Items;
import host.plas.bou.scheduling.TaskManager;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * One entry of a reward list in {@code voting.yml}. Placeholders in {@code value}
 * are filled when the reward is given.
 *
 * @param requireOnline whether the reward waits for an offline voter to join. Without it, a
 *                      console command runs as soon as the vote arrives, and any other reward
 *                      is dropped when the voter is offline at that moment.
 */
record VoteReward(Type type, String value, double count, boolean requireOnline) {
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
        return new VoteReward(type, value, count, section.getBoolean("require-online", true));
    }

    /** Whether the reward runs when the vote arrives, with no need for the voter to be online. */
    boolean immediate() {
        return !requireOnline && type == Type.COMMAND_CONSOLE;
    }

    /**
     * Runs an {@link #immediate()} reward; runs on the global thread.
     *
     * @param viewer the voter, or null when the server has never seen them
     */
    void runImmediate(OfflinePlayer viewer, String voter, String service, long current, int needed) {
        run(Bukkit.getConsoleSender(), fill(viewer, voter, service, current, needed));
    }

    /**
     * Gives the reward; runs on the player's thread.
     *
     * @param current the votes counted towards the next vote party
     * @param needed  the votes a vote party needs
     */
    void give(Player player, String service, long current, int needed) {
        String filled = fill(player, player.getName(), service, current, needed);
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

    private String fill(OfflinePlayer viewer, String voter, String service, long current, int needed) {
        return Messages.fill(viewer, value, "voter", voter, "service", service,
                "current", current, "needed", needed,
                "server-name", OpenCore.getInstance().getConf().string("server.name.normal", "OpenCore"));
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
