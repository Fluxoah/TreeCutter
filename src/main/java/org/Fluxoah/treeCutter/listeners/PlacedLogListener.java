package org.Fluxoah.treeCutter.listeners;

import org.Fluxoah.treeCutter.TreeCutter;
import org.Fluxoah.treeCutter.managers.ConfigManager;
import org.Fluxoah.treeCutter.managers.PlacedLogManager;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.BlockCommandSender;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.server.ServerCommandEvent;

import java.util.Collection;
import java.util.Locale;

public class PlacedLogListener implements Listener {

    private final TreeCutter plugin;
    private final ConfigManager config;
    private final PlacedLogManager placedLogs;

    public PlacedLogListener(TreeCutter plugin) {
        this.plugin = plugin;
        this.config = plugin.getConfigManager();
        this.placedLogs = plugin.getPlacedLogManager();
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!config.isTrackPlayerPlacedLogs()) {
            return;
        }
        Block placed = event.getBlockPlaced();
        if (config.getLogTypes().contains(placed.getType())) {
            placedLogs.trackPlacedLog(placed);
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBlockBreak(BlockBreakEvent event) {
        if (config.getLogTypes().contains(event.getBlock().getType())) {
            placedLogs.untrack(event.getBlock());
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onEntityExplode(EntityExplodeEvent event) {
        untrackAll(event.blockList());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBlockExplode(BlockExplodeEvent event) {
        untrackAll(event.blockList());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onBlockBurn(BlockBurnEvent event) {
        if (config.getLogTypes().contains(event.getBlock().getType())) {
            placedLogs.untrack(event.getBlock());
        }
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        untrackAll(event.getBlocks());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        untrackAll(event.getBlocks());
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.MONITOR)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        if (!config.isTrackCommandPlacedLogs()) {
            return;
        }
        trackPlacedLogsFromCommand(event.getPlayer(), event.getMessage(), event);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerCommand(ServerCommandEvent event) {
        if (!config.isTrackCommandPlacedLogs()) {
            return;
        }
        trackPlacedLogsFromCommand(event.getSender(), event.getCommand(), event);
    }

    private void trackPlacedLogsFromCommand(CommandSender sender, String rawCommand, Cancellable commandEvent) {
        if (rawCommand == null || rawCommand.isBlank()) {
            return;
        }

        String trimmed = rawCommand.trim();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        if (trimmed.isBlank()) {
            return;
        }

        String[] args = trimmed.split("\\s+");
        if (args.length < 2) {
            return;
        }

        String root = normalizeCommandLabel(args[0]);
        CommandContext context = resolveContext(sender);
        if (context == null) {
            return;
        }

        if ("setblock".equals(root)) {
            trackFromSetBlock(args, context, commandEvent);
            return;
        }

        if ("fill".equals(root)) {
            trackFromFill(args, context, commandEvent);
        }
    }

    private void trackFromSetBlock(String[] args, CommandContext context, Cancellable commandEvent) {
        if (args.length < 5) {
            return;
        }

        Material material = parseMaterial(args[4]);
        if (material == null) {
            return;
        }
        boolean logPlacement = config.getLogTypes().contains(material);
        boolean clearsBlock = isAir(material);
        if (!logPlacement && !clearsBlock) {
            return;
        }

        Integer x = parseCoordinate(args[1], context.baseX());
        Integer y = parseCoordinate(args[2], context.baseY());
        Integer z = parseCoordinate(args[3], context.baseZ());
        if (x == null || y == null || z == null) {
            return;
        }

        Location location = new Location(context.world(), x, y, z);
        plugin.getScheduler().runGlobalLater(() -> {
            if (commandEvent.isCancelled()) {
                return;
            }
            plugin.getScheduler().runAt(location, () -> {
                Block block = location.getBlock();
                if (logPlacement && config.getLogTypes().contains(block.getType())) {
                    placedLogs.trackPlacedLog(block);
                } else if (clearsBlock) {
                    placedLogs.untrack(block);
                }
            });
        }, 1L);
    }

    private void trackFromFill(String[] args, CommandContext context, Cancellable commandEvent) {
        if (args.length < 8) {
            return;
        }

        Material material = parseMaterial(args[7]);
        if (material == null) {
            return;
        }
        boolean logPlacement = config.getLogTypes().contains(material);
        boolean clearsBlock = isAir(material);
        if (!logPlacement && !clearsBlock) {
            return;
        }

        Integer x1 = parseCoordinate(args[1], context.baseX());
        Integer y1 = parseCoordinate(args[2], context.baseY());
        Integer z1 = parseCoordinate(args[3], context.baseZ());
        Integer x2 = parseCoordinate(args[4], context.baseX());
        Integer y2 = parseCoordinate(args[5], context.baseY());
        Integer z2 = parseCoordinate(args[6], context.baseZ());
        if (x1 == null || y1 == null || z1 == null || x2 == null || y2 == null || z2 == null) {
            return;
        }

        int minX = Math.min(x1, x2);
        int maxX = Math.max(x1, x2);
        int minY = Math.min(y1, y2);
        int maxY = Math.max(y1, y2);
        int minZ = Math.min(z1, z2);
        int maxZ = Math.max(z1, z2);

        long volume = (long) (maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1);
        if (volume > config.getMaxTrackedCommandFillVolume()) {
            return;
        }

        plugin.getScheduler().runGlobalLater(() -> {
            if (commandEvent.isCancelled()) {
                return;
            }
            // One task per chunk keeps a large /fill from enqueuing tens of
            // thousands of individual tasks.
            for (int chunkX = minX >> 4; chunkX <= maxX >> 4; chunkX++) {
                for (int chunkZ = minZ >> 4; chunkZ <= maxZ >> 4; chunkZ++) {
                    final int currentChunkX = chunkX;
                    final int currentChunkZ = chunkZ;
                    Location anchor = new Location(context.world(), (chunkX << 4) + 8, minY, (chunkZ << 4) + 8);
                    plugin.getScheduler().runAt(anchor, () -> applyFillChunk(
                            context.world(), currentChunkX, currentChunkZ,
                            minX, maxX, minY, maxY, minZ, maxZ,
                            logPlacement, commandEvent));
                }
            }
        }, 1L);
    }

    private void applyFillChunk(World world, int chunkX, int chunkZ,
                                int minX, int maxX, int minY, int maxY, int minZ, int maxZ,
                                boolean logPlacement, Cancellable commandEvent) {
        if (commandEvent.isCancelled()) {
            return;
        }
        int startX = Math.max(minX, chunkX << 4);
        int endX = Math.min(maxX, (chunkX << 4) + 15);
        int startZ = Math.max(minZ, chunkZ << 4);
        int endZ = Math.min(maxZ, (chunkZ << 4) + 15);
        for (int x = startX; x <= endX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = startZ; z <= endZ; z++) {
                    Block block = world.getBlockAt(x, y, z);
                    if (logPlacement) {
                        if (config.getLogTypes().contains(block.getType())) {
                            placedLogs.trackPlacedLog(block);
                        }
                    } else {
                        placedLogs.untrack(block);
                    }
                }
            }
        }
    }

    private void untrackAll(Collection<Block> blocks) {
        for (Block block : blocks) {
            if (config.getLogTypes().contains(block.getType())) {
                placedLogs.untrack(block);
            }
        }
    }

    private boolean isAir(Material material) {
        return material == Material.AIR || material == Material.CAVE_AIR || material == Material.VOID_AIR;
    }

    private CommandContext resolveContext(CommandSender sender) {
        if (sender instanceof Entity entity) {
            Location location = entity.getLocation();
            return new CommandContext(entity.getWorld(), location.getX(), location.getY(), location.getZ());
        }
        if (sender instanceof BlockCommandSender blockCommandSender) {
            Block block = blockCommandSender.getBlock();
            Location location = block.getLocation();
            return new CommandContext(block.getWorld(), location.getX(), location.getY(), location.getZ());
        }
        return null;
    }

    private String normalizeCommandLabel(String raw) {
        String lowered = raw.toLowerCase(Locale.ROOT);
        if (lowered.startsWith("minecraft:")) {
            return lowered.substring("minecraft:".length());
        }
        return lowered;
    }

    private Material parseMaterial(String token) {
        if (token == null || token.isBlank() || token.startsWith("#")) {
            return null;
        }

        String value = token.toUpperCase(Locale.ROOT);
        int stateIndex = value.indexOf('[');
        if (stateIndex >= 0) {
            value = value.substring(0, stateIndex);
        }

        int nbtIndex = value.indexOf('{');
        if (nbtIndex >= 0) {
            value = value.substring(0, nbtIndex);
        }

        if (value.startsWith("MINECRAFT:")) {
            value = value.substring("MINECRAFT:".length());
        }

        return Material.matchMaterial(value);
    }

    private Integer parseCoordinate(String token, double base) {
        if (token == null || token.isBlank() || token.startsWith("^")) {
            return null;
        }

        if (token.startsWith("~")) {
            if (token.length() == 1) {
                return (int) Math.floor(base);
            }
            try {
                return (int) Math.floor(base + Double.parseDouble(token.substring(1)));
            } catch (NumberFormatException exception) {
                return null;
            }
        }

        try {
            return (int) Math.floor(Double.parseDouble(token));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private record CommandContext(World world, double baseX, double baseY, double baseZ) {
    }
}
