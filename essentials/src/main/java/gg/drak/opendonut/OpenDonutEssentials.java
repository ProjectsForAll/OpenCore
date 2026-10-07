package gg.drak.opendonut;

import gg.drak.opendonut.bounty.BountyModule;
import gg.drak.opendonut.collections.CollectionsModule;
import gg.drak.opendonut.community.CommunityGoalsModule;
import gg.drak.opendonut.karma.KarmaModule;
import gg.drak.opendonut.migration.EssentialsMigration;
import gg.drak.opendonut.migration.LegacyMigration;
import gg.drak.opendonut.orders.OrdersModule;
import gg.drak.opendonut.pacifism.PacifismModule;
import gg.drak.opendonut.progression.ProgressionModule;
import gg.drak.opendonut.shards.AfkShardsModule;
import gg.drak.opendonut.slayer.SlayerModule;
import gg.drak.opendonut.toggles.ServerTogglesModule;
import lombok.Getter;

/**
 * OpenDonut's essentials edition: the shared survival core plus the systems recoded from
 * 2.x — progression and stars, karma, collections, bounties, pacifism, server toggles,
 * community goals, buy orders, and shards earned by being AFK — plus slayer (kills per mob).
 *
 * <p>Each of those modules plugs into the shared features (placeholders, chat, {@code /stats},
 * leaderboards, {@code /wipe}) through their registries when it enables.
 */
public final class OpenDonutEssentials extends OpenDonut {
    @Getter
    private ProgressionModule progression;
    @Getter
    private KarmaModule karma;
    @Getter
    private CollectionsModule collections;
    @Getter
    private SlayerModule slayer;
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

    /** The running plugin as the essentials edition. */
    public static OpenDonutEssentials get() {
        return (OpenDonutEssentials) getInstance();
    }

    @Override
    protected void addEditionModules() {
        add(new AfkShardsModule());
        progression = add(new ProgressionModule());
        karma = add(new KarmaModule());
        collections = add(new CollectionsModule());
        slayer = add(new SlayerModule());
        bounties = add(new BountyModule());
        pacifism = add(new PacifismModule());
        toggles = add(new ServerTogglesModule());
        communityGoals = add(new CommunityGoalsModule());
        orders = add(new OrdersModule());
    }

    @Override
    protected LegacyMigration legacyMigration() {
        return new EssentialsMigration();
    }
}
