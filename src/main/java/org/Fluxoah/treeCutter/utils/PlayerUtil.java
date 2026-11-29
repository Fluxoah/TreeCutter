package org.Fluxoah.treeCutter.utils;

import org.bukkit.entity.Player;

import java.lang.reflect.Method;

/**
 * Small helpers for methods that exist on Spigot/Paper but not on plain Bukkit.
 */
public final class PlayerUtil {

    private static final Method UPDATE_COMMANDS = findUpdateCommands();

    private PlayerUtil() {
    }

    public static void updateCommands(Player player) {
        if (player == null || UPDATE_COMMANDS == null) {
            return;
        }
        try {
            UPDATE_COMMANDS.invoke(player);
        } catch (ReflectiveOperationException ignored) {
            // Not supported on this server implementation.
        }
    }

    private static Method findUpdateCommands() {
        try {
            return Player.class.getMethod("updateCommands");
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }
}
