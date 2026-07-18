package gg.drak.opendonut.claims;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.util.LegacyColors;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Land bank, per-chunk upkeep, and simple member taxes.
 */
public final class ClaimEconomyService {
   private static ClaimEconomyService instance;

   private final ClaimsRepository repository;
   private final ClaimsConfig config;
   private BukkitTask upkeepTask;

   public ClaimEconomyService(JavaPlugin plugin, ClaimsRepository repository, ClaimsConfig config) {
      this.repository = repository;
      this.config = config;
      instance = this;
      long intervalTicks = Math.max(20L * 60L, config.upkeepIntervalMinutes() * 60L * 20L);
      this.upkeepTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickUpkeep, intervalTicks, intervalTicks);
   }

   public static ClaimEconomyService getInstance() {
      return instance;
   }

   public void shutdown() {
      if (this.upkeepTask != null) {
         this.upkeepTask.cancel();
         this.upkeepTask = null;
      }
   }

   public void handleBankCommand(Player player, String sub, String[] args) {
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null) {
         player.sendMessage(LegacyColors.color("#FF5555You must be in a team."));
         return;
      }
      ClaimsService claims = ClaimsService.getInstance();
      double balance = this.repository.getBankBalance(team.getName());

      if ("balance".equalsIgnoreCase(sub) || "bank".equalsIgnoreCase(sub) && args.length == 0) {
         player.sendMessage(LegacyColors.color("#38C1FCTeam bank: #FFFFFF" + format(balance)));
         return;
      }

      if ("deposit".equalsIgnoreCase(sub) || ("bank".equalsIgnoreCase(sub) && args.length >= 1 && "deposit".equalsIgnoreCase(args[0]))) {
         String amountArg = "deposit".equalsIgnoreCase(sub) ? (args.length >= 1 ? args[0] : null)
            : (args.length >= 2 ? args[1] : null);
         if (amountArg == null) {
            player.sendMessage(LegacyColors.color("#FF5555Usage: /lands deposit <amount>"));
            return;
         }
         double amount = parseAmount(amountArg);
         if (amount <= 0) {
            player.sendMessage(LegacyColors.color("#FF5555Enter a positive amount."));
            return;
         }
         Economy economy = DonutSMPCore.getInstance().getEconomy();
         if (economy == null || !economy.has(player, amount)) {
            player.sendMessage(LegacyColors.color("#FF5555Not enough money."));
            return;
         }
         economy.withdrawPlayer(player, amount);
         this.repository.setBankBalance(team.getName(), balance + amount);
         player.sendMessage(LegacyColors.color("#00FC88Deposited #FFFFFF" + format(amount) + "#00FC88."));
         return;
      }

      if ("withdraw".equalsIgnoreCase(sub) || ("bank".equalsIgnoreCase(sub) && args.length >= 1 && "withdraw".equalsIgnoreCase(args[0]))) {
         if (claims == null || !claims.hasFlag(player, team.getName(), ClaimFlag.BANK_WITHDRAW)) {
            player.sendMessage(LegacyColors.color("#FF5555You cannot withdraw from the bank."));
            return;
         }
         String amountArg = "withdraw".equalsIgnoreCase(sub) ? (args.length >= 1 ? args[0] : null)
            : (args.length >= 2 ? args[1] : null);
         if (amountArg == null) {
            player.sendMessage(LegacyColors.color("#FF5555Usage: /lands withdraw <amount>"));
            return;
         }
         double amount = parseAmount(amountArg);
         if (amount <= 0 || amount > balance) {
            player.sendMessage(LegacyColors.color("#FF5555Invalid amount."));
            return;
         }
         Economy economy = DonutSMPCore.getInstance().getEconomy();
         if (economy == null) {
            player.sendMessage(LegacyColors.color("#FF5555Economy is unavailable."));
            return;
         }
         this.repository.setBankBalance(team.getName(), balance - amount);
         economy.depositPlayer(player, amount);
         player.sendMessage(LegacyColors.color("#00FC88Withdrew #FFFFFF" + format(amount) + "#00FC88."));
      }
   }

   public void handleCommand(Player player, String sub, String[] args) {
      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null) {
         player.sendMessage(LegacyColors.color("#FF5555You must be in a team."));
         return;
      }
      ClaimsService claims = ClaimsService.getInstance();
      int chunks = claims == null ? 0 : claims.countClaims(team.getName());
      double upkeep = chunks * this.config.upkeepPerChunk();
      double tax = this.config.taxPerMember() * Math.max(0, team.getMemberCount() - 1);

      if ("upkeep".equalsIgnoreCase(sub)) {
         player.sendMessage(LegacyColors.color(
            "#38C1FCUpkeep: #FFFFFF" + format(upkeep)
               + " #AAAAAA(" + chunks + " chunks x " + format(this.config.upkeepPerChunk()) + ")"
         ));
         player.sendMessage(LegacyColors.color(
            "#38C1FCBank: #FFFFFF" + format(this.repository.getBankBalance(team.getName()))
         ));
         return;
      }

      player.sendMessage(LegacyColors.color(
         "#38C1FCMember tax: #FFFFFF" + format(tax)
            + " #AAAAAA(per upkeep cycle; leaders are exempt)"
      ));
      if (args.length >= 1 && "collect".equalsIgnoreCase(args[0])) {
         if (!team.isLeader(player.getUniqueId())) {
            player.sendMessage(LegacyColors.color("#FF5555Only the team leader can collect taxes."));
            return;
         }
         this.collectTaxes(team);
         player.sendMessage(LegacyColors.color("#00FC88Tax collection attempted for online members."));
      }
   }

   private void tickUpkeep() {
      ClaimsService claims = ClaimsService.getInstance();
      if (claims == null || this.config.upkeepPerChunk() <= 0) {
         return;
      }
      for (String teamName : claims.allClaimedTeamNames()) {
         int chunks = claims.countClaims(teamName);
         if (chunks <= 0) {
            continue;
         }
         double cost = chunks * this.config.upkeepPerChunk();
         double balance = this.repository.getBankBalance(teamName);
         if (balance >= cost) {
            this.repository.setBankBalance(teamName, balance - cost);
         } else if (this.config.unclaimOnFailedUpkeep()) {
            claims.unclaimAll(teamName);
            Bukkit.broadcastMessage(LegacyColors.color(
               "#FF5555Team #FFFFFF" + teamName + "#FF5555 lost claims due to unpaid upkeep."
            ));
         }
      }
   }

   private void collectTaxes(ITeam team) {
      Economy economy = DonutSMPCore.getInstance().getEconomy();
      if (economy == null || this.config.taxPerMember() <= 0) {
         return;
      }
      double perMember = this.config.taxPerMember();
      double collected = 0;
      UUID leader = team.getLeader();
      for (UUID member : team.getMembers()) {
         if (member.equals(leader)) {
            continue;
         }
         Player online = Bukkit.getPlayer(member);
         if (online == null || !economy.has(online, perMember)) {
            continue;
         }
         economy.withdrawPlayer(online, perMember);
         collected += perMember;
      }
      if (collected > 0) {
         double balance = this.repository.getBankBalance(team.getName());
         this.repository.setBankBalance(team.getName(), balance + collected);
      }
   }

   private static double parseAmount(String raw) {
      try {
         return Double.parseDouble(raw);
      } catch (NumberFormatException exception) {
         return -1;
      }
   }

   private static String format(double amount) {
      return String.format(java.util.Locale.US, "%.2f", amount);
   }
}
