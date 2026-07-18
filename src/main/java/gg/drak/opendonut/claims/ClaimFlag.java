package gg.drak.opendonut.claims;

public enum ClaimFlag {
   BLOCK_BREAK,
   BLOCK_PLACE,
   INTERACT,
   CONTAINER,
   DOOR,
   ATTACK_PLAYER,
   ATTACK_ANIMAL,
   ATTACK_MONSTER,
   CLAIM,
   UNCLAIM,
   INVITE,
   KICK,
   SET_ROLE,
   EDIT_ROLES,
   BANK_WITHDRAW,
   SET_SPAWN,
   FLY,
   ENTER,
   MANAGE_WAR,
   EDIT_SETTINGS;

   public static ClaimFlag parse(String input) {
      if (input == null || input.isBlank()) {
         return null;
      }
      try {
         return valueOf(input.trim().toUpperCase().replace('-', '_'));
      } catch (IllegalArgumentException ignored) {
         return null;
      }
   }
}
