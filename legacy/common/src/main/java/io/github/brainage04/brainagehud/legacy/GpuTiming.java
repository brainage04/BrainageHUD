package io.github.brainage04.brainagehud.legacy;

import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.ContextCapabilities;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GLContext;

/** Render-thread GPU timestamps. Drop a sample rather than waiting for the GPU if the queue fills. */
public final class GpuTiming implements AutoCloseable {
    private static final int PAIRS = 4;
    private final int[] starts = new int[PAIRS];
    private final int[] ends = new int[PAIRS];
    private final long[] intervals = new long[PAIRS];
    private int first, pending;
    private int submitted = -1;
    private long previousStart;
    private double millis = -1, usage = -1;
    private boolean allocated, unavailable;

    public void start() {
        if (unavailable || !allocated && !allocate()) return;
        long now = System.nanoTime();
        if (pending > 0) {
            int previous = (first + pending - 1) % PAIRS;
            if (intervals[previous] == 0) intervals[previous] = now - previousStart;
        }
        previousStart = now;
        while (pending > 0 && GL15.glGetQueryObjecti(ends[first], GL15.GL_QUERY_RESULT_AVAILABLE) != 0) {
            // Timestamp queries execute in order, so the matching start is now available too.
            long start = ARBTimerQuery.glGetQueryObjectui64(starts[first], GL15.GL_QUERY_RESULT);
            long end = ARBTimerQuery.glGetQueryObjectui64(ends[first], GL15.GL_QUERY_RESULT);
            if (end >= start && intervals[first] > 0) {
                millis = (end - start) / 1_000_000d;
                usage = Math.min(100d, (end - start) * 100d / intervals[first]);
            }
            first = (first + 1) % PAIRS;
            pending--;
        }
        if (pending == PAIRS) return;
        submitted = (first + pending) % PAIRS;
        intervals[submitted] = 0;
        ARBTimerQuery.glQueryCounter(starts[submitted], ARBTimerQuery.GL_TIMESTAMP);
    }

    public void end(HudFrame frame) {
        frame.gpuFrameTime = millis;
        frame.gpuUsage = usage;
        if (submitted < 0) return;
        ARBTimerQuery.glQueryCounter(ends[submitted], ARBTimerQuery.GL_TIMESTAMP);
        pending++;
        submitted = -1;
    }

    private boolean allocate() {
        ContextCapabilities gl = GLContext.getCapabilities();
        if (!gl.OpenGL15 || !(gl.GL_ARB_timer_query || gl.OpenGL33)) {
            unavailable = true;
            return false;
        }
        allocated = true;
        for (int i = 0; i < PAIRS; i++) {
            starts[i] = GL15.glGenQueries();
            ends[i] = GL15.glGenQueries();
            if (starts[i] == 0 || ends[i] == 0) {
                close();
                unavailable = true;
                return false;
            }
        }
        return true;
    }

    /** Call on disable or world unload, while the client still owns its render context. */
    @Override public void close() {
        unavailable = false;
        if (!allocated) return;
        boolean active = Display.isCreated();
        for (int i = 0; i < PAIRS; i++) {
            if (active && starts[i] != 0) GL15.glDeleteQueries(starts[i]);
            if (active && ends[i] != 0) GL15.glDeleteQueries(ends[i]);
            starts[i] = ends[i] = 0;
        }
        first = pending = 0;
        submitted = -1;
        millis = usage = -1;
        allocated = false;
    }
}
