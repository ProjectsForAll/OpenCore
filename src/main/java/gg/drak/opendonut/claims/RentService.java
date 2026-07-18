package gg.drak.opendonut.claims;

import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

public final class RentService {
   private final ClaimsRepository repository;

   public RentService(ClaimsRepository repository) {
      this.repository = repository;
   }

   public void handleCommand(Player player, String[] args) {
      if (args.length == 0) {
         player.sendMessage(LegacyColors.color("#FF5555Usage: /lands rent <create|list> ..."));
         return;
      }

      ITeam team = LandScoreHelper.resolveTeam(player.getUniqueId());
      if (team == null) {
         player.sendMessage(LegacyColors.color("#FF5555You must be in a team."));
         return;
      }

      String action = args[0].toLowerCase();
      if ("create".equals(action)) {
         this.createRental(player, team, args);
      } else if ("list".equals(action)) {
         this.listRentals(player, team);
      } else {
         player.sendMessage(LegacyColors.color("#FF5555Unknown rent action."));
      }
   }

   private void createRental(Player player, ITeam team, String[] args) {
      if (args.length < 3) {
         player.sendMessage(LegacyColors.color("#FF5555Usage: /lands rent create <price> <days>"));
         return;
      }

      ClaimsService service = ClaimsService.getInstance();
      if (service != null && !service.hasFlag(player, team.getName(), ClaimFlag.EDIT_SETTINGS)) {
         player.sendMessage(LegacyColors.color("#FF5555You cannot create rentals."));
         return;
      }

      double price;
      int days;
      try {
         price = Double.parseDouble(args[1]);
         days = Integer.parseInt(args[2]);
      } catch (NumberFormatException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Price and days must be numbers."));
         return;
      }
      if (days <= 0 || price < 0) {
         player.sendMessage(LegacyColors.color("#FF5555Invalid price or duration."));
         return;
      }

      Location location = player.getLocation();
      int x = location.getBlockX();
      int y = location.getBlockY();
      int z = location.getBlockZ();
      long expiresAt = System.currentTimeMillis() + TimeUnit.DAYS.toMillis(days);

      ClaimsRepository.RentalRecord rental = new ClaimsRepository.RentalRecord(
         location.getWorld().getName(),
         x,
         y,
         z,
         x,
         y,
         z,
         team.getName(),
         null,
         price,
         expiresAt
      );

      if (this.repository.insertRental(rental)) {
         player.sendMessage(
            LegacyColors.color(
               "#00FC88Rental area created at your location for #FFFFFF" + price + "#00FC88/day equivalent."
            )
         );
      } else {
         player.sendMessage(LegacyColors.color("#FF5555Failed to create rental."));
      }
   }

   private void listRentals(Player player, ITeam team) {
      List<ClaimsRepository.RentalRecord> rentals = this.repository.loadRentalsForTeam(team.getName());
      if (rentals.isEmpty()) {
         player.sendMessage(LegacyColors.color("#AAAAAANo rentals for your team."));
         return;
      }
      player.sendMessage(LegacyColors.color("#38C1FCTeam Rentals"));
      for (ClaimsRepository.RentalRecord rental : rentals) {
         player.sendMessage(
            LegacyColors.color(
               "#FFFFFF" + rental.world()
                  + " (" + rental.minX() + "," + rental.minY() + "," + rental.minZ() + ")"
                  + " #AAAAAAprice #FFFFFF" + rental.price()
                  + " #AAAAAAexpires #FFFFFF" + rental.expiresAt()
            )
         );
      }
   }
}
