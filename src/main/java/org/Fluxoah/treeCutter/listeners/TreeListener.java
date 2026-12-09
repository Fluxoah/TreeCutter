package org.Fluxoah.treeCutter.listeners;

import org.Fluxoah.treeCutter.TreeCutter;
import org.Fluxoah.treeCutter.managers.*;
import org.Fluxoah.treeCutter.utils.ActionBarUtil;
import org.Fluxoah.treeCutter.utils.TreeUtils;
import org.Fluxoah.treeCutter.utils.scheduler.Task;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

public class TreeListener implements Listener {

   private final TreeCutter plugin;
   private final ConfigManager config;
   private final MessageManager msg;
   private final PermissionManager perm;
   private final StatsManager stats;
   private final NoticeManager notices;
   private final PlacedLogManager placedLogs;
   private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
   private final Map<UUID, PendingConfirmation> confirmations = new ConcurrentHashMap<>();
   private final Map<UUID, Task> durabilityWarnings = new ConcurrentHashMap<>();
   private final ThreadLocal<Boolean> internalBreak = ThreadLocal.withInitial(() -> false);

   public TreeListener(TreeCutter plugin) {
      this.plugin = plugin;
      this.config = plugin.getConfigManager();
      this.msg = plugin.getMessageManager();
      this.perm = plugin.getPermissionManager();
      this.stats = plugin.getStatsManager();
      this.notices = plugin.getNoticeManager();
      this.placedLogs = plugin.getPlacedLogManager();
   }

   @EventHandler(ignoreCancelled = true)
   public void onBlockBreak(BlockBreakEvent event) {
      if (internalBreak.get()) {
         return;
      }

      Player player = event.getPlayer();
      Block block = event.getBlock();

      clearExpiredConfirmation(player);

      if (!config.getLogTypes().contains(block.getType())) {
         return;
      }

      if (!config.isServerEnabled()) {
         return;
      }

      if (!perm.canUseTreeFeller(player)) {
         return;
      }

      if (config.isPlayerDisabled(player.getUniqueId())) {
         return;
      }

      if (config.isSneakRequired() && !player.isSneaking()) {
         return;
      }

      if (config.isBlacklisted(player.getUniqueId())) {
         notices.showBlacklistWarning(player);
         return;
      }

      ItemStack tool = player.getInventory().getItemInMainHand();
      if (config.isRequireAxe() && !isAxe(tool)) {
         return;
      }

      double remainingCooldown = getCooldownRemaining(player);
      if (remainingCooldown > 0D) {
         player.sendMessage(msg.format("cooldown-active", "time", formatSeconds(remainingCooldown)));
         return;
      }

      var worldGuard = plugin.getWorldGuardHook();
      if (worldGuard != null
          && worldGuard.isEnabled()
          && !worldGuard.canBreakAll(player, List.of(block))) {
         return;
      }

      TreeUtils.TreeScanResult scanResult = TreeUtils.scanTree(block, config);
      if (config.shouldBlockPlayerMadeTrees() && scanResult.naturalMismatch()) {
         return;
      }
      if ((!scanResult.validTree() && !scanResult.tooLarge()) || scanResult.blocks().isEmpty()) {
         return;
      }

      Set<Block> treeBlocks = scanResult.blocks();
      if (config.shouldBlockPlayerMadeTrees()
          && (config.isTrackPlayerPlacedLogs() || config.isTrackCommandPlacedLogs())
          && placedLogs.filterPlacedLogs(treeBlocks)) {
         return;
      }
      if (scanResult.tooLarge()) {
         player.sendMessage(msg.format("tree-too-large", "max", String.valueOf(config.getMaxTreeSize())));
         return;
      }

      Set<Block> filtered = worldGuard != null ? worldGuard.filterCannotBreak(player, treeBlocks) : treeBlocks;
      if (filtered.isEmpty() || (filtered.size() != treeBlocks.size() && config.isDenyPartialBreaks())) {
         return;
      }
      treeBlocks = filtered;

      Set<Block> leafBlocks = Set.of();
      if (config.isCutLeaves()) {
         leafBlocks = worldGuard != null ? worldGuard.filterCannotBreak(player, scanResult.leaves()) : scanResult.leaves();
      }

      // Creative mode never consumes durability in vanilla, so it must not
      // trigger the tool-break confirmation or lose a tool either.
      boolean creative = player.getGameMode() == GameMode.CREATIVE;
      boolean confirmedDurabilityBreak = false;
      int remainingDurability = creative ? -1 : getRemainingDurability(tool);
      if (shouldConfirm(treeBlocks.size(), tool, remainingDurability)) {
         if (!consumeConfirmation(player, block)) {
            event.setCancelled(true);
            setPendingConfirmation(player, treeBlocks);
            showDurabilityWarning(player, tool, remainingDurability, treeBlocks.size());
            return;
         }
         confirmedDurabilityBreak = true;
      }

      int breakLimit = (remainingDurability < 0 || config.shouldPreserveDurability())
            ? Integer.MAX_VALUE
            : remainingDurability;
      int amountToBreak = Math.min(breakLimit, treeBlocks.size());
      if (amountToBreak <= 0) {
         return;
      }

      event.setCancelled(true);

      chopTree(player, leafBlocks, treeBlocks, tool, creative, confirmedDurabilityBreak, amountToBreak);
      confirmations.remove(player.getUniqueId());
      cancelDurabilityWarning(player);
   }

