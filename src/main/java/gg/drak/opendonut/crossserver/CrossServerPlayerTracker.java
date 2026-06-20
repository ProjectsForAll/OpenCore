package gg.drak.opendonut.crossserver;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import gg.drak.opendonut.libs.jedis.Jedis;
import gg.drak.opendonut.libs.jedis.JedisPubSub;
import skido.KoOo0KKoOK;
import skido.oOKoOoOK;

public class CrossServerPlayerTracker implements Listener {
   private static CrossServerPlayerTracker instance;
   private final gg.drak.opendonut.DonutSMPCore plugin;
   private final String serverId;
   private JedisPubSub subscriber;
   private Thread subscriberThread;
   private boolean connected;
   private static final String KEY_PREFIX = "donutsmpcore:online:";
   private static final int TTL_SECONDS = 120;
   private static final String CHANNEL_CRATE_INVALIDATE = "donutsmpcore:crate_invalidate";
   private volatile List<String> cachedOnlineNames = Collections.emptyList();
   private volatile long cacheTimestamp = 0L;
   private static final long CACHE_TTL_MS = 2000L;

   private CrossServerPlayerTracker(gg.drak.opendonut.DonutSMPCore var1) {
      this.plugin = var1;
      this.serverId = var1.getConfig().getString("server-id", "server-1");
   }

   public static void init(gg.drak.opendonut.DonutSMPCore var0) {
      if (instance == null) {
         instance = new CrossServerPlayerTracker(var0);
      }
   }

   public static CrossServerPlayerTracker getInstance() {
      return instance;
   }

