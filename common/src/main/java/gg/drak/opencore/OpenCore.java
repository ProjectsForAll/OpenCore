package gg.drak.opencore;

import gg.drak.opencore.admin.AdminModule;
import gg.drak.opencore.admin.StrictOpModule;
import gg.drak.opencore.afk.AfkModule;
import gg.drak.opencore.aliases.AliasModule;
import gg.drak.opencore.back.BackModule;
import gg.drak.opencore.backup.InventoryBackupModule;
import gg.drak.opencore.chat.ChatModule;
import gg.drak.opencore.combat.CombatModule;
import gg.drak.opencore.config.ConfigFiles;
import gg.drak.opencore.config.ConfigFixer;
import gg.drak.opencore.config.CoreConfig;
import gg.drak.opencore.config.DatabaseConfig;
import gg.drak.opencore.config.DataFolderMove;
import gg.drak.opencore.config.LegacyConfigs;
import gg.drak.opencore.migration.LegacyMigration;
import gg.drak.opencore.config.Messages;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.credits.CreditsModule;
import gg.drak.opencore.crates.CratesModule;
import gg.drak.opencore.currency.GemsModule;
import gg.drak.opencore.currency.VoteCreditsModule;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.display.DisplayModule;
import gg.drak.opencore.economy.EconomyModule;
import gg.drak.opencore.enderchest.EnderChestModule;
import gg.drak.opencore.ffa.FfaModule;
import gg.drak.opencore.gameplay.AntiHealthIndicatorModule;
import gg.drak.opencore.integration.OpenDungeonsListener;
import gg.drak.opencore.gameplay.DoubleJumpModule;
import gg.drak.opencore.gameplay.GameplayModule;
import gg.drak.opencore.homes.HomesModule;
import gg.drak.opencore.info.InfoMenusModule;
import gg.drak.opencore.items.CustomItems;
import gg.drak.opencore.items.ItemToolsModule;
import gg.drak.opencore.leaderboards.LeaderboardsModule;
import gg.drak.opencore.locations.LocationService;
import gg.drak.opencore.msg.MsgModule;
import gg.drak.opencore.orders.OrdersModule;
import gg.drak.opencore.placeholders.PlaceholdersModule;
import gg.drak.opencore.placeholders.PlayerValues;
import gg.drak.opencore.time.TimeModule;
import gg.drak.opencore.profile.ProfileModule;
import gg.drak.opencore.punishments.PunishmentsModule;
import gg.drak.opencore.recipes.RecipesModule;
import gg.drak.opencore.reports.ReportsModule;
import gg.drak.opencore.rtp.RtpModule;
import gg.drak.opencore.scoreboard.ScoreboardModule;
import gg.drak.opencore.server.MaintenanceModule;
import gg.drak.opencore.server.ServerSettingsModule;
import gg.drak.opencore.selection.SelectionWand;
import gg.drak.opencore.spawn.SpawnModule;
import gg.drak.opencore.staff.InventoryStore;
import gg.drak.opencore.staff.StaffModule;
import gg.drak.opencore.stats.StatsModule;
import gg.drak.opencore.streaming.StreamingModule;
import gg.drak.opencore.teams.TeamModule;
import gg.drak.opencore.tpa.TpaModule;
import gg.drak.opencore.utility.UtilityModule;
import gg.drak.opencore.warps.WarpModule;
import gg.drak.opencore.sharded.ShardedItemsModule;
import gg.drak.opencore.shards.PlaytimeShardsModule;
import gg.drak.opencore.shards.ShardsModule;
import gg.drak.opencore.tags.TagModule;
import gg.drak.opencore.settings.PlayerSettings;
import gg.drak.opencore.teleport.TeleportService;
import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Text;
import gg.drak.opencore.util.ChatPrompt;
import host.plas.bou.BetterPlugin;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * OpenCore: the DonutSMP-style survival core.
 *
 * <p>Core services (config, messages, database, player data lifecycle, teleports) are
 * created first; every feature is a {@link Module} enabled in order after them. Each
 * edition is a subclass that adds its own modules after the shared ones through
 * {@link #addEditionModules()}, and may leave out the survival systems through
 * {@link #survival()}.
 */
public abstract class OpenCore extends BetterPlugin {
    @Getter @Setter
    private static OpenCore instance;

    @Getter
    private CoreConfig conf;
    @Getter
    private DatabaseConfig databaseConf;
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
    private GemsModule gems;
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
    private OrdersModule orders;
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
    private ChatModule chat;
    @Getter
    private StatsModule stats;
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
    private MaintenanceModule maintenance;
    @Getter
    private ServerSettingsModule serverSettings;
    @Getter
    private FfaModule ffa;

    @Override
    public void onBaseLoad() {
        instance = this;
        try {
            DataFolderMove.moveLegacyFolder();
        } catch (RuntimeException exception) {
            getLogger().log(java.util.logging.Level.SEVERE, "Could not check for a plugins/OpenDonut/ folder to move", exception);
        }
        // WorldGuard only accepts new flags before it enables.
        DoubleJumpModule.registerFlag();
    }

    @Override
    public void onBaseEnabled() {
        instance = this;
        Text.enable(this);
        PermissionHelper.applyToCommands(this);
        LegacyConfigs.moveAsideIfLegacy();
        ConfigFixer.fix();
        moveEditionConfigs();
        // Ahead of CoreConfig: it moves the database settings out of config.yml, which
        // CoreConfig would otherwise hold in memory and write back on its next save.
        databaseConf = new DatabaseConfig();
        conf = new CoreConfig();
        messages = new Messages();
        files = new ConfigFiles();
        database = new Database(databaseConf.section("database"));
        if (!database.isUsable()) {
            logSevere("The database is not reachable. Check the database section of database-config.yml; "
                    + "OpenCore features will fail until it is fixed.");
        }
        lifecycle = new PlayerLifecycle();
        teleports = new TeleportService();
        registerListener(lifecycle);
        registerListener(teleports);
        registerListener(new ChatPrompt());
        registerListener(new OpenDungeonsListener());

        playerSettings = add(new PlayerSettings());
        economy = addSurvival(EconomyModule::new);
        shards = addSurvival(ShardsModule::new);
        gems = addSurvival(GemsModule::new);
        voteCredits = addSurvival(VoteCreditsModule::new);
        tags = add(new TagModule());
        credits = addSurvival(CreditsModule::new);
        locations = add(new LocationService());
        addSurvival(BackModule::new);
        wand = addSurvival(SelectionWand::new);
        spawns = add(new SpawnModule());
        add(new WarpModule());
        add(new TpaModule());
        rtp = addSurvival(RtpModule::new);
        teams = addSurvival(TeamModule::new);
        homes = addSurvival(HomesModule::new);
        values = new PlayerValues();
        display = add(new DisplayModule());
        afk = addSurvival(AfkModule::new);
        addSurvival(PlaytimeShardsModule::new);
        combat = addSurvival(CombatModule::new);
        add(new MsgModule());
        chat = add(new ChatModule());
        stats = add(new StatsModule());
        leaderboards = add(new LeaderboardsModule());
        addSurvival(ProfileModule::new);
        add(new PlaceholdersModule());
        add(new ScoreboardModule());
        add(new GameplayModule());
        add(new DoubleJumpModule());
        addSurvival(AntiHealthIndicatorModule::new);
        inventories = add(new InventoryStore());
        staff = add(new StaffModule());
        enderChests = addSurvival(EnderChestModule::new);
        backups = addSurvival(InventoryBackupModule::new);
        add(new PunishmentsModule());
        add(new ReportsModule());
        addSurvival(ItemToolsModule::new);
        add(new UtilityModule());
        add(new InfoMenusModule());
        maintenance = add(new MaintenanceModule());
        serverSettings = add(new ServerSettingsModule());
        add(new AdminModule());
        add(new StrictOpModule());
        add(new StreamingModule());
        add(new AliasModule());
        addSurvival(RecipesModule::new);
        addSurvival(ShardedItemsModule::new);
        crates = addSurvival(CratesModule::new);
        ffa = addSurvival(FfaModule::new);
        add(new TimeModule());
        orders = addSurvival(OrdersModule::new);
        addEditionModules();

        for (Module module : modules) {
            try {
                module.enable();
            } catch (Throwable throwable) {
                logSevere("Failed to enable " + module.getClass().getSimpleName(), throwable);
            }
        }
        // Tables exist once every module is enabled; the 2.x import fills them before any player loads.
        if (legacyMigration().run()) {
            for (Module module : modules) {
                try {
                    module.reloadStoredData();
                } catch (Throwable throwable) {
                    logSevere("Failed to reload data of " + module.getClass().getSimpleName(), throwable);
                }
            }
        }
        lifecycle.loadOnline();
        logInfo("OpenCore " + getDescription().getVersion() + " enabled with " + modules.size() + " modules.");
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
        Text.disable();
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

    /**
     * Adds this edition's own modules with {@link #add(Module)}. They enable after every
     * shared module, in the order added.
     */
    protected abstract void addEditionModules();

    /**
     * Moves this edition's settings out of an older {@code config.yml} into their own files.
     * Runs before {@code config.yml} is loaded, so the moved keys are not written back.
     */
    protected void moveEditionConfigs() {
    }

    /** The 2.x data import, which an edition extends with steps for its own tables. */
    protected LegacyMigration legacyMigration() {
        return new LegacyMigration();
    }

    /**
     * Whether this edition runs the survival systems: economies and currencies, crates,
     * homes, {@code /back}, RTP, teams, AFK, combat tag, FFA, item tools and the like. Their
     * getters return null in an edition without them, so shared code null-checks them.
     */
    public boolean survival() {
        return true;
    }

    protected <M extends Module> M add(M module) {
        modules.add(module);
        return module;
    }

    /** Adds the module {@code factory} makes when this edition is a {@link #survival()} one, else returns null. */
    private <M extends Module> M addSurvival(Supplier<M> factory) {
        return survival() ? add(factory.get()) : null;
    }
}
