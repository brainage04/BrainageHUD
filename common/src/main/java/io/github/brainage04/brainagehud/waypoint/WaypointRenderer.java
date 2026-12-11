package io.github.brainage04.brainagehud.waypoint;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.brainage04.brainagehud.config.other.WaypointConfig;
import io.github.brainage04.brainagehud.util.MathUtils;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

public final class WaypointRenderer {
    /**
     * Waypoints further than this share of the smaller of render distance and {@link
     * EnvironmentAttributes#FOG_END_DISTANCE} are drawn scaled towards the camera. Scaling about
     * the camera leaves a waypoint's size and place on screen unchanged while staying strictly
     * inside vanilla's render-distance fog start ({@code FogRenderer#setupFog}: {@code
     * renderDistanceBlocks - clamp(renderDistanceBlocks / 10, 4, 64)} >= 0.75 of render distance
     * from RD 1 upwards) and environmental fog end (such as the Nether).
     */
    private static final double PROJECTION_SHARE = 0.7D;

    private static final double MARKER_GROWTH_START = 24.0D;

    private static final double LABEL_GROWTH_START = 12.0D;

    private static final double NAME_DISTANCE = 16.0D;

    private static final float FOCUS_ANGLE = 5.0F;

    private static final float TEXT_SCALE = 0.025F;
    private static final int PULSE_SEGMENTS = 48;
    private static final double PULSE_DISTANCE = 48.0D;

    private static final double MIN_PROJECTION_DISTANCE = 8.0D;
    private static final double BEAM_WIDEN_DISTANCE = 64.0D;
    private static final double BEAM_MIN_HORIZONTAL_DISTANCE = 1.5D;
    private static final float BEAM_CORNER_OFFSET = -0.5F;
    private static final float BEAM_ANIMATION_PERIOD = 40.0F;
    private static final float BEAM_SOLID_RADIUS = 0.09F;
    private static final float BEAM_GLOW_RADIUS = 0.15F;

    private static final int RGB_MASK = 0xFFFFFF;
    private static final int WHITE_RGB = 0xFFFFFF;
    private static final int DISTANCE_TEXT_RGB = 0xE0E0E0;

    private static final double STANDING_MIN_OFFSET_Y = -2.5D;
    private static final double STANDING_MAX_OFFSET_Y = 0.5D;

    private static final float BOB_AMPLITUDE = 0.12F;
    private static final float BOB_SPEED = 0.08F;
    private static final float GEM_HALF_HEIGHT_RATIO = 0.36F;
    private static final float GEM_BASE_HEIGHT = 0.1F;
    private static final float GEM_HOVER_HEIGHT = 1.3F;
    private static final double LABEL_GAP = 0.3D;

    private static final int GEM_CORNERS = 4;
    private static final float GEM_RADIUS_RATIO = 0.7F;
    private static final float GEM_SPIN_DEGREES_PER_TICK = 2.5F;
    private static final int GEM_ALPHA = 235;
    private static final float GEM_UPPER_LIGHT_BLEND = 0.45F;
    private static final float GEM_UPPER_DARK_BLEND = 0.15F;
    private static final float GEM_LOWER_LIGHT_SCALE = 0.75F;
    private static final float GEM_LOWER_DARK_SCALE = 0.5F;

    private static final float PULSE_PERIOD = 50.0F;
    private static final float PULSE_RING_PHASE = 0.5F;
    private static final float PULSE_START_RADIUS = 0.3F;
    private static final float PULSE_GROWTH = 1.5F;
    private static final float PULSE_RING_WIDTH = 0.06F;
    private static final float PULSE_RING_THINNING = 0.1F;
    private static final float PULSE_HEIGHT = 0.02F;
    private static final int PULSE_MAX_ALPHA = 200;
    private static final float PULSE_WHITE_BLEND = 0.3F;

    private static final int NAME_ROW_OFFSET = -2;
    private static final int SEE_THROUGH_TEXT_ALPHA = 110;
    private static final int SEE_THROUGH_BACKGROUND_ALPHA = 96;

