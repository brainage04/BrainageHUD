package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.BrainageHUD;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ChatFeedback {
    private static final Component PREFIX =
            Component.literal("[%s] ".formatted(BrainageHUD.MOD_NAME))
                    .withStyle(ChatFormatting.GRAY);

    private ChatFeedback() {}

    public static void info(final Component message) {
        send(Component.empty().append(PREFIX).append(body(ChatFormatting.WHITE, message)));
    }

    public static void info(final String message) {
        info(Component.literal(message));
    }

    public static void success(final Component message) {
        send(Component.empty().append(PREFIX).append(body(ChatFormatting.GREEN, message)));
    }

    public static void success(final String message) {
        success(Component.literal(message));
    }

    public static void warning(final Component message) {
        send(Component.empty().append(PREFIX).append(body(ChatFormatting.YELLOW, message)));
    }

    public static void warning(final String message) {
        warning(Component.literal(message));
    }

    public static void error(final Component message) {
        send(Component.empty().append(PREFIX).append(body(ChatFormatting.RED, message)));
    }

    public static void error(final String message) {
        error(Component.literal(message));
    }

    public static void detail(final Component message) {
        send(body(ChatFormatting.WHITE, message));
    }

    public static void detail(final String message) {
        detail(Component.literal(message));
    }

    private static Component body(final ChatFormatting colour, final Component message) {
        return Component.empty().withStyle(colour).append(message);
    }

    private static void send(final Component message) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.sendSystemMessage(message);
        }
    }
}
