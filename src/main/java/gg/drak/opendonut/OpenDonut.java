package gg.drak.opendonut;

import gg.drak.opendonut.admin.AdminModule;
import gg.drak.opendonut.admin.StrictOpModule;
import gg.drak.opendonut.afk.AfkModule;
import gg.drak.opendonut.aliases.AliasModule;
import gg.drak.opendonut.back.BackModule;
import gg.drak.opendonut.bounty.BountyModule;
import gg.drak.opendonut.pacifism.PacifismModule;
import gg.drak.opendonut.toggles.ServerTogglesModule;
import gg.drak.opendonut.backup.InventoryBackupModule;
import gg.drak.opendonut.chat.ChatModule;
import gg.drak.opendonut.collections.CollectionsModule;
import gg.drak.opendonut.combat.CombatModule;
import gg.drak.opendonut.community.CommunityGoalsModule;
import gg.drak.opendonut.config.ConfigFiles;
import gg.drak.opendonut.config.CoreConfig;
import gg.drak.opendonut.config.LegacyConfigs;
import gg.drak.opendonut.migration.LegacyMigration;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.credits.CreditsModule;
import gg.drak.opendonut.crates.CratesModule;
import gg.drak.opendonut.currency.PlayCreditsModule;
import gg.drak.opendonut.currency.VoteCreditsModule;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.display.DisplayModule;
import gg.drak.opendonut.economy.EconomyModule;
import gg.drak.opendonut.enderchest.EnderChestModule;
import gg.drak.opendonut.gameplay.AntiHealthIndicatorModule;
import gg.drak.opendonut.gameplay.DoubleJumpModule;
import gg.drak.opendonut.gameplay.GameplayModule;
import gg.drak.opendonut.homes.HomesModule;
import gg.drak.opendonut.info.InfoMenusModule;
import gg.drak.opendonut.items.CustomItems;
import gg.drak.opendonut.items.ItemToolsModule;
import gg.drak.opendonut.karma.KarmaModule;
import gg.drak.opendonut.leaderboards.LeaderboardsModule;
import gg.drak.opendonut.locations.LocationService;
import gg.drak.opendonut.msg.MsgModule;
import gg.drak.opendonut.orders.OrdersModule;
import gg.drak.opendonut.placeholders.PlaceholdersModule;
import gg.drak.opendonut.placeholders.PlayerValues;
import gg.drak.opendonut.profile.ProfileModule;
import gg.drak.opendonut.progression.ProgressionModule;
import gg.drak.opendonut.punishments.PunishmentsModule;
import gg.drak.opendonut.recipes.RecipesModule;
import gg.drak.opendonut.reports.ReportsModule;
import gg.drak.opendonut.rtp.RtpModule;
import gg.drak.opendonut.scoreboard.ScoreboardModule;
import gg.drak.opendonut.selection.SelectionWand;
import gg.drak.opendonut.spawn.SpawnModule;
import gg.drak.opendonut.staff.InventoryStore;
import gg.drak.opendonut.staff.StaffModule;
import gg.drak.opendonut.stats.StatsModule;
import gg.drak.opendonut.streaming.StreamingModule;
import gg.drak.opendonut.teams.TeamModule;
import gg.drak.opendonut.tpa.TpaModule;
import gg.drak.opendonut.utility.UtilityModule;
import gg.drak.opendonut.warps.WarpModule;
import gg.drak.opendonut.sharded.ShardedItemsModule;
import gg.drak.opendonut.shards.ShardsModule;
import gg.drak.opendonut.tags.TagModule;
import gg.drak.opendonut.settings.PlayerSettings;
import gg.drak.opendonut.teleport.TeleportService;
import gg.drak.opendonut.util.ChatPrompt;
import host.plas.bou.BetterPlugin;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * OpenDonut: the DonutSMP-style survival core.
 *
 * <p>Core services (config, messages, database, player data lifecycle, teleports) are
 * created first; every feature is a {@link Module} enabled in order after them.
 */
public final class OpenDonut extends BetterPlugin {
    @Getter @Setter
    private static OpenDonut instance;

    @Getter
    private CoreConfig conf;
    @Getter
    private Messages messages;
    @Getter
    private ConfigFiles files;
    @Getter
    private Database database;
    @Getter
    private PlayerLifecycle lifecycle;
    @Getter
    private TeleportService teleports;
    private final List<Module> modules = new ArrayList<>();

    @Getter
    private PlayerSettings playerSettings;
    @Getter
    private EconomyModule economy;
    @Getter
    private ShardsModule shards;
    @Getter
    private PlayCreditsModule playCredits;
    @Getter
    private VoteCreditsModule voteCredits;
    @Getter
    private CratesModule crates;
    @Getter
    private TagModule tags;
    @Getter
    private CreditsModule credits;
    @Getter
    private LocationService locations;
    @Getter
    private SelectionWand wand;
    @Getter
    private SpawnModule spawns;
    @Getter
    private TeamModule teams;
    @Getter
    private HomesModule homes;
    @Getter
    private RtpModule rtp;
    @Getter
    private PlayerValues values;
    @Getter
    private DisplayModule display;
    @Getter
    private AfkModule afk;
    @Getter
    private CombatModule combat;
    @Getter
    private StatsModule stats;
    @Getter
    private ProgressionModule progression;
    @Getter
    private LeaderboardsModule leaderboards;
    @Getter
    private InventoryStore inventories;
    @Getter
    private StaffModule staff;
    @Getter
    private EnderChestModule enderChests;
    @Getter
    private InventoryBackupModule backups;
    @Getter
    private KarmaModule karma;
    @Getter
    private CollectionsModule collections;
    @Getter
    private BountyModule bounties;
    @Getter
    private PacifismModule pacifism;
    @Getter
    private ServerTogglesModule toggles;
    @Getter
    private CommunityGoalsModule communityGoals;
    @Getter
    private OrdersModule orders;