   @EventHandler
   public void onPlayerQuit(PlayerQuitEvent event) {
      UUID uuid = event.getPlayer().getUniqueId();
      cooldowns.remove(uuid);
      confirmations.remove(uuid);
      cancelDurabilityWarning(uuid);
      notices.cancel(uuid);
   }

   private void chopTree(Player player, Collection<Block> leafBlocks, Collection<Block> treeBlocks, ItemStack tool, boolean creative, boolean suppressBreakMessage, int amountToBreak) {
      if (treeBlocks.isEmpty() && leafBlocks.isEmpty()) {
         return;
      }

      List<Block> logs = new ArrayList<>(treeBlocks);
      if (amountToBreak <= 0) {
         return;
      }

      final long cooldownStart = startCooldown(player.getUniqueId());
      final Map<String, Integer> logsCounted = new ConcurrentHashMap<>();
      final AtomicInteger remainingLogs = new AtomicInteger(amountToBreak);
      final AtomicInteger brokenLogs = new AtomicInteger();

      Runnable afterLogs = () -> {
         if (brokenLogs.get() == 0) {
            cooldowns.remove(player.getUniqueId(), cooldownStart);
            return;
         }
         if (brokenLogs.get() == treeBlocks.size()) {
            final boolean leafDrops = shouldDropLoot(creative);
            for (Block leaf : leafBlocks) {
               Runnable leafTask = () -> {
                  // Read inside the region task so Folia only touches block
                  // state from the region that owns the leaf. A leaf falls
                  // unless a surviving log is closer to it than this tree's
                  // trunk was, so touching canopies no longer cancel drops.
                  if (!config.getLeafTypes().contains(leaf.getType())
                        || !TreeUtils.shouldFellLeaf(leaf, treeBlocks, config)) {
                     return;
                  }
                  breakLeaves(leaf, leafDrops);
               };
               if (plugin.getScheduler().isFolia()) {
                  plugin.getScheduler().runAt(leaf.getLocation(), leafTask);
               } else {
                  leafTask.run();
               }
            }
         }
         stats.recordTreeCut(player.getUniqueId(), logsCounted);
         if (creative || config.shouldPreserveDurability()) {
            return;
         }
         final String toolName = toolName(tool);
         final int broken = brokenLogs.get();
         Runnable durabilityTask = () -> {
            if (applyToolDurability(tool, broken)) {
               scheduleToolBreakFeedback(player, toolName, broken, suppressBreakMessage);
            }
         };
         if (plugin.getScheduler().isFolia()) {
            plugin.getScheduler().runEntityTimer(player, self -> {
               self.cancel();
               durabilityTask.run();
            }, 1L, 20L);
         } else {
            durabilityTask.run();
         }
      };

      if (plugin.getScheduler().isFolia()) {
         for (int i = 0; i < amountToBreak; i++) {
            Block block = logs.get(i);
            plugin.getScheduler().runAt(block.getLocation(), () -> {
               try {
                  // Block state must only be read from the region that owns it.
                  Material logType = block.getType();
                  if (!config.getLogTypes().contains(logType)
                        || (config.shouldBlockPlayerMadeTrees() && placedLogs.isPlaced(block))) {
                     return;
                  }
                  breakBlock(block, tool, creative);
                  logsCounted.merge(logType.name(), 1, Integer::sum);
                  brokenLogs.incrementAndGet();
               } finally {
                  if (remainingLogs.decrementAndGet() == 0) {
                     afterLogs.run();
                  }
               }
            });
         }
         return;
      }

      // Paper/Purpur/Spigot/Bukkit: break on the main thread.
      for (int i = 0; i < amountToBreak; i++) {
         Block block = logs.get(i);
         Material logType = block.getType();
         if (!config.getLogTypes().contains(logType)
               || (config.shouldBlockPlayerMadeTrees() && placedLogs.isPlaced(block))) {
            if (remainingLogs.decrementAndGet() == 0) {
               afterLogs.run();
            }
            continue;
         }
         breakBlock(block, tool, creative);
         logsCounted.merge(logType.name(), 1, Integer::sum);
         brokenLogs.incrementAndGet();
         if (remainingLogs.decrementAndGet() == 0) {
            afterLogs.run();
         }
      }
   }

