package gg.drak.opendonut.inventorybackup;

public record SnapshotSummary(
   long id,
   String world,
   SaveTrigger trigger,
   long createdAt,
   int totalExperience,
   int level,
   int itemCount
) {
}
