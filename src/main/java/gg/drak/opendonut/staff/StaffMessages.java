package gg.drak.opendonut.staff;

final class StaffMessages {
   private StaffMessages() {
   }

   static String get(String key, String fallback) {
      return StaffSupport.getMessage(key, fallback);
   }

   static String noPermission() {
      return get("staff.no-permission", "&cYou don't have permission to do this.");
   }

   static String invalidPlayer() {
      return get("staff.invalid-player", "&cPlayer not found.");
   }
}
