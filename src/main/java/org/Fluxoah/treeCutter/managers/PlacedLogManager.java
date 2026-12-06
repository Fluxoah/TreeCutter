package org.Fluxoah.treeCutter.managers;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class PlacedLogManager {

   private final ConfigManager config;
   private final Set<Location> trackedPlacedLogs = ConcurrentHashMap.newKeySet();

   public PlacedLogManager(ConfigManager config) {
      this.config = config;
   }

   public void trackPlacedLog(Block block) {
      if (block == null) {
         return;
      }
      if (!config.getLogTypes().contains(block.getType())) {
         return;
      }
      trackedPlacedLogs.add(block.getLocation());
   }

   public void trackPlacedLog(World world, int x, int y, int z) {
      if (world == null) {
         return;
      }
      trackedPlacedLogs.add(new Location(world, x, y, z));
   }

   public void untrack(Block block) {
      if (block == null) {
         return;
      }
      trackedPlacedLogs.remove(block.getLocation());
   }

   public boolean isPlaced(Block block) {
      if (block == null || !trackedPlacedLogs.contains(block.getLocation())) {
         return false;
      }
      // A tracked location that no longer holds a log is stale (removed by an
      // explosion, fire, a command, a world edit, ...), so drop it instead of
      // rejecting a tree that grew there later.
      if (!config.getLogTypes().contains(block.getType())) {
         trackedPlacedLogs.remove(block.getLocation());
         return false;
      }
      return true;
   }

   public boolean filterPlacedLogs(Iterable<Block> blocks) {
      // Deliberately a pure set lookup: this runs on the event thread, which on
      // Folia may not own every scanned block, so no block state is read here.
      for (Block block : blocks) {
         if (block != null && trackedPlacedLogs.contains(block.getLocation())) {
            return true;
         }
      }
      return false;
   }
}
