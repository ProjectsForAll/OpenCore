package gg.drak.opendonut.staff;

import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import lombok.experimental.UtilityClass;
import org.bukkit.GameMode;

/**
 * The self-or-other staff toggles and restores: {@code /heal}, {@code /feed},
 * {@code /extinguish}, {@code /air}, {@code /fly}, {@code /flyspeed}, {@code /god},
 * {@code /notarget} and the game mode shortcuts. Each works on offline players by queueing the change.
 */
@UtilityClass
class PlayerStateCommands {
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
            boolean enable;
            if (target.online() != null) {
                enable = !gg.drak.opendonut.gameplay.StaffFlight.has(target.online().getUniqueId());
                staff.setFlight(target.online(), enable);
            } else {
                enable = true;
                staff.queue(target.offline().getUniqueId(), StaffModule.Pending.FLY, "true");
            }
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
            boolean enable = !staff.isGod(target.offline().getUniqueId());
            if (target.online() != null) {
                staff.setGod(target.online().getUniqueId(), enable);
            } else {
                staff.queue(target.offline().getUniqueId(), StaffModule.Pending.GOD, String.valueOf(enable));
            }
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
            boolean enable = !staff.isNoTarget(target.offline().getUniqueId());
            if (target.online() != null) {
                staff.setNoTarget(target.online().getUniqueId(), enable);
            } else {
                staff.queue(target.offline().getUniqueId(), StaffModule.Pending.NOTARGET, String.valueOf(enable));
            }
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
