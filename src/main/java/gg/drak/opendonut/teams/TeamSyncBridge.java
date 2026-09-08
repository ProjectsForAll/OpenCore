package gg.drak.opendonut.teams;

import gg.drak.opendonut.util.LegacyColors;
import java.util.UUID;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.ClickEvent.Action;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import skido.KKKoOoOoOK;
import skido.KKo0o0K;
import gg.drak.opendonut.util.ChatText;
import skido.o0o0KoOKoOK;
import skido.oOKoOoOK;
import skido.oOoOo0KoOoOK;

public final class TeamSyncBridge {
   private static final int TEAM_INVITES_SLOT = 30;
   private static volatile TeamSyncDispatcher dispatcher;

   private TeamSyncBridge() {
   }

   public static void setDispatcher(TeamSyncDispatcher var0) {
      dispatcher = var0;

      try {
         if (var0 != null) {
            gg.drak.opendonut.DonutSMPCore.getInstance()
               .getLogger()
               .info("Team cross-server dispatcher installed by " + var0.getClass().getSimpleName() + ".");
         }
      } catch (Throwable var2) {
      }
   }

   public static boolean hasDispatcher() {
      return dispatcher != null;
   }

   public static boolean tryDispatchInvite(Player var0, String var1, String var2) {
      TeamSyncDispatcher var3 = dispatcher;
      if (var3 == null) {
         return false;
      } else {
         try {
            return var3.dispatchCrossServerInvite(var0, var1, var2);
         } catch (Throwable var7) {
            Throwable var4 = var7;

            try {
               gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning("[Teams] dispatchCrossServerInvite failed: " + var4.getMessage());
            } catch (Throwable var6) {
            }

            return false;
         }
      }
   }

   public static void publishTeamChanged(String var0, UUID var1, boolean var2) {
      TeamSyncDispatcher var3 = dispatcher;
      if (var3 != null) {
         try {
            var3.publishTeamChanged(var0, var1, var2);
         } catch (Throwable var7) {
            Throwable var4 = var7;

            try {
               gg.drak.opendonut.DonutSMPCore.getInstance().getLogger().warning("[Teams] publishTeamChanged failed: " + var4.getMessage());
            } catch (Throwable var6) {
            }
         }
      }
   }

   public static void onIncomingInvite(String var0, String var1, String var2) {
      Player var3 = Bukkit.getPlayerExact(var1);
      if (var3 != null && var3.isOnline()) {
         try {
            if (!KKo0o0K.getInstance().isEnabled(var3, 30)) {
               return;
            }
         } catch (Throwable var12) {
         }

         KKKoOoOoOK var4 = KKKoOoOoOK.getInstance();
         o0o0KoOKoOK var5 = var4.getTeam(var2);
         if (var5 == null) {
            var4.reloadTeam(var2);
            var5 = var4.getTeam(var2);
         }

         if (var5 != null) {
            if (!oOoOo0KoOoOK.hasInvite(var3.getUniqueId())) {
               oOoOo0KoOoOK.addInvite(var3, var5);
               String var6 = "#2399FF" + var0;
               String var7 = "#2399FF" + var5.getName();
               TextComponent var8 = new TextComponent(
                  TextComponent.fromLegacyText(LegacyColors.color(var6 + " &7invited you to the team " + var7 + " &8[CLICK TO ACCEPT]"))
               );
               var8.setClickEvent(new ClickEvent(Action.RUN_COMMAND, "/team accept"));
               var3.spigot().sendMessage(var8);
               Player var9 = var3;

               try {
                  oOKoOoOK.getInstance().runAtEntity(var9, () -> {
                     try {
                        var9.playSound(var9.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0F, 1.4F);
                     } catch (Throwable var2x) {
                     }
                  });
               } catch (Throwable var11) {
               }
            }
         }
      }
   }

   public static void onIncomingTeamChanged(String var0, UUID var1, boolean var2) {
      KKKoOoOoOK var3 = KKKoOoOoOK.getInstance();
      if (var2 && var0 != null) {
         var3.dropTeamFromCache(var0);
      } else {
         if (var0 != null) {
            var3.reloadTeam(var0);
         }

         if (var1 != null) {
            oOoOo0KoOoOK.removeInvite(var1);
         }
      }
   }
}
