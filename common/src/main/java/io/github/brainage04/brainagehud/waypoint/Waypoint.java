package io.github.brainage04.brainagehud.waypoint;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** A user-created waypoint in one dimension of one world. Serialised with Gson. */
public final class Waypoint {
    private static final double BLOCK_CENTRE_OFFSET = 0.5D;

    public String name;
    public int x;
    public int y;
    public int z;

    public String dimension;

    public int colour;

    public boolean visible = true;

    public Waypoint(
            final String name, final BlockPos pos, final String dimension, final int colour) {
        this.name = name;
        this.x = pos.getX();
        this.y = pos.getY();
        this.z = pos.getZ();
        this.dimension = dimension;
        this.colour = colour;
    }

    /**
     * Without it Gson allocates through Unsafe and skips the field initialisers above (Gson 2.14.0
     * {@code ConstructorConstructor#newUnsafeAllocator}).
     */
    private Waypoint() {}

    public BlockPos pos() {
        return new BlockPos(this.x, this.y, this.z);
    }

    double distanceToSqr(final Vec3 from) {
        return from.distanceToSqr(
                this.x + BLOCK_CENTRE_OFFSET, this.y, this.z + BLOCK_CENTRE_OFFSET);
    }

    public Vec3 standingPosition() {
        return new Vec3(this.x + BLOCK_CENTRE_OFFSET, this.y, this.z + BLOCK_CENTRE_OFFSET);
    }
}
