package gg.drak.opendonut.crossserver;

import java.time.Duration;
import java.util.logging.Level;
import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.libs.jedis.Jedis;
import gg.drak.opendonut.libs.jedis.JedisPool;
import gg.drak.opendonut.libs.jedis.JedisPoolConfig;

/**
 * Shared Jedis connection pool for cross-server pub/sub and caching features.
 */
public final class SharedRedisPool {
   private static JedisPool pool;
   private static boolean initialized = false;

   private SharedRedisPool() {
   }

   public static boolean init(DonutSMPCore plugin) {
      if (initialized && pool != null && !pool.isClosed()) {
         return true;
      }

      try {
         String host = plugin.getConfig().getString("redis.host", "localhost");
         int port = plugin.getConfig().getInt("redis.port", 6379);
         String password = plugin.getConfig().getString("redis.password", "");
         int timeout = plugin.getConfig().getInt("redis.timeout", 2000);

         JedisPoolConfig poolConfig = new JedisPoolConfig();
         poolConfig.setMaxTotal(64);
         poolConfig.setMaxIdle(24);
         poolConfig.setMinIdle(8);
         poolConfig.setTestOnBorrow(true);
         poolConfig.setTestWhileIdle(true);
         poolConfig.setMaxWait(Duration.ofMillis(250L));
         poolConfig.setTimeBetweenEvictionRuns(Duration.ofSeconds(30L));
         poolConfig.setMinEvictableIdleDuration(Duration.ofSeconds(60L));

         if (password != null && !password.isEmpty()) {
            pool = new JedisPool(poolConfig, host, port, timeout, password);
         } else {
            pool = new JedisPool(poolConfig, host, port, timeout);
         }

         try (Jedis jedis = pool.getResource()) {
            jedis.ping();
         }

         initialized = true;
         plugin.getLogger().info("[SharedRedis] Connected to Redis at " + host + ":" + port + " (shared pool, max 64 connections)");
         return true;
      } catch (Exception ex) {
         plugin.getLogger().log(Level.SEVERE, "[SharedRedis] Failed to connect to Redis", ex);
         initialized = false;
         return false;
      }
   }

   public static Jedis getResource() {
      if (pool != null && !pool.isClosed()) {
         return pool.getResource();
      }
      throw new IllegalStateException("SharedRedisPool is not initialized or has been closed");
   }

   public static JedisPool getPool() {
      return pool;
   }

   public static boolean isInitialized() {
      return initialized && pool != null && !pool.isClosed();
   }

   public static void shutdown() {
      initialized = false;
      if (pool != null && !pool.isClosed()) {
         pool.close();
      }
   }
}
