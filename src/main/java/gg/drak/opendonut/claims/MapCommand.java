package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.bukkit.Chunk;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class MapCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.claims.map";
   private static final int RADIUS = 5;

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to view the claim map."));
         return true;
      }

      ClaimsService service = ClaimsService.getInstance();
      if (service == null) {
         player.sendMessage(LegacyColors.color("#FF5555Claims are not enabled."));
         return true;
      }

      Chunk center = player.getLocation().getChunk();
      String world = center.getWorld().getName();
      int centerX = center.getX();
      int centerZ = center.getZ();
      ITeam playerTeam = LandScoreHelper.resolveTeam(player.getUniqueId());
      String ownTeam = playerTeam == null ? null : playerTeam.getName();

      player.sendMessage(LegacyColors.color("#38C1FCClaim Map #AAAAAA(center = you)"));
      for (int dz = -RADIUS; dz <= RADIUS; dz++) {
         StringBuilder row = new StringBuilder();
         for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            int chunkX = centerX + dx;
            int chunkZ = centerZ + dz;
            char symbol = '.';
            String color = "#555555";

            if (dx == 0 && dz == 0) {
               symbol = '+';
               color = "#FFFF55";
            } else {
               Optional<ClaimChunk> claim = service.getClaim(world, chunkX, chunkZ);
               if (claim.isPresent()) {
                  if (ownTeam != null && ownTeam.equalsIgnoreCase(claim.get().getTeamName())) {
                     symbol = 'O';
                     color = "#00FC88";
                  } else {
                     symbol = 'X';
                     color = "#FF5555";
                  }
               }
            }
            row.append(LegacyColors.color(color)).append(symbol).append(' ');
         }
         player.sendMessage(row.toString());
      }
      player.sendMessage(LegacyColors.color("#AAAAAA#00FC88O#AAAAAA = your team  #FF5555X#AAAAAA = other  #FFFF55+#AAAAAA = you"));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}
