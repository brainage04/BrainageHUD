package io.github.brainage04.brainagehud.shared;

/** Actual movement wins over a latched key. Toggling while stationary is not sprinting. */
public enum EnumMovementState {
    STANDING("[Standing]", true),
    WALKING("[Walking (Vanilla)]", true),
    SPRINTING("[Sprinting (Vanilla)]", false),
    SPRINT_TOGGLED("[Sprinting (Toggled)]", false),
    SNEAKING("[Sneaking (Vanilla)]", false),
    SNEAK_TOGGLED("[Sneaking (Toggled)]", false);

    private final String label;
    private final boolean muted;

    EnumMovementState(final String label, final boolean muted) {
        this.label = label;
        this.muted = muted;
    }

    public String label() {
        return this.label;
    }

    public boolean muted() {
        return this.muted;
    }

    public static EnumMovementState of(
            final boolean moving,
            final boolean sprinting,
            final boolean sneaking,
            final boolean sprintToggled,
            final boolean sneakToggled) {
        if (sneaking) {
            return sneakToggled ? SNEAK_TOGGLED : SNEAKING;
        }
        if (sprinting) {
            return sprintToggled ? SPRINT_TOGGLED : SPRINTING;
        }
        return moving ? WALKING : STANDING;
    }
}
