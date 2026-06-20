package gg.drak.opendonut.lobby;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.flags.Flag;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.flags.registry.FlagConflictException;
import com.sk89q.worldguard.protection.flags.registry.FlagRegistry;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class DoubleJumpWorldGuard {
   public static final String FLAG_NAME = "double-jump-allowed";
   private static StateFlag allowed;
   private static boolean available;

   private DoubleJumpWorldGuard() {
   }

   public static void registerFlag() {
      try {
         Class.forName("com.sk89q.worldguard.WorldGuard");
         FlagRegistry registry = WorldGuard.getInstance().getFlagRegistry();
         StateFlag flag = new StateFlag(FLAG_NAME, false);
         try {
            registry.register(flag);
            allowed = flag;
         } catch (FlagConflictException conflict) {
            Flag<?> existing = registry.get(FLAG_NAME);
            if (existing instanceof StateFlag stateFlag) {
               allowed = stateFlag;
            } else {
               throw conflict;
            }
         }
         available = allowed != null;
      } catch (Throwable ex) {
         available = false;
         allowed = null;
      }
   }

   static void ensureAvailable() {
      if (available) {
         return;
      }
      if (Bukkit.getPluginManager().getPlugin("WorldGuard") == null) {
         return;
      }

      try {
         Flag<?> existing = WorldGuard.getInstance().getFlagRegistry().get(FLAG_NAME);
         if (existing instanceof StateFlag stateFlag) {
            allowed = stateFlag;
            available = true;
         }
      } catch (Throwable ignored) {
      }
   }

   static boolean isAllowed(Player player) {
      ensureAvailable();
      if (!available || allowed == null) {
         return false;
      }

      RegionQuery query = WorldGuard.getInstance().getPlatform().getRegionContainer().createQuery();
      LocalPlayer localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
      return query.testState(BukkitAdapter.adapt(player.getLocation()), localPlayer, allowed);
   }
}