    private static final long METRES_PER_KILOMETRE = 1000L;

    // Reused across beams on the render thread to avoid per-beam allocations every frame.
    private static final BeamGeometry BEAM_GEOMETRY = new BeamGeometry();

    private WaypointRenderer() {}

    public static void submit(
            final PoseStack poseStack, final SubmitNodeCollector collector, final Camera camera) {
        final WaypointConfig config = getConfig().waypointConfig;
        if (!config.showInWorld) {
            return;
        }

        final Minecraft minecraft = Minecraft.getInstance();
        final ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }

        final String dimension = level.dimension().identifier().toString();
        final Optional<List<Waypoint>> waypoints = WaypointStore.current();
        final boolean anyWaypoints = waypoints.isPresent() && !waypoints.get().isEmpty();
        if (!anyWaypoints && !config.showWorldCentre) {
            return;
        }

        final float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        final float fogPartialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        final float time =
                Math.floorMod(level.getGameTime(), (long) SharedConstants.TICKS_PER_GAME_DAY)
                        + partialTick;
        final float environmentalFogEnd =
                camera.attributeProbe()
                        .getValue(EnvironmentAttributes.FOG_END_DISTANCE, fogPartialTick);
        final double projectionDistance =
                projectionDistance(
                        minecraft.options.getEffectiveRenderDistance(), environmentalFogEnd);
        final Frame frame =
                new Frame(
                        camera,
                        minecraft.font,
                        config,
                        time,
                        projectionDistance,
                        level.getMinY(),
                        level.getMaxY() + 1);

