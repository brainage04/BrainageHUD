package io.github.brainage04.brainagehud.waypoint;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.brainage04.brainagehud.config.other.WaypointConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.SectionPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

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

    private static final int PULSE_SEGMENTS = 48;
    private static final double PULSE_DISTANCE = 48.0D;

    private static final double MIN_PROJECTION_DISTANCE = 8.0D;
    private static final double BEAM_WIDEN_DISTANCE = 64.0D;
    private static final double BEAM_MIN_HORIZONTAL_DISTANCE = 1.5D;
    private static final float BEAM_CORNER_OFFSET = -0.5F;
    private static final float BEAM_ANIMATION_PERIOD = 40.0F;
    private static final float BEAM_SOLID_RADIUS = 0.09F;
    private static final float BEAM_GLOW_RADIUS = 0.15F;

    static final int RGB_MASK = 0xFFFFFF;
    private static final int WHITE_RGB = 0xFFFFFF;

    private static final double STANDING_MIN_OFFSET_Y = -2.5D;
    private static final double STANDING_MAX_OFFSET_Y = 0.5D;

    private static final float BOB_AMPLITUDE = 0.12F;
    private static final float BOB_SPEED = 0.08F;
    private static final float GEM_HALF_HEIGHT_RATIO = 0.36F;
    private static final float GEM_BASE_HEIGHT = 0.1F;
    private static final float GEM_HOVER_HEIGHT = 1.3F;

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

    private static final long METRES_PER_KILOMETRE = 1000L;

    // Reused on the render thread to avoid allocations every frame.
    private static final BeamGeometry BEAM_GEOMETRY = new BeamGeometry();
    private static final List<Waypoint> WAYPOINTS = new ArrayList<>();

    private WaypointRenderer() {}

    public static void submit(
            final PoseStack poseStack, final SubmitNodeCollector collector, final Camera camera) {
        final WaypointConfig config = getConfig().waypointConfig;
        final Minecraft minecraft = Minecraft.getInstance();
        final ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }

        collectShown(level, config, WAYPOINTS);
        if (WAYPOINTS.isEmpty()) {
            return;
        }

        final float fogPartialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        final float environmentalFogEnd =
                camera.attributeProbe()
                        .getValue(EnvironmentAttributes.FOG_END_DISTANCE, fogPartialTick);
        final double projectionDistance =
                projectionDistance(
                        minecraft.options.getEffectiveRenderDistance(), environmentalFogEnd);
        final Frame frame =
                new Frame(
                        camera,
                        config,
                        time(minecraft, level),
                        projectionDistance,
                        level.getMinY(),
                        level.getMaxY() + 1);

        for (int i = 0; i < WAYPOINTS.size(); i++) {
            submitWaypoint(poseStack, collector, frame, WAYPOINTS.get(i));
        }
    }

    /** Puts the waypoints that the player sees in this dimension into {@code shown}. */
    static void collectShown(
            final ClientLevel level, final WaypointConfig config, final List<Waypoint> shown) {
        shown.clear();
        if (!config.showInWorld) {
            return;
        }
        final String dimension = level.dimension().identifier().toString();
        if (config.showWorldCentre) {
            shown.add(WorldCentre.in(dimension));
        }
        final List<Waypoint> waypoints = WaypointStore.current().orElse(List.of());
        for (int i = 0; i < waypoints.size(); i++) {
            final Waypoint waypoint = waypoints.get(i);
            if (waypoint.visible && waypoint.dimension.equals(dimension)) {
                shown.add(waypoint);
            }
        }
    }

    /** The game time that the markers move with. */
    static float time(final Minecraft minecraft, final ClientLevel level) {
        return Math.floorMod(level.getGameTime(), (long) SharedConstants.TICKS_PER_GAME_DAY)
                + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    /** Standing on a waypoint, its gem and label would sit in the player's face. */
    static boolean isStandingOn(final Vec3 offset) {
        return offset.horizontalDistance() < 1.0D
                && offset.y > STANDING_MIN_OFFSET_Y
                && offset.y < STANDING_MAX_OFFSET_Y;
    }

    static float markerSize(final double distance) {
        return (float) Math.max(1.0D, distance / MARKER_GROWTH_START);
    }

    static float gemHalfHeight(final float markerSize) {
        return GEM_HALF_HEIGHT_RATIO * markerSize;
    }

    /** How far the centre of the gem is above the ground. */
    static float gemCentre(final float time, final float markerSize) {
        final float bob = BOB_AMPLITUDE * Mth.sin(time * BOB_SPEED);
        return GEM_BASE_HEIGHT + (GEM_HOVER_HEIGHT + bob) * markerSize;
    }

    private record Frame(
            Camera camera,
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
            if (!isStandingOn(offset)) {
                final float markerSize = markerSize(distance);
                submitGem(
                        poseStack,
                        collector,
                        frame.time,
                        rgb,
                        gemCentre(frame.time, markerSize),
                        gemHalfHeight(markerSize));
            }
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
