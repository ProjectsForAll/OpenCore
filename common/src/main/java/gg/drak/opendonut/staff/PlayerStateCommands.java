package gg.drak.opendonut.staff;

import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.experimental.UtilityClass;
import org.bukkit.GameMode;

/**
 * The self-or-other staff toggles and restores: {@code /heal}, {@code /feed},
 * {@code /extinguish}, {@code /air}, {@code /fly}, {@code /flyspeed}, {@code /god},
 * {@code /notarget} and the game mode shortcuts. Each works on offline players by queueing the change.
 */
@UtilityClass
class PlayerStateCommands {
    /**
     * Flips an offline player's god, fly or no-target state by queueing the opposite of what
     * they would join with, then reports the result back on the main thread.
     */
    private static void toggleOffline(StaffCommand command, CommandContext ctx, StaffCommand.Target target,
                                      StaffModule.Pending action, String key) {
        UUID uuid = target.offline().getUniqueId();
        command.staff.offlineFlag(uuid, action).thenAccept(current -> TaskManager.runTask(() -> {
            boolean enable = !current;
            command.staff.queue(uuid, action, String.valueOf(enable));
            command.report(ctx, target, key + (enable ? "-enabled" : "-disabled"));
        }));
    }

    /** {@code /heal|/feed|/extinguish|/air (player)} */
    static final class Restore extends StaffCommand {
        private final StaffModule.Pending action;
        private final String key;

        Restore(String name, StaffModule.Pending action) {
            super(name);
            this.action = action;
            this.key = name;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() != null) {
                staff.apply(target.online(), action, null);
            } else {
                staff.queue(target.offline().getUniqueId(), action, null);
            }
            report(ctx, target, key);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }

    /** {@code /fly (player)} */
    static final class Fly extends StaffCommand {
        Fly() {
            super("fly");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() == null) {
                toggleOffline(this, ctx, target, StaffModule.Pending.FLY, "fly");
                return;
            }
            boolean enable = !gg.drak.opendonut.gameplay.StaffFlight.has(target.online().getUniqueId());
            staff.setFlight(target.online(), enable);
            report(ctx, target, enable ? "fly-enabled" : "fly-disabled");
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }

    /** {@code /flyspeed <1-10> (player)} */
    static final class FlySpeed extends StaffCommand {
        FlySpeed() {
            super("flyspeed");
        }

        @Override
        protected void execute(CommandContext ctx) {
            int speed = ctx.getIntArg(0).orElse(-1);
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.flyspeed-usage");
                return;
            }
            if (speed < 1 || speed > 10) {
                msg(ctx, "staff.flyspeed-range");
                return;
            }
            Target target = target(ctx, 1, true);
            if (target == null) {
                return;
            }
            String value = String.valueOf(speed / 10.0F);
            if (target.online() != null) {
                staff.apply(target.online(), StaffModule.Pending.FLYSPEED, value);
            } else {
                staff.queue(target.offline().getUniqueId(), StaffModule.Pending.FLYSPEED, value);
            }
            report(ctx, target, "flyspeed", "speed", speed);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"), arg(ctx, 0));
            }
            return playerCompletion(ctx, 1);
        }
    }

    /** {@code /god (player)} */
    static final class God extends StaffCommand {
        God() {
            super("god");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() == null) {
                toggleOffline(this, ctx, target, StaffModule.Pending.GOD, "god");
                return;
            }
            boolean enable = !staff.isGod(target.online().getUniqueId());
            staff.setGod(target.online().getUniqueId(), enable);
            report(ctx, target, enable ? "god-enabled" : "god-disabled");
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }

    /** {@code /notarget (target)}: whether mobs may target the player. */
    static final class NoTarget extends StaffCommand {
        NoTarget() {
            super("notarget");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() == null) {
                toggleOffline(this, ctx, target, StaffModule.Pending.NOTARGET, "notarget");
                return;
            }
            boolean enable = !staff.isNoTarget(target.online().getUniqueId());
            staff.setNoTarget(target.online().getUniqueId(), enable);
            report(ctx, target, enable ? "notarget-enabled" : "notarget-disabled");
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }

    /** {@code /gmc|/gms|/gma|/gmsp (player)} */
    static final class Gamemode extends StaffCommand {
        private final GameMode mode;

        Gamemode(String name, GameMode mode) {
            super(name);
            this.mode = mode;
        }

        @Override
        protected void execute(CommandContext ctx) {
            Target target = target(ctx, 0, true);
            if (target == null) {
                return;
            }
            if (target.online() != null) {
                target.online().setGameMode(mode);
            } else {
                staff.queue(target.offline().getUniqueId(), StaffModule.Pending.GAMEMODE, mode.name());
            }
            report(ctx, target, "gamemode", "mode", mode.name().toLowerCase(Locale.ROOT));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return playerCompletion(ctx, 0);
        }
    }
}
