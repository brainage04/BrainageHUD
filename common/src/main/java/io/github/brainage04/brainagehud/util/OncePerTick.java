package io.github.brainage04.brainagehud.util;

import io.github.brainage04.brainagehud.event.ModTickEvents;
import java.util.function.Supplier;

/**
 * Builds what an element shows once per client tick instead of once per frame. The game changes
 * the values behind it that often, so the frames in between would build the same again.
 */
public final class OncePerTick<T> {
    private final Supplier<T> builder;
    private T value;
    private int builtAt;

    public OncePerTick(final Supplier<T> builder) {
        this.builder = builder;
    }

    /** Do not change what this returns: later frames get the same object. */
    public T get() {
        final int now = ModTickEvents.getTicks();
        if (this.value == null || this.builtAt != now) {
            this.value = this.builder.get();
            this.builtAt = now;
        }
        return this.value;
    }

    /** Makes the next {@link #get} build again, for a value that changed between two ticks. */
    public void expire() {
        this.value = null;
    }
}
