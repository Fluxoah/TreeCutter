package org.Fluxoah.treeCutter.utils;

import org.bukkit.entity.Player;

import java.lang.reflect.Method;

/**
 * Sends action bar messages without linking against Paper's Adventure API, so
 * the same jar keeps working on Paper, Purpur, Spigot and CraftBukkit.
 */
public final class ActionBarUtil {

    private static volatile Method paperSendActionBar;
    private static volatile boolean paperLookupDone;
    private static volatile Method spigotMethod;
    private static volatile Method spigotFromLegacyText;
    private static volatile Method spigotSendMessage;
    private static volatile Object spigotActionBar;
    private static volatile boolean spigotLookupDone;

    private ActionBarUtil() {
    }

    public static void send(Player player, String message) {
        if (player == null || message == null || message.isBlank()) {
            return;
        }
        if (sendPaper(player, message)) {
            return;
        }
        if (sendSpigot(player, message)) {
            return;
        }
        player.sendMessage(message);
    }

    private static boolean sendPaper(Player player, String message) {
        try {
            Method method = paperMethod(player.getClass());
            if (method == null) {
                return false;
            }
            method.invoke(player, message);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Method paperMethod(Class<?> playerClass) {
        if (!paperLookupDone) {
            synchronized (ActionBarUtil.class) {
                if (!paperLookupDone) {
                    try {
                        paperSendActionBar = playerClass.getMethod("sendActionBar", String.class);
                    } catch (NoSuchMethodException ignored) {
                        paperSendActionBar = null;
                    }
                    paperLookupDone = true;
                }
            }
        }
        return paperSendActionBar;
    }

    private static boolean sendSpigot(Player player, String message) {
        if (!spigotLookupDone) {
            synchronized (ActionBarUtil.class) {
                if (!spigotLookupDone) {
                    try {
                        spigotMethod = Player.class.getMethod("spigot");
                        Class<?> messageType = Class.forName("net.md_5.bungee.api.ChatMessageType");
                        Class<?> baseComponent = Class.forName("net.md_5.bungee.api.chat.BaseComponent");
                        Class<?> baseComponentArray = java.lang.reflect.Array.newInstance(baseComponent, 0).getClass();
                        Class<?> textComponent = Class.forName("net.md_5.bungee.api.chat.TextComponent");
                        spigotActionBar = messageType.getMethod("valueOf", String.class).invoke(null, "ACTION_BAR");
                        spigotFromLegacyText = textComponent.getMethod("fromLegacyText", String.class);
                        spigotSendMessage = Player.Spigot.class.getMethod("sendMessage", messageType, baseComponentArray);
                    } catch (Throwable ignored) {
                        spigotMethod = null;
                    }
                    spigotLookupDone = true;
                }
            }
        }
        if (spigotMethod == null) {
            return false;
        }
        try {
            Object spigot = spigotMethod.invoke(player);
            Object components = spigotFromLegacyText.invoke(null, message);
            spigotSendMessage.invoke(spigot, spigotActionBar, components);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
