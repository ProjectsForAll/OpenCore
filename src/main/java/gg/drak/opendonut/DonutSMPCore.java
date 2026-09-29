package gg.drak.opendonut;

import gg.drak.opendonut.admin.AdminModule;
import gg.drak.opendonut.afk.AfkModule;
import gg.drak.opendonut.aliases.AliasModule;
import gg.drak.opendonut.back.BackModule;
import gg.drak.opendonut.backup.InventoryBackupModule;
import gg.drak.opendonut.chat.ChatModule;
import gg.drak.opendonut.combat.CombatModule;
import gg.drak.opendonut.config.ConfigFiles;
import gg.drak.opendonut.config.CoreConfig;
import gg.drak.opendonut.config.LegacyConfigs;
import gg.drak.opendonut.config.Messages;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.credits.CreditsModule;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.display.DisplayModule;
import gg.drak.opendonut.economy.EconomyModule;
import gg.drak.opendonut.enderchest.EnderChestModule;
import gg.drak.opendonut.gameplay.AntiHealthIndicatorModule;
import gg.drak.opendonut.gameplay.DoubleJumpModule;
import gg.drak.opendonut.gameplay.GameplayModule;
import gg.drak.opendonut.homes.HomesModule;
import gg.drak.opendonut.info.InfoMenusModule;
import gg.drak.opendonut.items.ItemToolsModule;
import gg.drak.opendonut.leaderboards.LeaderboardsModule;
import gg.drak.opendonut.locations.LocationService;
import gg.drak.opendonut.msg.MsgModule;
import gg.drak.opendonut.placeholders.PlaceholdersModule;
import gg.drak.opendonut.placeholders.PlayerValues;
import gg.drak.opendonut.profile.ProfileModule;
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
import gg.drak.opendonut.shards.ShardsModule;
import gg.drak.opendonut.tags.TagModule;
import gg.drak.opendonut.settings.PlayerSettings;
import gg.drak.opendonut.teleport.TeleportService;
import gg.drak.opendonut.util.ChatPrompt;
import host.plas.bou.BetterPlugin;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * OpenDonut: the DonutSMP-style survival core.
 *
 * <p>Core services (config, messages, database, player data lifecycle, teleports) are
 * created first; every feature is a {@link Module} enabled in order after them.
 */
public final class DonutSMPCore extends BetterPlugin {
    private static DonutSMPCore instance;

    private CoreConfig conf;
    private Messages messages;
    private ConfigFiles files;
    private Database database;
    private PlayerLifecycle lifecycle;
    private TeleportService teleports;
    private final List<Module> modules = new ArrayList<>();

    private PlayerSettings playerSettings;
    private EconomyModule economy;
    private ShardsModule shards;
    private TagModule tags;
    private CreditsModule credits;
    private LocationService locations;
    private SelectionWand wand;
    private SpawnModule spawns;
    private TeamModule teams;
    private HomesModule homes;
    private RtpModule rtp;
    private PlayerValues values;
    private DisplayModule display;
    private AfkModule afk;
    private CombatModule combat;
    private StatsModule stats;
    private LeaderboardsModule leaderboards;
    private InventoryStore inventories;
    private StaffModule staff;
    private EnderChestModule enderChests;
    private InventoryBackupModule backups;

    public static DonutSMPCore getInstance() {
        return instance;
    }

    @Override
    public void onBaseLoad() {
        instance = this;
        // WorldGuard only accepts new flags before it enables.
        DoubleJumpModule.registerFlag();
    }

