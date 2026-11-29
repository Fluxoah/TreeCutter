package org.Fluxoah.treeCutter.commands;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import org.Fluxoah.treeCutter.TreeCutter;
import org.Fluxoah.treeCutter.managers.ConfigManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeCommandTest {

    private static ServerMock server;
    private static TreeCutter plugin;
    private static ConfigManager config;

    @BeforeAll
    static void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(TreeCutter.class);
        plugin.getConfig().set("enabled", true);
        plugin.saveConfig();
        plugin.getConfigManager().loadConfig();
        config = plugin.getConfigManager();
    }

    @AfterAll
    static void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void tcOnAndOffTogglePlayerState() {
        PlayerMock player = server.addPlayer("TreeUser");
        player.addAttachment(plugin, "treecutter.command.tc", true);
        player.addAttachment(plugin, "treecutter.command.tc.on", true);
        player.addAttachment(plugin, "treecutter.command.tc.off", true);

        assertTrue(player.performCommand("tc off"));
        assertTrue(config.isPlayerDisabled(player.getUniqueId()));

        assertTrue(player.performCommand("tc on"));
        assertFalse(config.isPlayerDisabled(player.getUniqueId()));
    }

    @Test
    void deniedPlayerCannotToggle() {
        PlayerMock player = server.addPlayer("NoPermission");
        player.addAttachment(plugin, "treecutter.command.tc", false);

        TreeCommand command = new TreeCommand(plugin);
        command.onCommand(player, server.getPluginCommand("tc"), "tc", new String[]{"off"});

        assertFalse(config.isPlayerDisabled(player.getUniqueId()));
    }

    @Test
    void tabCompleteRespectsPermissionAndPrefix() {
        PlayerMock player = server.addPlayer("Completer");
        player.addAttachment(plugin, "treecutter.command.tc", true);
        player.addAttachment(plugin, "treecutter.command.tc.on", true);
        player.addAttachment(plugin, "treecutter.command.tc.off", true);

        TreeCommand command = new TreeCommand(plugin);
        List<String> suggestions = command.onTabComplete(
                player, server.getPluginCommand("tc"), "tc", new String[]{"o"});

        assertTrue(suggestions.contains("on"));
        assertTrue(suggestions.contains("off"));
        assertFalse(suggestions.contains("status"));
    }

    @Test
    void adminServerToggleChangesGlobalState() {
        PlayerMock admin = server.addPlayer("Admin");
        admin.setOp(true);
        admin.addAttachment(plugin, "treecutter.command.tcadmin", true);
        admin.addAttachment(plugin, "treecutter.command.tcadmin.server", true);

        try {
            assertTrue(admin.performCommand("tcadmin server off"));
            assertFalse(config.isServerEnabled());

            assertTrue(admin.performCommand("tcadmin server on"));
            assertTrue(config.isServerEnabled());
        } finally {
            config.setServerEnabled(true);
        }
    }
}
