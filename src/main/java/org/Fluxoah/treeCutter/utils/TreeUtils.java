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







   /**
    * Manhattan radius searched for a surviving log when deciding whether a
    * felled leaf is still supported. Vanilla allows a log to support a leaf
    * from up to six steps away, so this bounds how far a neighbouring tree can
    * claim a leaf instead of stripping its canopy on a fell.
    */
   public static final int LEAF_DECAY_RADIUS = 6;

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


   /**
    * Decides whether a scanned leaf belongs to the tree that is being felled.
    *
    * <p>A leaf is left standing only when a log that is not part of the cut is
    * strictly closer to it than the felled tree's own logs. The previous check
    * asked "is any log within six blocks?" and ran after the trunk was already
    * gone, so a neighbouring tree within the vanilla support radius kept every
    * leaf of the tree that was just cut. Comparing distances instead lets each
    * canopy follow its own trunk, even when the two touch.</p>
    */
   public static boolean shouldFellLeaf(Block leaf, Collection<Block> felledLogs, ConfigManager config) {
      int leafX = leaf.getX();
      int leafY = leaf.getY();
      int leafZ = leaf.getZ();

      long nearestFelled = Long.MAX_VALUE;
      Set<Long> felledPositions = new HashSet<>(Math.max(8, felledLogs.size() * 2));
      for (Block log : felledLogs) {
         long dx = (long) leafX - log.getX();
         long dy = (long) leafY - log.getY();
         long dz = (long) leafZ - log.getZ();
         nearestFelled = Math.min(nearestFelled, dx * dx + dy * dy + dz * dz);
         felledPositions.add(positionKey(log.getX(), log.getY(), log.getZ()));
      }

      // Without a felled log to compare against there is no support to keep the
      // leaf standing.
      if (nearestFelled == Long.MAX_VALUE) {
         return true;
      }

      Set<Material> logTypes = config.getLogTypes();
      long nearestSurviving = Long.MAX_VALUE;

      for (int dx = -LEAF_DECAY_RADIUS; dx <= LEAF_DECAY_RADIUS; dx++) {
         int remainingX = LEAF_DECAY_RADIUS - Math.abs(dx);
         for (int dy = -remainingX; dy <= remainingX; dy++) {
            int remainingY = remainingX - Math.abs(dy);
            for (int dz = -remainingY; dz <= remainingY; dz++) {
               if (dx == 0 && dy == 0 && dz == 0) {
                  continue;
               }
               if (!logTypes.contains(leaf.getRelative(dx, dy, dz).getType())) {
                  continue;
               }
               // Logs of the cut tree no longer support anything; they are
               // already broken at this point, but the scan list still holds
               // their coordinates.
               if (felledPositions.contains(positionKey(leafX + dx, leafY + dy, leafZ + dz))) {
                  continue;
               }
               long distance = (long) dx * dx + (long) dy * dy + (long) dz * dz;
               nearestSurviving = Math.min(nearestSurviving, distance);
            }
         }
      }

      // Nothing else supports this leaf, or it is at least as close to the
      // felled tree as to the neighbour, so it falls with the cut.
      return nearestSurviving == Long.MAX_VALUE || nearestFelled <= nearestSurviving;
   }

   /**
    * Packs block coordinates into one long so the support scan does not have to
    * allocate a {@link Location} per block. Minecraft coordinates fit in 26 bits
    * each.
    */
   private static long positionKey(int x, int y, int z) {
      return ((long) (x & 0x3FFFFFF) << 52)
            | ((long) (y & 0x3FFFFFF) << 26)
            | ((long) z & 0x3FFFFFFL);
   }

   public record TreeScanResult(Set<Block> blocks, boolean validTree, boolean tooLarge, boolean naturalMismatch, Set<Block> leaves) {
      public static TreeScanResult invalid() {
         return new TreeScanResult(Set.of(), false, false, false, Set.of());
      }
   }
}
