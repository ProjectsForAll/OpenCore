package gg.drak.opendonut.inventorybackup;

public enum SaveTrigger {
   JOIN("Join"),
   LEAVE("Leave"),
   CONTAINER_OPEN("Container Open"),
   CONTAINER_CLOSE("Container Close"),
   TELEPORT("Teleport"),
   DEATH("Death");

   private final String label;

   SaveTrigger(String label) {
      this.label = label;
   }

   public String label() {
      return label;
   }
}
