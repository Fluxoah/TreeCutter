package org.Fluxoah.treeCutter.listeners;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import org.Fluxoah.treeCutter.TreeCutter;
import org.bukkit.event.player.PlayerCommandSendEvent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandVisibilityListenerTest {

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
    }

    @Test
    void hidesCommandsFromUnauthorisedPlayers() {
        PlayerMock player = server.addPlayer("Hidden");
        player.addAttachment(plugin, "treecutter.command.tc", false);
        player.addAttachment(plugin, "treecutter.command.tcmsg", false);
        player.addAttachment(plugin, "treecutter.command.tcadmin", false);

        List<String> commands = commands();
        server.getPluginManager().callEvent(new PlayerCommandSendEvent(player, commands));

        assertFalse(commands.contains("tc"));
        assertFalse(commands.contains("tree"));
        assertFalse(commands.contains("treecutter"));
        assertFalse(commands.contains("tcmsg"));
        assertFalse(commands.contains("tcadmin"));
    }

    @Test
    void keepsCommandsForAuthorisedBlacklistedPlayer() {
        PlayerMock player = server.addPlayer("Allowed");
        player.addAttachment(plugin, "treecutter.command.tc", true);
        player.addAttachment(plugin, "treecutter.command.tcmsg", true);
        player.addAttachment(plugin, "treecutter.command.tcadmin", true);
        plugin.getConfigManager().addToBlacklist(player.getUniqueId());

        try {
            List<String> commands = commands();
            server.getPluginManager().callEvent(new PlayerCommandSendEvent(player, commands));

            assertTrue(commands.contains("tc"));
            assertTrue(commands.contains("tree"));
            assertTrue(commands.contains("treecutter"));
            assertTrue(commands.contains("tcmsg"));
            assertTrue(commands.contains("tcadmin"));
        } finally {
            plugin.getConfigManager().removeFromBlacklist(player.getUniqueId());
        }
    }

    private static List<String> commands() {
        return new ArrayList<>(List.of("tc", "tree", "treecutter", "tcmsg", "tcadmin"));
    }
}
