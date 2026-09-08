package gg.drak.opendonut.bounty;

import gg.drak.opendonut.util.LegacyColors;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import skido.Ko0o0o0K;
import gg.drak.opendonut.util.ChatText;

public final class BountySyncBridge {
   private static volatile BountySyncDispatcher dispatcher;

   private BountySyncBridge() {
   }

   public static void setDispatcher(BountySyncDispatcher var0) {
      dispatcher = var0;

      try {
         if (var0 != null) {
            gg.drak.opendonut.DonutSMPCore.getInstance()
               .getLogger()
               .info("Bounty cross-server dispatcher installed by " + var0.getClass().getSimpleName() + ".");
         }
      } catch (Throwable var2) {
      }
   }

   public static boolean hasDispatcher() {
      return dispatcher != null;
   }

   public static void publishBountyChanged(UUID var0, String var1, double var2, String var4, double var5) {
      BountySyncDispatcher var7 = dispatcher;
      if (var7 != null) {
         try {
            var7.publishBountyChanged(var0, var1, var2, var4, var5);
         } catch (Throwable var11) {
            Throwable var8 = var11;

            try {
               gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning("[Bounty] publishBountyChanged failed: " + var8.getMessage());
            } catch (Throwable var10) {
            }
         }
      }
   }

   public static void publishBountyKill(String var0, String var1, double var2) {
      BountySyncDispatcher var4 = dispatcher;
      if (var4 != null) {
         try {
            var4.publishBountyKill(var0, var1, var2);
         } catch (Throwable var8) {
            Throwable var5 = var8;

            try {
               gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning("[Bounty] publishBountyKill failed: " + var5.getMessage());
            } catch (Throwable var7) {
            }
         }
      }
   }

   public static void onIncomingBountyChanged(UUID var0, String var1, double var2, String var4, double var5) {
      try {
         Ko0o0o0K.getInstance().reloadBounty(var0);
      } catch (Throwable var10) {
         Throwable var7 = var10;

         try {
            gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning("[Bounty] reloadBounty failed: " + var7.getMessage());
         } catch (Throwable var9) {
         }
      }

      if (var5 > 0.0 && var4 != null && !var4.isEmpty()) {
         Player var11 = Bukkit.getPlayer(var0);
         if (var11 == null && var1 != null) {
            var11 = Bukkit.getPlayerExact(var1);
         }

         if (var11 != null && var11.isOnline()) {
            String var8 = "#00A6FF" + var4 + " #AAAAAAadded #FF0000" + ChatText.formatPrice(var5) + " #AAAAAAto your bounty.";
            var11.sendMessage(LegacyColors.color(var8));
            ChatText.sendActionBar(var11, var8);
         }
      }
   }

   public static void onIncomingBountyKill(String var0, String var1, double var2) {
      String var4 = "#FF0000☠ " + var0 + " was slain by " + (var1 != null && !var1.isEmpty() ? var1 : "unknown");

      for (Player var6 : Bukkit.getOnlinePlayers()) {
         var6.sendMessage(LegacyColors.color(var4));
      }

      try {
         Ko0o0o0K.getInstance().dropBountyByName(var0);
      } catch (Throwable var7) {
      }
   }
}
