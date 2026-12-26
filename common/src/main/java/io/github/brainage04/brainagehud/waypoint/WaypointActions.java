package io.github.brainage04.brainagehud.waypoint;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.util.ChatFeedback;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;

public final class WaypointActions {
    public static final int MAX_NAME_LENGTH = 64;

    /** A server puts one into the name of a dimension that it makes for a match. */
    private static final Pattern UNIQUE_ID =
            Pattern.compile("[:/_-]?\\p{XDigit}{8}(-\\p{XDigit}{4}){3}-\\p{XDigit}{12}");

    private WaypointActions() {}

    public static Optional<Waypoint> createAtPlayer(final String name) {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return Optional.empty();
        }

        return create(name, player.blockPosition());
    }

    public static Optional<Waypoint> create(final String name, final BlockPos pos) {
        final Minecraft minecraft = Minecraft.getInstance();
        final Optional<List<Waypoint>> waypoints = WaypointStore.current();
        if (waypoints.isEmpty() || minecraft.level == null) {
            ChatFeedback.error("Waypoints can only be created in a world.");
            return Optional.empty();
        }

        final List<Waypoint> list = waypoints.get();
        final String waypointName = name == null ? WaypointStore.nextQuickName(list) : name.strip();
        final Optional<String> problem = validateName(waypointName);
        if (problem.isPresent()) {
            ChatFeedback.error(problem.get());
            return Optional.empty();
        }
        if (WaypointStore.find(list, waypointName).isPresent()) {
            ChatFeedback.error("A waypoint called \"%s\" already exists.".formatted(waypointName));
            return Optional.empty();
        }

        final Waypoint waypoint =
                new Waypoint(
                        waypointName,
                        pos,
                        minecraft.level.dimension().identifier().toString(),
                        WaypointStore.nextColour(list));
        list.add(waypoint);
        WaypointStore.save();

        final MutableComponent message =
                Component.literal("Created waypoint ")
                        .append(name(waypoint))
                        .append(" at %s.".formatted(pos.toShortString()));
        if (getConfig().waypointConfig.showInWorld) {
            ChatFeedback.success(message);
        } else {
            ChatFeedback.info(
                    message.append(" Turn on Show In World in the Waypoints config to see it."));
        }

        return Optional.of(waypoint);
    }

    public static boolean remove(final String name) {
        final Optional<List<Waypoint>> waypoints = WaypointStore.current();
        final Optional<Waypoint> waypoint =
                waypoints.flatMap(list -> WaypointStore.find(list, name));
        if (waypoint.isEmpty()) {
            ChatFeedback.error("There is no waypoint called \"%s\".".formatted(name));
            return false;
        }

        waypoints.get().remove(waypoint.get());
        WaypointStore.save();
        ChatFeedback.success(
                Component.literal("Removed waypoint ").append(name(waypoint.get())).append("."));
        return true;
    }

    public static Optional<String> validateName(final String name) {
        if (name.isEmpty()) {
            return Optional.of("A waypoint needs a name.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            return Optional.of(
                    "Waypoint names can be at most %d characters long.".formatted(MAX_NAME_LENGTH));
        }
        if (name.chars()
                .anyMatch(
                        character ->
                                character == '\u00a7'
                                        || character == '"'
                                        || Character.isISOControl(character))) {
            return Optional.of("Waypoint names cannot contain \u00a7 or \".");
        }
        return Optional.empty();
    }

    public static String dimensionName(final String dimension) {
        return switch (dimension) {
            case "minecraft:overworld" -> "Overworld";
            case "minecraft:the_nether" -> "Nether";
            case "minecraft:the_end" -> "The End";
            default -> UNIQUE_ID.matcher(dimension).replaceAll("");
        };
    }

    /** The name for chat, which shows the whole ID of a custom dimension on hover. */
    public static MutableComponent dimension(final Waypoint waypoint) {
        final MutableComponent name = Component.literal(dimensionName(waypoint.dimension));
        return isShortened(waypoint.dimension)
                ? name.withStyle(
                        style ->
                                style.withHoverEvent(
                                        new HoverEvent.ShowText(
                                                Component.literal(waypoint.dimension))))
                : name;
    }

    public static boolean isShortened(final String dimension) {
        return UNIQUE_ID.matcher(dimension).find();
    }

    public static MutableComponent name(final Waypoint waypoint) {
        return Component.literal(waypoint.name)
                .withStyle(style -> style.withColor(TextColor.fromRgb(waypoint.colour)));
    }
}
