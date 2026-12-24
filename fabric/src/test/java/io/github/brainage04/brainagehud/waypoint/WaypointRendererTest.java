package io.github.brainage04.brainagehud.waypoint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class WaypointRendererTest {
    private static final double EPSILON = 1.0E-4D;
    private static final int OVERWORLD_MIN_Y = -64;
    private static final int OVERWORLD_MAX_Y = 320;
    private static final float OVERWORLD_FOG_END = 1024.0F;
    private static final float NETHER_FOG_END = 96.0F;

    @Test
    void worldCentreWithLargeVerticalOffsetStaysAtTrueHorizontalDepth() {
        final double cameraY = -58.38D;
        final Vec3 offset = new Vec3(-12.0D, WorldCentre.POS.getY() - cameraY, 21.0D);
        final double projectionDistance = WaypointRenderer.projectionDistance(5, OVERWORLD_FOG_END);

        assertTrue(offset.length() > projectionDistance);
        assertTrue(offset.horizontalDistance() < projectionDistance);

        final WaypointRenderer.BeamGeometry beam = new WaypointRenderer.BeamGeometry();
        WaypointRenderer.computeBeamGeometry(
                offset,
                WorldCentre.POS.getY(),
                projectionDistance,
                OVERWORLD_MIN_Y,
                OVERWORLD_MAX_Y,
                beam);

        assertEquals(1.0F, beam.projection, EPSILON);
        assertEquals(offset.x, beam.translateX, EPSILON);
        assertEquals(offset.y, beam.translateY, EPSILON);
        assertEquals(offset.z, beam.translateZ, EPSILON);
        assertEquals(OVERWORLD_MIN_Y - WorldCentre.POS.getY(), beam.beamStart);
        assertTrue(
                beam.translateY + beam.beamStart + beam.beamHeight >= BeaconRenderer.MAX_RENDER_Y,
                "Beam top should reach at least BeaconRenderer.MAX_RENDER_Y above the camera");
    }

    @Test
    void closeHighAltitudeBeamReachesAboveCameraWithoutCutoff() {
        final double cameraY = 280.0D;
        final int waypointY = 64;
        final Vec3 offset = new Vec3(0.0D, waypointY - cameraY, 20.0D);
        final double projectionDistance =
                WaypointRenderer.projectionDistance(12, OVERWORLD_FOG_END);

        final WaypointRenderer.BeamGeometry beam = new WaypointRenderer.BeamGeometry();
        WaypointRenderer.computeBeamGeometry(
                offset, waypointY, projectionDistance, OVERWORLD_MIN_Y, OVERWORLD_MAX_Y, beam);

        assertEquals(1.0F, beam.projection, EPSILON);
        assertEquals(20.0D, beam.translateZ, EPSILON);
        assertTrue(
                beam.translateY + beam.beamStart + beam.beamHeight >= BeaconRenderer.MAX_RENDER_Y);
    }

    @Test
    void distantBeamProjectsHorizontallyStartsAtWaypointBaseAndReachesSky() {
        final double cameraY = 65.62D;
        final int waypointY = 64;
        final double projectionDistance =
                WaypointRenderer.projectionDistance(12, OVERWORLD_FOG_END);
        final WaypointRenderer.BeamGeometry beam = new WaypointRenderer.BeamGeometry();

        for (Vec3 offset :
                new Vec3[] {
                    new Vec3(88.0D, waypointY - cameraY, 321.0D),
                    new Vec3(-1200.0D, waypointY - cameraY, 4800.0D)
                }) {
            WaypointRenderer.computeBeamGeometry(
                    offset, waypointY, projectionDistance, OVERWORLD_MIN_Y, OVERWORLD_MAX_Y, beam);

            final double expectedProjection = projectionDistance / offset.horizontalDistance();
            assertEquals(expectedProjection, beam.projection, EPSILON);
            assertEquals(projectionDistance, Math.hypot(beam.translateX, beam.translateZ), EPSILON);
            assertEquals(offset.x / offset.z, beam.translateX / beam.translateZ, EPSILON);
            assertEquals(0, beam.beamStart);
            assertTrue(
                    beam.translateY + beam.beamStart + beam.beamHeight
                            >= BeaconRenderer.MAX_RENDER_Y,
                    "Projected distant beam should reach high into the sky");
        }
    }

    @Test
    void distantElevatedBeamExtendsDownToHorizonWithoutPassingWorldMinY() {
        final double cameraY = -58.38D;
        final double projectionDistance = WaypointRenderer.projectionDistance(5, OVERWORLD_FOG_END);
        final Vec3 offset = new Vec3(0.0D, WorldCentre.POS.getY() - cameraY, 200.0D);
        final WaypointRenderer.BeamGeometry beam = new WaypointRenderer.BeamGeometry();

        WaypointRenderer.computeBeamGeometry(
                offset,
                WorldCentre.POS.getY(),
                projectionDistance,
                OVERWORLD_MIN_Y,
                OVERWORLD_MAX_Y,
                beam);

        assertTrue(beam.projection < 1.0F);
        assertTrue(
                beam.beamStart < 0,
                "Distant elevated beam should extend below waypointY toward the horizon");
        final double bottomRelativeToCamera = beam.translateY + beam.beamStart;
        assertTrue(
                bottomRelativeToCamera <= 0.0D && bottomRelativeToCamera > -1.0D,
                "Beam bottom should sit at the horizon without poking down into foreground ground");
        assertTrue(
                beam.translateY + beam.beamStart + beam.beamHeight >= BeaconRenderer.MAX_RENDER_Y);

        final Vec3 voidOffset = new Vec3(0.0D, WorldCentre.POS.getY() - (-100.0D), 200.0D);
        WaypointRenderer.computeBeamGeometry(
                voidOffset,
                WorldCentre.POS.getY(),
                projectionDistance,
                OVERWORLD_MIN_Y,
                OVERWORLD_MAX_Y,
                beam);
        final int projectedMinStart =
                (int) Math.floor((OVERWORLD_MIN_Y - WorldCentre.POS.getY()) * beam.projection);
        assertEquals(projectedMinStart, beam.beamStart);
    }

    @Test
    void projectionDistanceStaysStrictlyInsideVanillaRenderDistanceFogStart() {
        // FogRenderer#setupFog (mc-src 26.3) computes renderDistanceStart inline without exposing
        // a helper, so the test mirrors its formula.
        for (int chunks = 1; chunks <= 64; chunks++) {
            final float blocks = chunks * (float) SectionPos.SECTION_SIZE;
            final float fogSpan = Mth.clamp(blocks / 10.0F, 4.0F, 64.0F);
            final float fogStart = blocks - fogSpan;
            final double projectionDistance =
                    WaypointRenderer.projectionDistance(chunks, OVERWORLD_FOG_END);
            assertTrue(
                    projectionDistance < fogStart,
                    "RD="
                            + chunks
                            + " projectionDistance="
                            + projectionDistance
                            + " must stay below fogStart="
                            + fogStart);
        }
    }

    @Test
    void projectionDistanceStaysInsideNetherEnvironmentalFog() {
        for (int chunks = 2; chunks <= 32; chunks++) {
            final double projectionDistance =
                    WaypointRenderer.projectionDistance(chunks, NETHER_FOG_END);
            assertTrue(
                    projectionDistance < NETHER_FOG_END,
                    "RD="
                            + chunks
                            + " projectionDistance="
                            + projectionDistance
                            + " must stay below Nether fogEnd="
                            + NETHER_FOG_END);
        }
    }

    @Test
    void formatDistanceFormatsMetresAndKilometres() {
        assertEquals("12 m", WaypointRenderer.formatDistance(12.4D));
        assertEquals("999 m", WaypointRenderer.formatDistance(999.4D));
        assertEquals("1.0 km", WaypointRenderer.formatDistance(1000.0D));
        assertEquals("2.5 km", WaypointRenderer.formatDistance(2500.0D));
    }
}
