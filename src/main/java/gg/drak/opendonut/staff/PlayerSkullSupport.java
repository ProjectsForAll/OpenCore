package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import skido.oOoOKKoOK;

final class PlayerSkullSupport {
   private PlayerSkullSupport() {
   }

   static ItemStack create(OfflinePlayer owner) {
      String name = owner.getName() != null ? owner.getName() : "Unknown";
      String display = LegacyColors.color("#38C1FC" + name + "'s Head");

      try {
         oOoOKKoOK skulls = oOoOKKoOK.getInstance();
         if (skulls != null) {
            ItemStack cached = skulls.createSkull(owner.getUniqueId(), display, List.of());
            if (cached != null && cached.getType() == Material.PLAYER_HEAD) {
               cached.editMeta(SkullMeta.class, meta -> {
                  if (meta.getOwningPlayer() == null) {
                     meta.setOwningPlayer(owner);
                  }
               });
               return cached;
            }
         }
      } catch (Throwable ignored) {
         // Fall through to Bukkit owning-player skull.
      }

      ItemStack head = new ItemStack(Material.PLAYER_HEAD);
      head.editMeta(SkullMeta.class, meta -> {
         meta.setOwningPlayer(owner);
         meta.setDisplayName(display);
      });
      return head;
   }
}