        if (config.showWorldCentre) {
            submitWaypoint(poseStack, collector, frame, WorldCentre.in(dimension));
        }
        if (anyWaypoints) {
            for (Waypoint waypoint : waypoints.get()) {
                if (waypoint.visible && waypoint.dimension.equals(dimension)) {
                    submitWaypoint(poseStack, collector, frame, waypoint);
                }
            }
        }
    }

    private record Frame(
            Camera camera,
            Font font,
            WaypointConfig config,
            float time,
            double projectionDistance,
            int beamBottom,
            int beamTop) {}

    private static void submitWaypoint(
            final PoseStack poseStack,
            final SubmitNodeCollector collector,
            final Frame frame,
            final Waypoint waypoint) {
        final Vec3 base = waypoint.standingPosition();
        final Vec3 offset = base.subtract(frame.camera.position());
        final double distance = offset.length();
        final double horizontalDistance = offset.horizontalDistance();
        final int rgb = waypoint.colour & RGB_MASK;
        // standing on the waypoint: its gem and label would sit in the player's face
        final boolean standingOnIt =
                horizontalDistance < 1.0D
                        && offset.y > STANDING_MIN_OFFSET_Y
                        && offset.y < STANDING_MAX_OFFSET_Y;

        final float markerSize = (float) Math.max(1.0D, distance / MARKER_GROWTH_START);
        final float bob = BOB_AMPLITUDE * Mth.sin(frame.time * BOB_SPEED);
        final float gemHalfHeight = GEM_HALF_HEIGHT_RATIO * markerSize;
        final float gemCentre = GEM_BASE_HEIGHT + (GEM_HOVER_HEIGHT + bob) * markerSize;

        if (frame.config.showBeams && horizontalDistance > BEAM_MIN_HORIZONTAL_DISTANCE) {
            submitBeam(poseStack, collector, frame, offset, waypoint.y, rgb);
        }

        poseStack.pushPose();
        final float projection = projectionScale(distance, frame.projectionDistance);
        poseStack.scale(projection, projection, projection);
        poseStack.translate(offset.x, offset.y, offset.z);

        if (frame.config.showMarkers) {
            if (distance < PULSE_DISTANCE) {
                submitPulse(poseStack, collector, frame.time, rgb);
            }
            if (!standingOnIt) {
                submitGem(poseStack, collector, frame.time, rgb, gemCentre, gemHalfHeight);
            }
        }
        if (frame.config.showLabels && !standingOnIt) {
            final Vec3 labelPosition =
                    base.add(0.0D, gemCentre + gemHalfHeight + LABEL_GAP * markerSize, 0.0D);
            submitLabel(
                    poseStack,
                    collector,
                    frame,
                    waypoint,
                    rgb,
                    distance,
                    labelPosition,
                    (float) (labelPosition.y - base.y));
        }

        poseStack.popPose();
    }

    static double projectionDistance(
            final int effectiveRenderDistanceChunks, final float environmentalFogEnd) {
        final double renderDistanceBlocks =
                effectiveRenderDistanceChunks * (double) SectionPos.SECTION_SIZE;
        final double visibilityLimit = Math.min(renderDistanceBlocks, environmentalFogEnd);
        return Math.max(MIN_PROJECTION_DISTANCE, visibilityLimit * PROJECTION_SHARE);
    }

    static float projectionScale(final double distance, final double projectionDistance) {
        return distance > projectionDistance ? (float) (projectionDistance / distance) : 1.0F;
    }

    static final class BeamGeometry {
        double translateX;
        double translateY;
        double translateZ;
        int beamStart;
        int beamHeight;
        float solidRadius;
        float glowRadius;
        float projection;
    }

    /**
     * Computes a beam's camera-space placement and vertical span in place. Projection uses
     * horizontal distance so a close beam whose waypoint Y is far above or below the camera (such
     * as World Centre at Y=63 viewed from underground or superflat) stays at true world depth
     * instead of being pulled in front of closer terrain.
     */
    static void computeBeamGeometry(
            final Vec3 offset,
            final int waypointY,
            final double projectionDistance,
            final int worldMinY,
            final int worldMaxY,
            final BeamGeometry out) {
        final double horizontalDistance = offset.horizontalDistance();
        final float beamProjection = projectionScale(horizontalDistance, projectionDistance);
        final float widen = (float) Math.max(1.0D, horizontalDistance / BEAM_WIDEN_DISTANCE);
        final double translateX = offset.x * beamProjection;
        final double translateY = offset.y * beamProjection;
        final double translateZ = offset.z * beamProjection;
        final float solidRadius = BEAM_SOLID_RADIUS * widen * beamProjection;
        final float glowRadius = BEAM_GLOW_RADIUS * widen * beamProjection;
        final int beamStart;
        final int beamEnd;
        if (beamProjection < 1.0F) {
            final int projectedMinStart =
                    (int) Math.floor((worldMinY - waypointY) * beamProjection);
            beamStart = Math.max(projectedMinStart, Math.min(0, (int) Math.floor(-translateY)));
            final int projectedWorldTop = (int) Math.ceil((worldMaxY - waypointY) * beamProjection);
            final int projectedSkyTop =
                    Math.max(0, (int) Math.ceil(-translateY)) + BeaconRenderer.MAX_RENDER_Y;
            beamEnd = Math.max(projectedWorldTop, projectedSkyTop);
        } else {
            beamStart = worldMinY - waypointY;
            final int skyTop =
                    Math.max(0, (int) Math.ceil(-offset.y)) + BeaconRenderer.MAX_RENDER_Y;
            beamEnd = Math.max(worldMaxY - waypointY, skyTop);
        }
        out.translateX = translateX;
        out.translateY = translateY;
        out.translateZ = translateZ;
        out.beamStart = beamStart;
        out.beamHeight = Math.max(1, beamEnd - beamStart);
        out.solidRadius = solidRadius;
        out.glowRadius = glowRadius;
        out.projection = beamProjection;
    }

    private static void submitBeam(
            final PoseStack poseStack,
            final SubmitNodeCollector collector,
            final Frame frame,
            final Vec3 offset,
            final int waypointY,
            final int rgb) {
        computeBeamGeometry(
                offset,
                waypointY,
                frame.projectionDistance,
                frame.beamBottom,
                frame.beamTop,
                BEAM_GEOMETRY);
        poseStack.pushPose();
        // the beam is built from the block corner, like vanilla's block entity renderer
        poseStack.translate(
                BEAM_GEOMETRY.translateX + BEAM_CORNER_OFFSET,
                BEAM_GEOMETRY.translateY,
                BEAM_GEOMETRY.translateZ + BEAM_CORNER_OFFSET);
        BeaconRenderer.submitBeaconBeam(
                poseStack,
                collector,
                BeaconRenderer.BEAM_LOCATION,
                1.0F,
                frame.time % BEAM_ANIMATION_PERIOD,
                BEAM_GEOMETRY.beamStart,
                BEAM_GEOMETRY.beamHeight,
                ARGB.opaque(rgb),
                BEAM_GEOMETRY.solidRadius,
                BEAM_GEOMETRY.glowRadius);
        poseStack.popPose();
    }

    private static void submitGem(
            final PoseStack poseStack,
            final SubmitNodeCollector collector,
            final float time,
            final int rgb,
            final float centre,
            final float halfHeight) {
        final float radius = halfHeight * GEM_RADIUS_RATIO;
        final float spin = time * GEM_SPIN_DEGREES_PER_TICK * Mth.DEG_TO_RAD;
        final int[] shades = {
            ARGB.color(GEM_ALPHA, ARGB.srgbLerp(GEM_UPPER_LIGHT_BLEND, rgb, WHITE_RGB)),
            ARGB.color(GEM_ALPHA, ARGB.srgbLerp(GEM_UPPER_DARK_BLEND, rgb, WHITE_RGB)),
            ARGB.color(GEM_ALPHA, ARGB.scaleRGB(rgb, GEM_LOWER_LIGHT_SCALE)),
            ARGB.color(GEM_ALPHA, ARGB.scaleRGB(rgb, GEM_LOWER_DARK_SCALE)),
        };

        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.debugQuads(),
                (pose, consumer) -> {
                    final Matrix4f matrix = pose.pose();
                    final float[] xs = new float[GEM_CORNERS];
                    final float[] zs = new float[GEM_CORNERS];
                    for (int corner = 0; corner < GEM_CORNERS; corner++) {
                        final float angle = spin + corner * Mth.HALF_PI;
                        xs[corner] = Mth.cos(angle) * radius;
                        zs[corner] = Mth.sin(angle) * radius;
                    }
                    for (int corner = 0; corner < GEM_CORNERS; corner++) {
                        final int next = (corner + 1) % GEM_CORNERS;
                        final int alternate = corner % 2;
                        triangle(
                                consumer,
                                matrix,
                                shades[alternate],
                                0.0F,
                                centre + halfHeight,
                                0.0F,
                                xs[corner],
                                centre,
                                zs[corner],
                                xs[next],
                                centre,
                                zs[next]);
                        triangle(
                                consumer,
                                matrix,
                                shades[2 + alternate],
                                0.0F,
                                centre - halfHeight,
                                0.0F,
                                xs[next],
                                centre,
                                zs[next],
                                xs[corner],
                                centre,
                                zs[corner]);
                    }
                });
    }

    private static void submitPulse(
            final PoseStack poseStack,
            final SubmitNodeCollector collector,
            final float time,
            final int rgb) {
        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.debugQuads(),
                (pose, consumer) -> {
                    final Matrix4f matrix = pose.pose();
                    for (int ring = 0; ring < 2; ring++) {
                        final float progress =
                                Mth.frac(time / PULSE_PERIOD + ring * PULSE_RING_PHASE);
                        final float outer = PULSE_START_RADIUS + PULSE_GROWTH * progress;
                        final float inner =
                                Math.max(
                                        0.0F,
                                        outer - PULSE_RING_WIDTH - PULSE_RING_THINNING * progress);
                        final float fade = 1.0F - progress;
                        final int colour =
                                ARGB.color(
                                        (int) (PULSE_MAX_ALPHA * fade * fade),
                                        ARGB.srgbLerp(PULSE_WHITE_BLEND, rgb, WHITE_RGB));
                        for (int segment = 0; segment < PULSE_SEGMENTS; segment++) {
                            final float from = segment * Mth.TWO_PI / PULSE_SEGMENTS;
                            final float to = (segment + 1) * Mth.TWO_PI / PULSE_SEGMENTS;
                            final float y = PULSE_HEIGHT;
                            consumer.addVertex(
                                            matrix, Mth.cos(from) * inner, y, Mth.sin(from) * inner)
                                    .setColor(colour);
                            consumer.addVertex(
                                            matrix, Mth.cos(from) * outer, y, Mth.sin(from) * outer)
                                    .setColor(colour);
                            consumer.addVertex(matrix, Mth.cos(to) * outer, y, Mth.sin(to) * outer)
                                    .setColor(colour);
                            consumer.addVertex(matrix, Mth.cos(to) * inner, y, Mth.sin(to) * inner)
                                    .setColor(colour);
                        }
                    }
                });
    }

    private static void submitLabel(
            final PoseStack poseStack,
            final SubmitNodeCollector collector,
            final Frame frame,
            final Waypoint waypoint,
            final int rgb,
            final double distance,
            final Vec3 labelPosition,
            final float height) {
        final boolean showName =
                frame.config.alwaysShowNames
                        || distance < NAME_DISTANCE
                        || isFocused(frame.camera, labelPosition);
        final float scale =
                TEXT_SCALE
                        * (float) Math.max(1.0D, distance / LABEL_GROWTH_START)
                        * frame.config.labelScalePercent
                        / MathUtils.PERCENT_SCALE;

        poseStack.pushPose();
        poseStack.translate(0.0F, height, 0.0F);
        poseStack.rotate(frame.camera.rotation());
        poseStack.scale(scale, -scale, scale);

        final Component distanceText = Component.literal(formatDistance(distance));
        if (showName) {
            text(
                    poseStack,
                    collector,
                    frame.font,
                    Component.literal(waypoint.name),
                    NAME_ROW_OFFSET * frame.font.lineHeight - 1,
                    rgb);
            text(
                    poseStack,
                    collector,
                    frame.font,
                    distanceText,
                    -frame.font.lineHeight,
                    DISTANCE_TEXT_RGB);
        } else {
            text(poseStack, collector, frame.font, distanceText, -frame.font.lineHeight, rgb);
        }

        poseStack.popPose();
    }

    private static void text(
            final PoseStack poseStack,
            final SubmitNodeCollector collector,
            final Font font,
            final Component text,
            final int y,
            final int rgb) {
        final float x = -font.width(text) / 2.0F;
        collector.submitText(
                poseStack,
                x,
                y,
                text.getVisualOrderText(),
                false,
                Font.DisplayMode.SEE_THROUGH,
                LightCoordsUtil.FULL_BRIGHT,
                ARGB.color(SEE_THROUGH_TEXT_ALPHA, rgb),
                ARGB.color(SEE_THROUGH_BACKGROUND_ALPHA, 0),
                0);
        collector.submitText(
                poseStack,
                x,
                y,
                text.getVisualOrderText(),
                false,
                Font.DisplayMode.NORMAL,
                LightCoordsUtil.FULL_BRIGHT,
                ARGB.opaque(rgb),
                0,
                0);
    }

    private static boolean isFocused(final Camera camera, final Vec3 target) {
        final Vec3 direction = target.subtract(camera.position()).normalize();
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

    private static void triangle(
            final VertexConsumer consumer,
            final Matrix4f matrix,
            final int colour,
            final float x0,
            final float y0,
            final float z0,
            final float x1,
            final float y1,
            final float z1,
            final float x2,
            final float y2,
            final float z2) {
        // the quad pipeline draws a triangle as a quad with its last corner repeated
        consumer.addVertex(matrix, x0, y0, z0).setColor(colour);
        consumer.addVertex(matrix, x1, y1, z1).setColor(colour);
        consumer.addVertex(matrix, x2, y2, z2).setColor(colour);
        consumer.addVertex(matrix, x2, y2, z2).setColor(colour);
    }
}
