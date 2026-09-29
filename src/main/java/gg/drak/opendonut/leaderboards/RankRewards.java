package gg.drak.opendonut.leaderboards;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.stats.StatsModule;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

/**
 * LuckPerms groups for leaderboard positions, configured in {@code leaderboards.yml}.
 * A reward ranks by a {@link Board} (everyone, online or not) or by a PlaceholderAPI
 * number (online players only). Current holders are remembered in
 * {@code data/leaderboard-ranks.yml} so the group moves when the position changes hands.
 */
final class RankRewards {
    private final DonutSMPCore plugin;
    private final LeaderboardsModule module;
    private YamlFile holders;
    private MyScheduledTask task;

    RankRewards(DonutSMPCore plugin, LeaderboardsModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    void enable() {
        holders = new YamlFile(plugin, "data/leaderboard-ranks.yml", false);
        long seconds = Math.max(5, plugin.files().get("leaderboards.yml").getInt("poll-interval-seconds", 60));
        task = TaskManager.runTaskTimer(this::apply, seconds * 20L, seconds * 20L);
    }

    void reload() {
        if (task != null) {
            task.cancel();
        }
        enable();
    }

    private void apply() {
        if (!plugin.conf().feature("leaderboard-ranks") || !Integrations.luckPerms()) {
            return;
        }
        YamlConfiguration config = plugin.files().get("leaderboards.yml");
        ConfigurationSection rewards = config.getConfigurationSection("rewards");
        if (rewards == null) {
            return;
        }
        for (String key : rewards.getKeys(false)) {
            ConfigurationSection reward = rewards.getConfigurationSection(key);
            ConfigurationSection ranks = reward == null ? null : reward.getConfigurationSection("ranks");
            if (ranks == null) {
                continue;
            }
            List<UUID> order = order(reward);
            for (String position : ranks.getKeys(false)) {
                int index = Numbers.parseInt(position, 0) - 1;
                String group = ranks.getString(position);
                if (index < 0 || group == null || group.isBlank()) {
                    continue;
                }
                UUID holder = index < order.size() ? order.get(index) : null;
                String path = key + "." + position;
                String previous = holders.yaml().getString(path);
                String current = holder == null ? null : holder.toString();
                if (java.util.Objects.equals(previous, current)) {
                    continue;
                }
                if (previous != null) {
                    Integrations.setGroup(UUID.fromString(previous), group, false);
                }
                if (holder != null) {
                    Integrations.setGroup(holder, group, true);
                }
                holders.yaml().set(path, current);
                holders.save();
            }
        }
    }

    private List<UUID> order(ConfigurationSection reward) {
        Board board = Board.byId(reward.getString("board"));
        if (board != null) {
            return module.top(board).stream().map(StatsModule.Ranked::uuid).toList();
        }
        String placeholder = reward.getString("placeholder");
        if (placeholder == null || !Integrations.placeholderApi()) {
            return List.of();
        }
        List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
        List<double[]> values = new ArrayList<>();
        for (int i = 0; i < online.size(); i++) {
            double value = Numbers.parse(Integrations.placeholders(online.get(i), placeholder));
            values.add(new double[]{Double.isNaN(value) ? Double.NEGATIVE_INFINITY : value, i});
        }
        values.sort(Comparator.comparingDouble((double[] pair) -> pair[0]).reversed());
        List<UUID> out = new ArrayList<>();
        for (double[] pair : values) {
            if (pair[0] > 0) {
                out.add(online.get((int) pair[1]).getUniqueId());
            }
        }
        return out;
    }
}
