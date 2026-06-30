package gg.drak.opendonut.inventorybackup;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Coalesces per-player inventory snapshot writes onto a single background worker so
 * frequent triggers cannot exhaust the shared Hikari pool.
 */
final class InventoryBackupWriter {
   private static final AtomicInteger THREAD_COUNTER = new AtomicInteger();

   private final InventoryBackupRepository repository;
   private final ExecutorService executor;
   private final ConcurrentHashMap<UUID, PendingWrite> pendingWrites = new ConcurrentHashMap<>();

   InventoryBackupWriter(InventoryBackupRepository repository) {
      this.repository = repository;
      this.executor = Executors.newSingleThreadExecutor(threadFactory());
   }

   void enqueue(UUID uuid, String world, SaveTrigger trigger, InventorySnapshot snapshot, int maxSnapshots, boolean trim) {
      if (snapshot == null) {
         return;
      }

      pendingWrites.merge(
         uuid,
         new PendingWrite(world, trigger, snapshot, maxSnapshots, trim),
         (existing, incoming) -> existing.merge(incoming)
      );
      executor.execute(this::drainQueue);
   }

   void shutdown() {
      executor.shutdownNow();
      pendingWrites.clear();
   }

   private void drainQueue() {
      while (true) {
         PendingWrite write = pollNextWrite();
         if (write == null) {
            return;
         }

         repository.saveAndTrim(
            write.uuid,
            write.world,
            write.trigger,
            write.snapshot,
            write.maxSnapshots,
            write.trim
         );
      }
   }

   private PendingWrite pollNextWrite() {
      for (UUID uuid : pendingWrites.keySet()) {
         PendingWrite removed = pendingWrites.remove(uuid);
         if (removed != null) {
            removed.uuid = uuid;
            return removed;
         }
      }
      return null;
   }

   private static ThreadFactory threadFactory() {
      return runnable -> {
         Thread thread = new Thread(runnable, "OpenDonut-InventoryBackup-" + THREAD_COUNTER.incrementAndGet());
         thread.setDaemon(true);
         return thread;
      };
   }

   private static final class PendingWrite {
      private UUID uuid;
      private String world;
      private SaveTrigger trigger;
      private InventorySnapshot snapshot;
      private int maxSnapshots;
      private boolean trim;

      private PendingWrite(String world, SaveTrigger trigger, InventorySnapshot snapshot, int maxSnapshots, boolean trim) {
         this.world = world;
         this.trigger = trigger;
         this.snapshot = snapshot;
         this.maxSnapshots = maxSnapshots;
         this.trim = trim;
      }

      private PendingWrite merge(PendingWrite incoming) {
         this.world = incoming.world;
         this.trigger = incoming.trigger;
         this.snapshot = incoming.snapshot;
         this.maxSnapshots = incoming.maxSnapshots;
         this.trim = this.trim || incoming.trim;
         return this;
      }
   }
}
