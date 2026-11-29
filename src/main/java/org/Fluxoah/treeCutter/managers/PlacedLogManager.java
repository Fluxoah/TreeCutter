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
      return block != null && trackedPlacedLogs.contains(block.getLocation());
   }

   public boolean filterPlacedLogs(Iterable<Block> blocks) {

      for (Block block : blocks) {
         if (isPlaced(block)) {
            return true;
         }
      }
      return false;
   }
}