    @Override
    public void onBaseLoad() {
        instance = this;
        // WorldGuard only accepts new flags before it enables.
        DoubleJumpModule.registerFlag();
    }

    @Override
    public void onBaseEnabled() {
        instance = this;
        LegacyConfigs.moveAsideIfLegacy();
        conf = new CoreConfig();
        messages = new Messages();
        files = new ConfigFiles();
        database = new Database(conf.section("database"));
        if (!database.isUsable()) {
            logSevere("The database is not reachable. Check the database section of config.yml; "
                    + "OpenDonut features will fail until it is fixed.");
        }
        lifecycle = new PlayerLifecycle();
        teleports = new TeleportService();
        registerListener(lifecycle);
        registerListener(teleports);
        registerListener(new ChatPrompt());

        playerSettings = add(new PlayerSettings());
        economy = add(new EconomyModule());
        shards = add(new ShardsModule());
        playCredits = add(new PlayCreditsModule());
        voteCredits = add(new VoteCreditsModule());
        tags = add(new TagModule());
        credits = add(new CreditsModule());
        locations = add(new LocationService());
        add(new BackModule());
        wand = add(new SelectionWand());
        spawns = add(new SpawnModule());
        add(new WarpModule());
        add(new TpaModule());
        rtp = add(new RtpModule());
        teams = add(new TeamModule());
        homes = add(new HomesModule());
        values = new PlayerValues();
        display = add(new DisplayModule());
        afk = add(new AfkModule());
        combat = add(new CombatModule());
        add(new MsgModule());
        add(new ChatModule());
        stats = add(new StatsModule());
        progression = add(new ProgressionModule());
        leaderboards = add(new LeaderboardsModule());
        add(new ProfileModule());
        add(new PlaceholdersModule());
        add(new ScoreboardModule());
        add(new GameplayModule());
        add(new DoubleJumpModule());
        add(new AntiHealthIndicatorModule());
        inventories = add(new InventoryStore());
        staff = add(new StaffModule());
        enderChests = add(new EnderChestModule());
        backups = add(new InventoryBackupModule());
        add(new PunishmentsModule());
        add(new ReportsModule());
        add(new ItemToolsModule());
        add(new UtilityModule());
        add(new InfoMenusModule());
        add(new AdminModule());
        add(new StrictOpModule());
        add(new StreamingModule());
        add(new AliasModule());
        add(new RecipesModule());
        add(new ShardedItemsModule());
        crates = add(new CratesModule());
        karma = add(new KarmaModule());
        collections = add(new CollectionsModule());
        bounties = add(new BountyModule());
        pacifism = add(new PacifismModule());
        toggles = add(new ServerTogglesModule());
        communityGoals = add(new CommunityGoalsModule());
        orders = add(new OrdersModule());

        for (Module module : modules) {
            try {
                module.enable();
            } catch (Throwable throwable) {
                logSevere("Failed to enable " + module.getClass().getSimpleName(), throwable);
            }
        }
        // Tables exist once every module is enabled; the 2.x import fills them before any player loads.
        if (new LegacyMigration().run()) {
            for (Module module : modules) {
                try {
                    module.reloadStoredData();
                } catch (Throwable throwable) {
                    logSevere("Failed to reload data of " + module.getClass().getSimpleName(), throwable);
                }
            }
        }
        lifecycle.loadOnline();
        logInfo("OpenDonut " + getPluginMeta().getVersion() + " enabled with " + modules.size() + " modules.");
    }

    @Override
    public void onBaseDisable() {
        if (lifecycle != null) {
            lifecycle.unloadOnline();
        }
        for (int i = modules.size() - 1; i >= 0; i--) {
            try {
                modules.get(i).disable();
            } catch (Throwable throwable) {
                logSevere("Failed to disable " + modules.get(i).getClass().getSimpleName(), throwable);
            }
        }
        modules.clear();
        CustomItems.unregisterAll();
        if (database != null) {
            database.shutdown();
        }
        instance = null;
    }

    /** Re-reads every config file and lets each module pick up its changes. */
    public void reloadAll() {
        conf.reload();
        messages.reload();
        files.reload();
        for (Module module : modules) {
            try {
                module.reload();
            } catch (Throwable throwable) {
                logSevere("Failed to reload " + module.getClass().getSimpleName(), throwable);
            }
        }
    }

    private <M extends Module> M add(M module) {
        modules.add(module);
        return module;
    }
}
