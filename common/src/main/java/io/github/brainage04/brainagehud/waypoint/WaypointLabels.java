package io.github.brainage04.brainagehud.waypoint;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.brainage04.brainagehud.config.other.WaypointConfig;
import io.github.brainage04.brainagehud.util.MathUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.joml.Vector4f;

/**
 * The names and distances of the waypoints. They are part of the HUD, at the place on the screen
 * where the waypoint is: the light level, fog, walls and shader packs change the colour of text in
 * the world (assets/minecraft/shaders/core/text.vsh and text.fsh, 26.3), but not of text in the
 * HUD.
 */
public final class WaypointLabels {
    private static final double GROWTH_START = 12.0D;
    private static final double NAME_DISTANCE = 16.0D;
    private static final float FOCUS_ANGLE = 5.0F;
    private static final float TEXT_SCALE = 0.025F;
    private static final double GAP = 0.3D;
    private static final int NAME_ROW_OFFSET = -2;
    private static final int DISTANCE_TEXT_RGB = 0xE0E0E0;
    private static final int BACKGROUND = ARGB.color(96, 0);
    private static final long METRES_PER_KILOMETRE = 1000L;

    /** Closer to the camera, or behind it, a label has no place on the screen. */
    private static final float MIN_DEPTH = 0.05F;

    // Reused on the render thread to avoid allocations every frame.
    private static final List<Waypoint> WAYPOINTS = new ArrayList<>();
    private static final Matrix4f WORLD_TO_SCREEN = new Matrix4f();
    private static final Vector4f POSITION = new Vector4f();

    private WaypointLabels() {}

    public static void extract(final GuiGraphicsExtractor graphics) {
        final Minecraft minecraft = Minecraft.getInstance();
        final ClientLevel level = minecraft.level;
        final WaypointConfig config = getConfig().waypointConfig;
        final GameRenderer renderer = minecraft.gameRenderer;
        final GameRenderState state = renderer.gameRenderState();
        if (level == null || !state.shouldRenderLevel || !config.showLabels) {
            return;
        }
        WaypointRenderer.collectShown(level, config, WAYPOINTS);
        if (WAYPOINTS.isEmpty()) {
            return;
        }

        // the level's own matrices, see GameRenderer.renderLevel
        final CameraRenderState cameraState = state.levelRenderState.cameraRenderState;
        final PoseStack bob = new PoseStack();
        renderer.bobHurt(cameraState, bob);
        if (state.optionsRenderState.bobView) {
            renderer.bobView(cameraState, bob);
        }
        WORLD_TO_SCREEN
                .set(cameraState.projectionMatrix)
                .mul(bob.last().pose())
                .mul(cameraState.viewRotationMatrix);

        final Vec3 eye = cameraState.pos;
        // the nearest label covers the others
        WAYPOINTS.sort(
                (first, second) ->
                        Double.compare(distanceSquared(second, eye), distanceSquared(first, eye)));
        final float time = WaypointRenderer.time(minecraft, level);
        for (int i = 0; i < WAYPOINTS.size(); i++) {
            extractLabel(graphics, minecraft, config, cameraState, WAYPOINTS.get(i), time);
        }
    }

    private static double distanceSquared(final Waypoint waypoint, final Vec3 eye) {
        return eye.distanceToSqr(waypoint.x, waypoint.y, waypoint.z);
    }

    private static void extractLabel(
            final GuiGraphicsExtractor graphics,
            final Minecraft minecraft,
            final WaypointConfig config,
            final CameraRenderState cameraState,
            final Waypoint waypoint,
            final float time) {
        final Vec3 base = waypoint.standingPosition();
        final Vec3 offset = base.subtract(cameraState.pos);
        if (WaypointRenderer.isStandingOn(offset)) {
            return;
        }
        final double distance = offset.length();
        final float markerSize = WaypointRenderer.markerSize(distance);
        final double height =
                WaypointRenderer.gemCentre(time, markerSize)
                        + WaypointRenderer.gemHalfHeight(markerSize)
                        + GAP * markerSize;
        WORLD_TO_SCREEN.transform(
                POSITION.set(
                        (float) offset.x, (float) (offset.y + height), (float) offset.z, 1.0F));
        final float depth = POSITION.w;
        if (depth < MIN_DEPTH) {
            return;
        }

        // GuiRenderer.java:187 (26.3): the HUD is this large, without rounding
        final float guiScale = minecraft.getWindow().getGuiScale();
        final float screenWidth = minecraft.getWindow().getWidth() / guiScale;
        final float screenHeight = minecraft.getWindow().getHeight() / guiScale;
        final float x = (1.0F + POSITION.x / depth) / 2.0F * screenWidth;
        final float y = (1.0F - POSITION.y / depth) / 2.0F * screenHeight;
        final float scale =
                TEXT_SCALE
                        * (float) Math.max(1.0D, distance / GROWTH_START)
                        * config.labelScalePercent
                        / MathUtils.PERCENT_SCALE
                        * cameraState.projectionMatrix.m11()
                        / depth
                        * screenHeight
                        / 2.0F;

        final Font font = minecraft.font;
        final int rgb = waypoint.colour & WaypointRenderer.RGB_MASK;
        final boolean showName =
                config.alwaysShowNames
                        || distance < NAME_DISTANCE
                        || isFocused(minecraft.gameRenderer.mainCamera(), offset, height);
        final String distanceText = formatDistance(distance);
        if (showName) {
            text(
                    graphics,
                    font,
                    waypoint.name,
                    x,
                    y,
                    scale,
                    NAME_ROW_OFFSET * font.lineHeight - 1,
                    rgb);
        }
        text(
                graphics,
                font,
                distanceText,
                x,
                y,
                scale,
                -font.lineHeight,
                showName ? DISTANCE_TEXT_RGB : rgb);
    }

    private static void text(
            final GuiGraphicsExtractor graphics,
            final Font font,
            final String text,
            final float x,
            final float y,
            final float scale,
            final int row,
            final int rgb) {
        final Component component = Component.literal(text);
        final int width = font.width(component);
        final float left = x - width * scale / 2.0F;
        if (left > graphics.guiWidth()
                || left + width * scale < 0
                || y + row * scale > graphics.guiHeight()
                || y < 0) {
            return;
        }
        graphics.pose().pushMatrix();
        graphics.pose().translate(left, y);
        graphics.pose().scale(scale, scale);
        graphics.fill(-1, row - 1, width, row + font.lineHeight, BACKGROUND);
        graphics.text(font, component, 0, row, ARGB.opaque(rgb), false);
        graphics.pose().popMatrix();
    }

    private static boolean isFocused(final Camera camera, final Vec3 offset, final double height) {
        final Vec3 direction = offset.add(0.0D, height, 0.0D).normalize();
        final Vector3fc forward = camera.forwardVector();
        final double cosine =
                direction.x * forward.x() + direction.y * forward.y() + direction.z * forward.z();
        return cosine > Math.cos(FOCUS_ANGLE * Mth.DEG_TO_RAD);
    }

    static String formatDistance(final double distance) {
        final long metres = Math.round(distance);
        if (metres < METRES_PER_KILOMETRE) {
            return metres + " m";
        }
        return String.format(Locale.ROOT, "%.1f km", distance / (double) METRES_PER_KILOMETRE);
    }
}