   private void breakBlock(Block block, ItemStack tool, boolean creative) {
      internalBreak.set(true);
      try {
         if (shouldDropLoot(creative)) {
            if (config.allowVanillaDrops()) {
               block.breakNaturally(tool);
            } else if (config.shouldDropItems()) {
               block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.35, 0.5), new ItemStack(block.getType()));
            }
         }
         // Apply physics so vines, ladders, signs, torches, and other blocks
         // attached to the log break with it instead of floating in the air.
         block.setType(Material.AIR, true);
         placedLogs.untrack(block);
      } finally {
         internalBreak.set(false);
      }
   }

   private void breakLeaves(Block leaf, boolean drops) {
      internalBreak.set(true);
      try {
         if (drops && config.isLeafDropEnabled()) {
            leaf.breakNaturally();
         } else {
            leaf.setType(Material.AIR, true);
         }
      } finally {
         internalBreak.set(false);
      }
   }

   /**
    * Loot is suppressed in creative mode only while {@code drops.creative-drops}
    * is disabled. With it enabled, creative felling drops exactly what survival
    * felling would. Leaves also never charge tool durability, in any game mode.
    */
   private boolean shouldDropLoot(boolean creative) {
      return !creative || config.shouldDropInCreative();
   }

   private boolean applyToolDurability(ItemStack tool, int blocksBroken) {
      if (tool == null || tool.getType().isAir() || blocksBroken == 0) {
         return false;
      }

      ItemMeta meta = tool.getItemMeta();
      if (meta.isUnbreakable() || !(meta instanceof Damageable damageable)) {
         return false;
      }

      int maxDurability = tool.getType().getMaxDurability();
      if (maxDurability <= 0) {
         return false;
      }

      int durabilityLoss = applyUnbreaking(blocksBroken, unbreakingLevel(tool));
      int newDamage = damageable.getDamage() + durabilityLoss;
      if (newDamage >= maxDurability) {
         tool.setAmount(0);
         return true;
      }

      damageable.setDamage(newDamage);
      tool.setItemMeta(damageable);
      return false;
   }

   private void scheduleToolBreakFeedback(Player player, String toolName, int blocksBroken, boolean suppressBreakMessage) {
      plugin.getScheduler().runEntityTimer(player, self -> {
         self.cancel();
         if (!player.isOnline()) {
            return;
         }
         if (!suppressBreakMessage) {
            player.sendMessage(msg.format(
                  "tool-broke",
                  "tool", toolName,
                  "count", String.valueOf(blocksBroken)
            ));
         }
         player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
      }, 1L, 20L);
   }

   private boolean isAxe(ItemStack tool) {
      if (tool == null || tool.getType().isAir()) {
         return false;
      }
      return tool.getType().name().endsWith("_AXE");
   }

   private int getRemainingDurability(ItemStack tool) {
      if (tool == null || tool.getType().isAir()) {
         return -1;
      }

      ItemMeta meta = tool.getItemMeta();
      if (!(meta instanceof Damageable damageable) || meta.isUnbreakable()) {
         return -1;
      }

      int maxDurability = tool.getType().getMaxDurability();
      if (maxDurability <= 0) {
         return -1;
      }

      return Math.max(0, maxDurability - damageable.getDamage());
   }

   private boolean shouldConfirm(int treeSize, ItemStack tool, int remainingDurability) {
      if (!config.isConfirmationRequired()
            || config.shouldPreserveDurability()
            || remainingDurability < 0) {
         return false;
      }
      int unbreakingLevel = unbreakingLevel(tool);
      int expectedLoss = (treeSize + unbreakingLevel) / (unbreakingLevel + 1);
      return expectedLoss >= remainingDurability;
   }

   private double getCooldownRemaining(Player player) {
      Long lastUse = cooldowns.get(player.getUniqueId());
      if (lastUse == null) {
         return 0D;
      }
      long cooldownMs = (long) (config.getCooldownSeconds() * 1000L);
      long remainingMs = cooldownMs - (System.currentTimeMillis() - lastUse);
      if (remainingMs <= 0L) {
         return 0D;
      }
      return remainingMs / 1000D;
   }

   private String formatSeconds(double seconds) {
      return String.valueOf((int) Math.ceil(seconds));
   }

   private void clearExpiredConfirmation(Player player) {
      PendingConfirmation pending = confirmations.get(player.getUniqueId());
      if (pending == null) {
         return;
      }
      if (pending.expiresAt() < System.currentTimeMillis()) {
         confirmations.remove(player.getUniqueId());
         cancelDurabilityWarning(player);
      }
   }

   private boolean consumeConfirmation(Player player, Block block) {
      PendingConfirmation pending = confirmations.get(player.getUniqueId());
      if (pending == null) {
         return false;
      }
      if (pending.expiresAt() < System.currentTimeMillis()) {
         confirmations.remove(player.getUniqueId());
         return false;
      }
      if (!pending.trees().contains(block.getLocation())) {
         return false;
      }
      confirmations.remove(player.getUniqueId());
      return true;
   }

   private void setPendingConfirmation(Player player, Collection<Block> treeBlocks) {
      cancelDurabilityWarning(player);
      long expiresAt = System.currentTimeMillis() + config.getConfirmationTimeSeconds() * 1000L;
      confirmations.put(player.getUniqueId(), new PendingConfirmation(toBlockKeys(treeBlocks), expiresAt));
   }




   private void showDurabilityWarning(Player player, ItemStack tool, int remainingDurability, int needed) {
      cancelDurabilityWarning(player);
      UUID playerId = player.getUniqueId();
      String message = msg.format(
            "tool-will-break",
            "tool", toolName(tool),
            "remaining", String.valueOf(remainingDurability),
            "needed", String.valueOf(needed),
            "time", String.valueOf(config.getConfirmationTimeSeconds())
      );
      AtomicInteger remainingSends = new AtomicInteger(Math.max(1, config.getConfirmationTimeSeconds()));
      Task task = plugin.getScheduler().runEntityTimer(player, self -> {
         Player online = plugin.getServer().getPlayer(playerId);
         if (online == null || !online.isOnline()) {
            self.cancel();
            durabilityWarnings.remove(playerId);
            return;
         }
         ActionBarUtil.send(online, message);
         if (remainingSends.decrementAndGet() <= 0) {
            self.cancel();
            durabilityWarnings.remove(playerId);
         }
      }, 1L, 20L);
      durabilityWarnings.put(playerId, task);
   }

   private void cancelDurabilityWarning(Player player) {
      cancelDurabilityWarning(player.getUniqueId());
   }

   private void cancelDurabilityWarning(UUID playerId) {
      Task task = durabilityWarnings.remove(playerId);
      if (task != null) {
         task.cancel();
      }
   }

   private Set<Location> toBlockKeys(Collection<Block> blocks) {
      Set<Location> keys = new HashSet<>(Math.max(16, blocks.size()));
      for (Block block : blocks) {
         keys.add(block.getLocation());
      }
      return keys;
   }


   private int unbreakingLevel(ItemStack tool) {
      if (tool == null) {
         return 0;
      }
      Enchantment unbreaking = Enchantment.getByKey(NamespacedKey.minecraft("unbreaking"));
      if (unbreaking == null) {
         return 0;
      }
      return tool.getEnchantmentLevel(unbreaking);
   }

   private int applyUnbreaking(int baseLoss, int unbreakingLevel) {
      if (unbreakingLevel <= 0) {
         return baseLoss;
      }

      double chance = 1.0 / (unbreakingLevel + 1);
      return (int) ThreadLocalRandom.current().doubles(baseLoss).filter((d) -> d < chance).count();
   }

   private long startCooldown(UUID playerId) {
      long started = System.currentTimeMillis();
      cooldowns.put(playerId, started);
      return started;
   }

   private String toolName(ItemStack tool) {
      if (tool == null || tool.getType().isAir()) {
         return "tool";
      }
      ItemMeta meta = tool.getItemMeta();
      if (meta != null && meta.hasDisplayName()) {
         return meta.getDisplayName();
      }
      String raw = tool.getType().name().toLowerCase(Locale.ROOT);
      StringBuilder builder = new StringBuilder();
      for (String part : raw.split("_")) {
         if (part.isEmpty()) {
            continue;
         }
         builder.append(Character.toUpperCase(part.charAt(0)))
                .append(part.substring(1))
                .append(' ');
      }
      return builder.toString().trim();
   }

   private record PendingConfirmation(Set<Location> trees, long expiresAt) {
   }
}
