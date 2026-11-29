package org.Fluxoah.treeCutter;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import org.Fluxoah.treeCutter.commands.AdminCommand;
import org.Fluxoah.treeCutter.commands.MessageCommand;
import org.Fluxoah.treeCutter.commands.TreeCommand;
import org.Fluxoah.treeCutter.managers.ConfigManager;
import org.Fluxoah.treeCutter.utils.scheduler.BukkitSchedulerAdapter;
import org.bukkit.command.PluginCommand;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeCutterLifecycleTest {

    private static ServerMock server;
    private static TreeCutter plugin;

    @BeforeAll
    static void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(TreeCutter.class);
    }

    @AfterAll
    static void tearDown() {
        MockBukkit.unmock();
        assertFalse(plugin.isEnabled());
    }

    @Test
    void pluginEnablesWithManagersAndScheduler() {
        assertTrue(plugin.isEnabled());
        assertNotNull(plugin.getConfigManager());
        assertNotNull(plugin.getMessageManager());
        assertNotNull(plugin.getPermissionManager());
        assertNotNull(plugin.getStatsManager());
        assertNotNull(plugin.getNoticeManager());
        assertNotNull(plugin.getPlacedLogManager());
        assertNotNull(plugin.getUpdateChecker());
        assertInstanceOf(BukkitSchedulerAdapter.class, plugin.getScheduler());
        assertFalse(plugin.getScheduler().isFolia());
    }

    @Test
    void pluginDescriptorRegistersCommandsAndExecutors() {
        PluginCommand tc = server.getPluginCommand("tc");
        PluginCommand tcAdmin = server.getPluginCommand("tcadmin");
        PluginCommand tcMsg = server.getPluginCommand("tcmsg");

        assertNotNull(tc);
        assertNotNull(tcAdmin);
        assertNotNull(tcMsg);
        assertInstanceOf(TreeCommand.class, tc.getExecutor());
        assertInstanceOf(AdminCommand.class, tcAdmin.getExecutor());
        assertInstanceOf(MessageCommand.class, tcMsg.getExecutor());
        assertInstanceOf(TreeCommand.class, tc.getTabCompleter());
        assertEquals("Tree_Cutter", plugin.getDescription().getName());
        assertEquals("1.20", plugin.getDescription().getAPIVersion());
    }

    @Test
    void configStateSurvivesReload() {
        ConfigManager config = plugin.getConfigManager();
        UUID uuid = UUID.randomUUID();

        try {
            config.setServerEnabled(false);
            config.addToBlacklist(uuid);
            config.loadConfig();

            assertFalse(config.isServerEnabled());
            assertTrue(config.isBlacklisted(uuid));
        } finally {
            config.setServerEnabled(true);
            config.removeFromBlacklist(uuid);
        }
    }

    @Test
    void invalidUuidEntriesAreIgnored() {
        plugin.getConfig().set("blacklist", List.of("not-a-uuid"));
        plugin.saveConfig();
        plugin.getConfigManager().loadConfig();

        assertTrue(plugin.getConfigManager().getBlacklist().isEmpty());
    }
}
