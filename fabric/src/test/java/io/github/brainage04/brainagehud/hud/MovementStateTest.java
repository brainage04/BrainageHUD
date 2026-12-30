package io.github.brainage04.brainagehud.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainagehud.shared.EnumMovementState;
import org.junit.jupiter.api.Test;

class MovementStateTest {
    @Test
    void latchedKeysAreNotActualMovement() {
        final EnumMovementState idle = EnumMovementState.of(false, false, false, true, true);
        assertEquals("[Standing]", idle.label());
        assertTrue(idle.muted());
        final EnumMovementState blockedSprint =
                EnumMovementState.of(true, false, false, true, false);
        assertEquals("[Walking (Vanilla)]", blockedSprint.label());
        assertTrue(blockedSprint.muted());
    }

    @Test
    void aCrouchWinsDuringTheSprintTransition() {
        final EnumMovementState crouching = EnumMovementState.of(true, true, true, true, false);
        assertEquals("[Sneaking (Vanilla)]", crouching.label());
        assertFalse(crouching.muted());
        assertEquals(
                "[Sneaking (Toggled)]",
                EnumMovementState.of(false, false, true, false, true).label());
    }

    @Test
    void sprintLabelsDoNotDependOnSneakBinding() {
        assertEquals(
                "[Sprinting (Vanilla)]",
                EnumMovementState.of(true, true, false, false, true).label());
        assertEquals(
                "[Sprinting (Toggled)]",
                EnumMovementState.of(true, true, false, true, false).label());
    }
}
