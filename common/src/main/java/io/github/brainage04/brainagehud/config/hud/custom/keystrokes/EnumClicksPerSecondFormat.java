package io.github.brainage04.brainagehud.config.hud.custom.keystrokes;

public enum EnumClicksPerSecondFormat {
    NONE("None"),
    LEFT_CLICK("Left Click"),
    RIGHT_CLICK("Right Click"),
    BOTH("Both");

    private final String name;

    EnumClicksPerSecondFormat(final String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return this.name;
    }
}