   public boolean connectRedis() {
      if (!this.plugin.getConfig().getBoolean("redis.enabled", false)) {
         return false;
      } else {
         try {
            if (!SharedRedisPool.isInitialized()) {
               this.plugin.getLogger().warning("[CrossServer] Player tracker: SharedRedisPool not initialized");
               return false;
            } else {
               try (Jedis var1 = SharedRedisPool.getResource()) {
                  var1.ping();
               }

               this.connected = true;
               this.startSubscriber();
               this.registerAllOnline();
               this.startRefreshTask();
               this.plugin.getLogger().info("[CrossServer] Player tracker connected to Redis (shared pool)");
               return true;
            }
         } catch (Exception var6) {
            this.plugin.getLogger().log(Level.SEVERE, "[CrossServer] Player tracker failed to connect to Redis", (Throwable)var6);
            this.connected = false;
            return false;
         }
      }
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent var1) {
      if (this.connected) {
         this.registerPlayer(var1.getPlayer().getName());
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent var1) {
      if (this.connected) {
         this.unregisterPlayer(var1.getPlayer().getName());
      }
   }

   private void registerPlayer(String var1) {
      CompletableFuture.runAsync(() -> {
         try (Jedis var2 = SharedRedisPool.getResource()) {
            var2.setex("donutsmpcore:online:" + var1.toLowerCase(), 120L, this.serverId);
         } catch (Exception var7) {
            this.plugin.getLogger().warning("[CrossServer] Failed to register player in Redis: " + var7.getMessage());
         }
      });
   }

   private void unregisterPlayer(String var1) {
      CompletableFuture.runAsync(() -> {
         try (Jedis var2 = SharedRedisPool.getResource()) {
            var2.del("donutsmpcore:online:" + var1.toLowerCase());
         } catch (Exception var7) {
            this.plugin.getLogger().warning("[CrossServer] Failed to unregister player from Redis: " + var7.getMessage());
         }
      });
   }

   private void registerAllOnline() {
      CompletableFuture.runAsync(() -> {
         try (Jedis var1 = SharedRedisPool.getResource()) {
            for (Player var3 : Bukkit.getOnlinePlayers()) {
               var1.setex("donutsmpcore:online:" + var3.getName().toLowerCase(), 120L, this.serverId);
            }
         } catch (Exception var6) {
            this.plugin.getLogger().warning("[CrossServer] Failed to register online players: " + var6.getMessage());
         }
      });
   }

   private void startRefreshTask() {
      oOKoOoOK.getInstance().runTimer(() -> {
         if (this.connected) {
            CompletableFuture.runAsync(() -> {
               try (Jedis var1 = SharedRedisPool.getResource()) {
                  for (Player var3 : Bukkit.getOnlinePlayers()) {
                     var1.setex("donutsmpcore:online:" + var3.getName().toLowerCase(), 120L, this.serverId);
                  }
               } catch (Exception var6) {
               }
            });
         }
      }, 1200L, 1200L);
   }

   public String findPlayerServer(String var1) {
      if (!this.connected) {
         return null;
      } else {
         try {
            String var3;
            try (Jedis var2 = SharedRedisPool.getResource()) {
               var3 = var2.get("donutsmpcore:online:" + var1.toLowerCase());
            }

            return var3;
         } catch (Exception var7) {
            this.plugin.getLogger().warning("[CrossServer] Failed to find player server: " + var7.getMessage());
            return null;
         }
      }
   }

   public List<String> getAllOnlineNames() {
      if (!this.connected) {
         return Collections.emptyList();
      } else {
         long var1 = System.currentTimeMillis();
         if (var1 - this.cacheTimestamp < 2000L && !this.cachedOnlineNames.isEmpty()) {
            return this.cachedOnlineNames;
         } else {
            try {
               ArrayList var11;
               try (Jedis var3 = SharedRedisPool.getResource()) {
                  Set<String> var4 = var3.keys("donutsmpcore:online:*");
                  ArrayList var5 = new ArrayList(var4.size());

                  for (String var7 : var4) {
                     var5.add(var7.substring("donutsmpcore:online:".length()));
                  }

                  this.cachedOnlineNames = var5;
                  this.cacheTimestamp = var1;
                  var11 = var5;
               }

               return var11;
            } catch (Exception var10) {
               this.plugin.getLogger().warning("[CrossServer] Failed to get all online names: " + var10.getMessage());
               return this.cachedOnlineNames;
            }
         }
      }
   }

   public void publishCrateInvalidation(UUID var1) {
      if (this.connected) {
         CompletableFuture.runAsync(() -> {
            try (Jedis var2 = SharedRedisPool.getResource()) {
               var2.publish("donutsmpcore:crate_invalidate", this.serverId + ":" + var1.toString());
            } catch (Exception var7) {
               this.plugin.getLogger().warning("[CrossServer] Failed to publish crate invalidation: " + var7.getMessage());
            }
         });
      }
   }

   private void startSubscriber() {
      this.subscriber = new JedisPubSub() {
         public void onMessage(String var1, String var2) {
            if ("donutsmpcore:crate_invalidate".equals(var1)) {
               CrossServerPlayerTracker.this.handleCrateInvalidation(var2);
            }
         }
      };
      this.subscriberThread = new Thread(() -> {
         try (Jedis var1 = SharedRedisPool.getResource()) {
            var1.subscribe(this.subscriber, "donutsmpcore:crate_invalidate");
         } catch (Exception var6) {
            if (this.connected) {
               this.plugin.getLogger().log(Level.SEVERE, "[CrossServer] Player tracker subscriber error", (Throwable)var6);
            }
         }
      }, "DonutPlayerTracker-Redis-Subscriber");
      this.subscriberThread.setDaemon(true);
      this.subscriberThread.start();
   }

   private void handleCrateInvalidation(String var1) {
      try {
         String[] var2 = var1.split(":", 2);
         if (var2.length < 2) {
            return;
         }

         String var3 = var2[0];
         if (this.serverId.equals(var3)) {
            return;
         }

         UUID var4 = UUID.fromString(var2[1]);
         KoOo0KKoOK.getInstance().invalidateCache(var4);
      } catch (Exception var5) {
         this.plugin.getLogger().warning("[CrossServer] Failed to handle crate invalidation: " + var5.getMessage());
      }
   }

   public void disconnect() {
      this.connected = false;

      try (Jedis var1 = SharedRedisPool.getResource()) {
         for (Player var3 : Bukkit.getOnlinePlayers()) {
            var1.del("donutsmpcore:online:" + var3.getName().toLowerCase());
         }
      } catch (Exception var6) {
      }

      if (this.subscriber != null && this.subscriber.isSubscribed()) {
         this.subscriber.unsubscribe();
      }

      if (this.subscriberThread != null) {
         this.subscriberThread.interrupt();
      }

      this.plugin.getLogger().info("[CrossServer] Player tracker disconnected");
   }

   public boolean isConnected() {
      return this.connected;
   }
}
