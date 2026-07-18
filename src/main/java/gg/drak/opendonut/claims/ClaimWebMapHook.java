package gg.drak.opendonut.claims;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

/**
 * Soft integration stub for Dynmap / BlueMap / squaremap.
 * Registers a note in the log when a supported map plugin is present;
 * claim overlays can be expanded later without changing the claims API.
 */
public final class ClaimWebMapHook {
   private ClaimWebMapHook() {
   }

   public static void register(DonutSMPCore plugin) {
      if (!plugin.getConfig().getBoolean("claims.web-map.enabled", true)) {
         return;
      }

      StringBuilder found = new StringBuilder();
      for (String name : new String[]{"dynmap", "BlueMap", "squaremap"}) {
         Plugin mapPlugin = Bukkit.getPluginManager().getPlugin(name);
         if (mapPlugin != null && mapPlugin.isEnabled()) {
            if (!found.isEmpty()) {
               found.append(", ");
            }
            found.append(name);
         }
      }

      if (found.isEmpty()) {
         plugin.getLogger().info("[Claims] No Dynmap/BlueMap/squaremap found; web map overlay skipped.");
         return;
      }

      plugin.getLogger().info("[Claims] Web map plugin(s) detected (" + found + "). Claim markers use chat /map; overlay API hook ready.");
      // Future: push claim rectangles to the detected map API using ClaimsService claim cache.
   }
}
