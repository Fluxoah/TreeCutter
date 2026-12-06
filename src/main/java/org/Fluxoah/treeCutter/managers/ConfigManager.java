package org.Fluxoah.treeCutter.managers;

import org.Fluxoah.treeCutter.TreeCutter;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ConfigManager {

    private final TreeCutter plugin;
    private FileConfiguration config;

    private volatile boolean serverEnabled;
    private volatile boolean sneakRequired;
    private volatile boolean naturalLogsOnly;
    private volatile boolean requireAxe;
    private volatile boolean dropItems;
    private volatile boolean preserveDurability;
    private volatile boolean allowVanillaDrops;
    private volatile boolean creativeDrops;
    private volatile boolean cutLeaves;
    private volatile boolean leafDropEnabled;
    private volatile boolean confirmationRequired;
    private volatile boolean worldGuardEnabled;
    private volatile boolean denyPartialBreaks;
    private volatile boolean placeholderApiEnabled;
    private volatile boolean updateCheckerEnabled;
    private volatile boolean requireUpwardGrowth;
    private volatile boolean trackPlayerPlacedLogs;
    private volatile boolean trackCommandPlacedLogs;
    private volatile int maxTreeSize;
    private volatile int minLeafCount;
    private volatile int maxLeafSearchRadius;
    private volatile int maxLeafSearchUp;
    private volatile int maxHorizontalSpread;
    private volatile int maxTrackedCommandFillVolume;
    private volatile int blacklistNoticeSeconds;
    private volatile int unblacklistNoticeSeconds;
    private volatile double cooldownSeconds;
    private volatile int confirmationTimeSeconds;
    private volatile Set<Material> logTypes = new HashSet<>();
    private volatile Set<Material> leafTypes = new HashSet<>();
    private final Set<UUID> blacklist = ConcurrentHashMap.newKeySet();
    private final Set<UUID> disabledPlayers = ConcurrentHashMap.newKeySet();
    private final Set<UUID> blacklistMessageDisabled = ConcurrentHashMap.newKeySet();
    private final Set<UUID> pendingUnblacklistNotice = ConcurrentHashMap.newKeySet();

    public ConfigManager(TreeCutter plugin) {
        this.plugin = plugin;
    }

    public synchronized void loadConfig() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        this.config = plugin.getConfig();
        boolean configChanged = ensureMissingDefaults();

        serverEnabled = config.getBoolean("enabled", true);
        sneakRequired = config.getBoolean("behavior.sneak-required", true);
        naturalLogsOnly = config.getBoolean("behavior.block-player-made-trees",
                config.getBoolean("behavior.natural-logs-only", true));
        requireAxe = config.getBoolean("behavior.require-axe", false);
        maxTreeSize = Math.max(1, config.getInt("behavior.max-tree-size", 256));
        cooldownSeconds = Math.max(0D, config.getDouble("behavior.cooldown-seconds", 1.0D));
        confirmationRequired = config.getBoolean("behavior.confirmation-required", true);
        confirmationTimeSeconds = Math.max(1, config.getInt("behavior.confirmation-time-seconds", 7));
        dropItems = config.getBoolean("drops.drop-items", true);
        preserveDurability = config.getBoolean("drops.preserve-tool-durability", false);
        allowVanillaDrops = config.getBoolean("drops.allow-vanilla-drops", false);
        creativeDrops = config.getBoolean("drops.creative-drops", true);
        cutLeaves = config.getBoolean("behavior.cut-leaves", true);
        leafDropEnabled = config.getBoolean("drops.leaf-drop-enabled", true);

        ConfigurationSection treeDetection = config.getConfigurationSection("behavior.tree-detection");
        if (treeDetection == null) {
            treeDetection = config.createSection("behavior.tree-detection");
            configChanged = true;
        }

        maxLeafSearchRadius = Math.max(0, treeDetection.getInt("max-leaf-search-radius", 3));
        maxLeafSearchUp = Math.max(0, treeDetection.getInt("max-leaf-search-up", 5));
        minLeafCount = Math.max(0, treeDetection.getInt("min-leaf-count", 4));
        maxHorizontalSpread = Math.max(0, treeDetection.getInt("max-horizontal-spread", 6));
        requireUpwardGrowth = treeDetection.getBoolean("require-upward-growth", true);

        ConfigurationSection placedTracking = config.getConfigurationSection("placed-log-tracking");
        if (placedTracking == null) {
            placedTracking = config.createSection("placed-log-tracking");
            configChanged = true;
        }

        trackPlayerPlacedLogs = placedTracking.getBoolean("player-placed", true);
        trackCommandPlacedLogs = placedTracking.getBoolean("command-placed", true);
        maxTrackedCommandFillVolume = Math.max(1, placedTracking.getInt("max-fill-volume", 50000));

        ConfigurationSection notifications = config.getConfigurationSection("notifications");
        if (notifications == null) {
            notifications = config.createSection("notifications");
            configChanged = true;
        }
        blacklistNoticeSeconds = Math.max(1, notifications.getInt("blacklist-actionbar-seconds", 10));
        unblacklistNoticeSeconds = Math.max(1, notifications.getInt("unblacklist-actionbar-seconds", 7));

        worldGuardEnabled = config.getBoolean("hooks.worldguard.enabled", true);
        denyPartialBreaks = config.getBoolean("hooks.worldguard.deny-partial-breaks", true);
        placeholderApiEnabled = config.getBoolean("hooks.placeholderapi.enabled", true);
        updateCheckerEnabled = config.getBoolean("update-checker.enabled", true);

        logTypes = parseMaterials(config.getStringList("logs"), "logs");
        leafTypes = parseMaterials(config.getStringList("leaves"), "leaves");

        blacklist.clear();
        loadUuidList(config.getStringList("blacklist"), blacklist, "blacklist");

        disabledPlayers.clear();
        loadUuidList(config.getStringList("disabled-players"), disabledPlayers, "disabled-players");

        blacklistMessageDisabled.clear();
        loadUuidList(config.getStringList("blacklist-message-disabled"), blacklistMessageDisabled, "blacklist-message-disabled");

        pendingUnblacklistNotice.clear();
        loadUuidList(config.getStringList("pending-unblacklist-notice"), pendingUnblacklistNotice, "pending-unblacklist-notice");

        if (configChanged) {
            plugin.saveConfig();
        }
    }

    private boolean ensureMissingDefaults() {
        boolean changed = false;
        changed |= setIfMissing("prefix", "&8[&3T&bC&8]");
        changed |= setIfMissing("pending-unblacklist-notice", List.of());
        changed |= setIfMissing("behavior.block-player-made-trees", config.getBoolean("behavior.natural-logs-only", true));
        changed |= setIfMissing("placed-log-tracking.player-placed", true);
        changed |= setIfMissing("placed-log-tracking.command-placed", true);
        changed |= setIfMissing("placed-log-tracking.max-fill-volume", 50000);
        changed |= setIfMissing("drops.creative-drops", true);
        changed |= setIfMissing("notifications.blacklist-actionbar-seconds", 10);
        changed |= setIfMissing("notifications.unblacklist-actionbar-seconds", 7);
        changed |= setIfMissing("update-checker.enabled", true);
        return changed;
    }

    private boolean setIfMissing(String path, Object value) {
        if (config.contains(path)) {
            return false;
        }
        config.set(path, value);
        return true;
    }

    private Set<Material> parseMaterials(List<String> rawValues, String path) {
        Set<Material> parsed = new HashSet<>();
        for (String value : rawValues) {
            Material material = Material.matchMaterial(value);
            if (material == null) {
                // Material names from newer Minecraft versions are expected on older servers.
                plugin.getLogger().fine("Skipping unknown material in " + path + ": " + value);
                continue;
            }
            parsed.add(material);
        }
        return parsed;
    }

    private void loadUuidList(List<String> values, Set<UUID> target, String path) {
        for (String raw : values) {
            try {
                target.add(UUID.fromString(raw));
            } catch (IllegalArgumentException exception) {
                plugin.getLogger().warning("Invalid UUID in " + path + ": " + raw);
            }
        }
    }

    private synchronized void saveState() {
        config.set("enabled", serverEnabled);
        config.set("blacklist", blacklist.stream().map(UUID::toString).toList());
        config.set("disabled-players", disabledPlayers.stream().map(UUID::toString).toList());
        config.set("blacklist-message-disabled", blacklistMessageDisabled.stream().map(UUID::toString).toList());
        config.set("pending-unblacklist-notice", pendingUnblacklistNotice.stream().map(UUID::toString).toList());
        plugin.saveConfig();
    }

    public synchronized void setServerEnabled(boolean enabled) {
        this.serverEnabled = enabled;
        saveState();
    }

    public synchronized void addToBlacklist(UUID uuid) {
        blacklist.add(uuid);
        pendingUnblacklistNotice.remove(uuid);
        blacklistMessageDisabled.remove(uuid);
        saveState();
    }

    public synchronized void removeFromBlacklist(UUID uuid) {
        blacklist.remove(uuid);
        saveState();
    }

    public synchronized void addDisabledPlayer(UUID uuid) {
        disabledPlayers.add(uuid);
        saveState();
    }

    public synchronized void removeDisabledPlayer(UUID uuid) {
        disabledPlayers.remove(uuid);
        saveState();
    }

    public boolean isServerEnabled() {
        return serverEnabled;
    }

    public boolean isSneakRequired() {
        return sneakRequired;
    }

    public boolean isNaturalLogsOnly() {
        return naturalLogsOnly;
    }

    public boolean shouldBlockPlayerMadeTrees() {
        return naturalLogsOnly;
    }

    public boolean isRequireAxe() {
        return requireAxe;
    }

    public boolean shouldDropItems() {
        return dropItems;
    }

    public boolean shouldPreserveDurability() {
        return preserveDurability;
    }

    public boolean allowVanillaDrops() {
        return allowVanillaDrops;
    }

    public boolean shouldDropInCreative() {
        return creativeDrops;
    }

    public boolean isCutLeaves() {
        return cutLeaves;
    }

    public boolean isLeafDropEnabled() {
        return leafDropEnabled;
    }

    public boolean isConfirmationRequired() {
        return confirmationRequired;
    }

    public int getMaxTreeSize() {
        return maxTreeSize;
    }

    public double getCooldownSeconds() {
        return cooldownSeconds;
    }

    public int getConfirmationTimeSeconds() {
        return confirmationTimeSeconds;
    }

    public Set<Material> getLogTypes() {
        return Collections.unmodifiableSet(logTypes);
    }

    public Set<Material> getLeafTypes() {
        return Collections.unmodifiableSet(leafTypes);
    }

    public boolean isBlacklisted(UUID uuid) {
        return blacklist.contains(uuid);
    }

    public Set<UUID> getBlacklist() {
        return Collections.unmodifiableSet(blacklist);
    }

    public boolean isPlayerDisabled(UUID uuid) {
        return disabledPlayers.contains(uuid);
    }

    public boolean isBlacklistMessageDisabled(UUID uuid) {
        return blacklistMessageDisabled.contains(uuid);
    }

    public synchronized void disableBlacklistMessage(UUID uuid) {
        blacklistMessageDisabled.add(uuid);
        saveState();
    }

    public synchronized void enableBlacklistMessage(UUID uuid) {
        blacklistMessageDisabled.remove(uuid);
        saveState();
    }

    public synchronized void queueUnblacklistNotice(UUID uuid) {
        pendingUnblacklistNotice.add(uuid);
        saveState();
    }

    public synchronized boolean consumePendingUnblacklistNotice(UUID uuid) {
        boolean removed = pendingUnblacklistNotice.remove(uuid);
        if (removed) {
            saveState();
        }
        return removed;
    }

    public int getMinLeafCount() {
        return minLeafCount;
    }

    public int getMaxLeafSearchRadius() {
        return maxLeafSearchRadius;
    }

    public int getMaxLeafSearchUp() {
        return maxLeafSearchUp;
    }

    public int getMaxHorizontalSpread() {
        return maxHorizontalSpread;
    }

    public boolean isWorldGuardEnabled() {
        return worldGuardEnabled;
    }

    public boolean isDenyPartialBreaks() {
        return denyPartialBreaks;
    }

    public boolean isPlaceholderApiEnabled() {
        return placeholderApiEnabled;
    }

    public boolean isUpdateCheckerEnabled() {
        return updateCheckerEnabled;
    }

    public boolean isRequireUpwardGrowth() {
        return requireUpwardGrowth;
    }

    public boolean isTrackPlayerPlacedLogs() {
        return trackPlayerPlacedLogs;
    }

    public boolean isTrackCommandPlacedLogs() {
        return trackCommandPlacedLogs;
    }

    public int getMaxTrackedCommandFillVolume() {
        return maxTrackedCommandFillVolume;
    }

    public int getBlacklistNoticeSeconds() {
        return blacklistNoticeSeconds;
    }

    public int getUnblacklistNoticeSeconds() {
        return unblacklistNoticeSeconds;
    }
}
