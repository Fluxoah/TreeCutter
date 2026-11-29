package org.Fluxoah.treeCutter.utils;

import org.Fluxoah.treeCutter.managers.ConfigManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;

import java.util.*;

public final class TreeUtils {

   public static final Comparator<Block> COMPARATOR_BLOCK = Comparator
         .comparingInt(Block::getY)
         .thenComparingInt(Block::getX)
         .thenComparingInt(Block::getZ);




   private static final int[][] LOG_SCAN_OFFSETS = {
         {0, 1, 0}, {0, -1, 0},
         {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1},
         {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
         {1, 1, 0}, {1, -1, 0}, {-1, 1, 0}, {-1, -1, 0},
         {0, 1, 1}, {0, 1, -1}, {0, -1, 1}, {0, -1, -1},
         {1, 1, 1}, {1, 1, -1}, {-1, 1, 1}, {-1, 1, -1},
         {1, -1, 1}, {1, -1, -1}, {-1, -1, 1}, {-1, -1, -1}
   };







public static final int LEAF_DECAY_RADIUS = 2;

   private TreeUtils() {
   }

   public static TreeScanResult scanTree(Block start, ConfigManager config) {
      Set<Material> logTypes = config.getLogTypes();
      Set<Material> leafTypes = config.getLeafTypes();
      int radius = config.getMaxLeafSearchRadius();
      int up = config.getMaxLeafSearchUp();
      int maxSpread = config.getMaxHorizontalSpread();
      if (!logTypes.contains(start.getType())) {
         return TreeScanResult.invalid();
      }

      Queue<Block> queue = new ArrayDeque<>();
      Set<Location> visited = new HashSet<>();
      Set<Block> result = new TreeSet<>(COMPARATOR_BLOCK);
      Set<Location> leafLocs = new HashSet<>();
      int baseX = start.getX();
      int baseZ = start.getZ();
      int maxTreeSize = config.getMaxTreeSize();
      int minY = start.getY();
      int maxY = start.getY();
      boolean foundUpwardGrowth = false;

      queue.add(start);
      visited.add(start.getLocation());

      while (!queue.isEmpty()) {
         Block current = queue.poll();
         result.add(current);

         if (result.size() > maxTreeSize) {
            return new TreeScanResult(result, false, true, false, Set.of());
         }

         minY = Math.min(minY, current.getY());
         maxY = Math.max(maxY, current.getY());
         if (current.getY() > start.getY()) {
            foundUpwardGrowth = true;
         }

         int spreadX = Math.abs(current.getX() - baseX);
         int spreadZ = Math.abs(current.getZ() - baseZ);
         if (spreadX > maxSpread || spreadZ > maxSpread) {
            return new TreeScanResult(result, false, true, false, Set.of());
         }

         collectNearbyLeaves(current, leafLocs, leafTypes, radius, up);

         for (int[] offset : LOG_SCAN_OFFSETS) {
            Block relative = current.getRelative(offset[0], offset[1], offset[2]);
            if (!logTypes.contains(relative.getType())) {
               continue;
            }

            if (visited.add(relative.getLocation())) {
               queue.add(relative);
            }
         }
      }

      int leafCount = Math.min(leafLocs.size(), maxTreeSize * 4);
      boolean validLeaves = !config.isNaturalLogsOnly() || leafCount >= config.getMinLeafCount();
      boolean validGrowth = !config.isRequireUpwardGrowth() || foundUpwardGrowth || maxY > minY;
      boolean naturalMismatch = config.isNaturalLogsOnly() && !(validLeaves && validGrowth);
      boolean validTree = validLeaves && validGrowth;

      Set<Block> leaves = validTree ? toBlocks(leafLocs) : Set.of();

      return new TreeScanResult(result, validTree, false, naturalMismatch, leaves);
   }

   private static void collectNearbyLeaves(Block log, Set<Location> leafLocs, Set<Material> leafTypes, int radius, int up) {
      for (int x = -radius; x <= radius; x++) {
         for (int y = -1; y <= up; y++) {
            for (int z = -radius; z <= radius; z++) {
               Block relative = log.getRelative(x, y, z);
               if (leafTypes.contains(relative.getType())) {
                  leafLocs.add(relative.getLocation());
               }
            }
         }
      }
   }

   private static Set<Block> toBlocks(Set<Location> locations) {
      Set<Block> blocks = new TreeSet<>(COMPARATOR_BLOCK);
      for (Location loc : locations) {
         blocks.add(loc.getBlock());
      }
      return blocks;
   }


   public static boolean hasLogNearby(Block leaf, ConfigManager config) {


      for (int distance = 1; distance <= LEAF_DECAY_RADIUS; distance++) {
         if (isLogAt(leaf, config, 0, distance, 0)
               || isLogAt(leaf, config, 0, -distance, 0)
               || isLogAt(leaf, config, distance, 0, 0)
               || isLogAt(leaf, config, -distance, 0, 0)
               || isLogAt(leaf, config, 0, 0, distance)
               || isLogAt(leaf, config, 0, 0, -distance)) {
            return true;
         }
      }
      return false;
   }

   private static boolean isLogAt(Block leaf, ConfigManager config, int dx, int dy, int dz) {
      return config.getLogTypes().contains(leaf.getRelative(dx, dy, dz).getType());
   }

   public record TreeScanResult(Set<Block> blocks, boolean validTree, boolean tooLarge, boolean naturalMismatch, Set<Block> leaves) {
      public static TreeScanResult invalid() {
         return new TreeScanResult(Set.of(), false, false, false, Set.of());
      }
   }
}