    @Override
    public void onBaseEnabled() {
        instance = this;
        LegacyConfigs.moveAsideIfLegacy(getDataFolder(), getLogger());
        conf = new CoreConfig(this);
        messages = new Messages(this);
        files = new ConfigFiles(this);
        database = new Database(this, conf.section("database"));
        if (!database.isUsable()) {
            getLogger().severe("The database is not reachable. Check the database section of config.yml; "
                    + "OpenDonut features will fail until it is fixed.");
        }
        lifecycle = new PlayerLifecycle(getLogger(), database);
        teleports = new TeleportService(this);
        registerListener(lifecycle);
        registerListener(teleports);
        registerListener(new ChatPrompt());

        playerSettings = add(new PlayerSettings(this));
        economy = add(new EconomyModule(this));
        shards = add(new ShardsModule(this));
        tags = add(new TagModule(this));
        credits = add(new CreditsModule(this, tags));
        locations = add(new LocationService(this));
        add(new BackModule(this, locations));
        wand = add(new SelectionWand(this));
        spawns = add(new SpawnModule(this, wand));
        add(new WarpModule(this));
        add(new TpaModule(this));
        rtp = add(new RtpModule(this, wand));
        teams = add(new TeamModule(this));
        homes = add(new HomesModule(this, teams));
        values = new PlayerValues(this);
        display = add(new DisplayModule(this));
        afk = add(new AfkModule(this));
        combat = add(new CombatModule(this));
        add(new MsgModule(this));
        add(new ChatModule(this, display, values));
        stats = add(new StatsModule(this));
        leaderboards = add(new LeaderboardsModule(this, stats));
        add(new ProfileModule(this, leaderboards));
        add(new PlaceholdersModule(this));
        add(new ScoreboardModule(this));
        add(new GameplayModule(this));
        add(new DoubleJumpModule(this));
        add(new AntiHealthIndicatorModule(this));
        inventories = add(new InventoryStore(this));
        staff = add(new StaffModule(this));
        enderChests = add(new EnderChestModule(this));
        backups = add(new InventoryBackupModule(this));
        add(new PunishmentsModule(this));
        add(new ReportsModule(this));
        add(new ItemToolsModule(this));
        add(new UtilityModule(this));
        add(new InfoMenusModule(this));
        add(new AdminModule(this));
        add(new StreamingModule(this));
        add(new AliasModule(this));
        add(new RecipesModule(this));

        for (Module module : modules) {
            try {
                module.enable();
            } catch (Throwable throwable) {
                getLogger().log(Level.SEVERE, "Failed to enable " + module.getClass().getSimpleName(), throwable);
            }
        }
        lifecycle.loadOnline();
        getLogger().info("OpenDonut " + getPluginMeta().getVersion() + " enabled with " + modules.size() + " modules.");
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
                getLogger().log(Level.SEVERE, "Failed to disable " + modules.get(i).getClass().getSimpleName(), throwable);
            }
        }
        modules.clear();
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
                getLogger().log(Level.SEVERE, "Failed to reload " + module.getClass().getSimpleName(), throwable);
            }
        }
    }

    private <M extends Module> M add(M module) {
        modules.add(module);
        return module;
    }

    public CoreConfig conf() {
        return conf;
    }

    public Messages messages() {
        return messages;
    }

    public ConfigFiles files() {
        return files;
    }

    public Database database() {
        return database;
    }

    public PlayerLifecycle lifecycle() {
        return lifecycle;
    }

    public TeleportService teleports() {
        return teleports;
    }

    public PlayerSettings playerSettings() {
        return playerSettings;
    }

    public EconomyModule economy() {
        return economy;
    }

    public ShardsModule shards() {
        return shards;
    }

    public TagModule tags() {
        return tags;
    }

    public CreditsModule credits() {
        return credits;
    }

    public LocationService locations() {
        return locations;
    }

    public SpawnModule spawns() {
        return spawns;
    }

    public TeamModule teams() {
        return teams;
    }

    public HomesModule homes() {
        return homes;
    }

    public RtpModule rtp() {
        return rtp;
    }

    public PlayerValues values() {
        return values;
    }

    public DisplayModule display() {
        return display;
    }

    public AfkModule afk() {
        return afk;
    }

    public CombatModule combat() {
        return combat;
    }

    public StatsModule stats() {
        return stats;
    }

    public LeaderboardsModule leaderboards() {
        return leaderboards;
    }

    public InventoryStore inventories() {
        return inventories;
    }

    public StaffModule staff() {
        return staff;
    }

    public EnderChestModule enderChests() {
        return enderChests;
    }

    public InventoryBackupModule backups() {
        return backups;
    }
}
