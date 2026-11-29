package org.Fluxoah.treeCutter.listeners;

import be.seeseemelk.mockbukkit.MockBukkit;
import be.seeseemelk.mockbukkit.ServerMock;
import be.seeseemelk.mockbukkit.entity.PlayerMock;
import org.Fluxoah.treeCutter.TreeCutter;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.block.BlockBreakEvent;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TreeListenerTest {

    private static ServerMock server;
    private static TreeCutter plugin;
    private static World world;

    @BeforeAll
    static void setUp() {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(TreeCutter.class);
        plugin.getConfig().set("enabled", true);
        plugin.getConfig().set("behavior.sneak-required", false);
        plugin.getConfig().set("behavior.block-player-made-trees", false);
        plugin.getConfig().set("behavior.confirmation-required", false);
        plugin.getConfig().set("behavior.cut-leaves", false);
        plugin.getConfig().set("drops.drop-items", false);
        plugin.saveConfig();
        plugin.getConfigManager().loadConfig();
        world = server.addSimpleWorld("trees");
    }

    @AfterAll
    static void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void breaksConnectedLogsAndRecordsStats() {
        PlayerMock player = server.addPlayer("Feller");
        player.addAttachment(plugin, "treecutter.use", true);

        Block base = world.getBlockAt(0, 64, 0);
        Block upper = world.getBlockAt(0, 65, 0);
        base.setType(Material.OAK_LOG);
        upper.setType(Material.OAK_LOG);

        BlockBreakEvent event = new BlockBreakEvent(base, player);
        server.getPluginManager().callEvent(event);
        server.getScheduler().performTicks(10);

        assertTrue(event.isCancelled());
        // MockBukkit 3.46.0 ignores the type in setType(type, false), so assert listener effects.
        assertEquals(1, plugin.getStatsManager().getTreesCut(player.getUniqueId()));
        assertEquals(2, plugin.getStatsManager().getTotalLogsBroken(player.getUniqueId()));
    }

    @Test
    void playerWithoutUsePermissionDoesNotCutTree() {
        PlayerMock player = server.addPlayer("Observer");
        player.addAttachment(plugin, "treecutter.use", false);

        Block base = world.getBlockAt(10, 64, 0);
        Block upper = world.getBlockAt(10, 65, 0);
        base.setType(Material.OAK_LOG);
        upper.setType(Material.OAK_LOG);

        BlockBreakEvent event = new BlockBreakEvent(base, player);
        server.getPluginManager().callEvent(event);
        server.getScheduler().performTicks(10);

        assertFalse(event.isCancelled());
        assertEquals(Material.OAK_LOG, base.getType());
        assertEquals(Material.OAK_LOG, upper.getType());
        assertEquals(0, plugin.getStatsManager().getTreesCut(player.getUniqueId()));
    }
}
