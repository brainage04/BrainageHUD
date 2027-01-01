package io.github.brainage04.brainagehud.util;

/** An item in the HUD that can be see-through, unlike the game's own. */
public interface IFadedItem {
    int OPAQUE = 0xFF;

    void brainagehud$setAlpha(int alpha);

    int brainagehud$alpha();
}
