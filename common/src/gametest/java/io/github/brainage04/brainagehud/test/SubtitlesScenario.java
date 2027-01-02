package io.github.brainage04.brainagehud.test;

import io.github.brainage04.brainagehud.hud.SubtitlesHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The subtitles, with eight of the game's longest ones at once. Both loaders run it. */
public final class SubtitlesScenario {
    public static final List<String> LONG_SOUNDS =
            List.of(
                    "entity.piglin_brute.converted_to_zombified",
                    "item.lodestone_compass.lock",
                    "entity.piglin.converted_to_zombified",
                    "entity.mooshroom.suspicious_milk",
                    "entity.illusioner.prepare_mirror",
                    "entity.zombified_piglin.angry",
                    "entity.wandering_trader.drink_potion",
                    "entity.sheep.ambient");

    private static final float RANGE = 16.0F;
    private static final int CROSSHAIR_SIZE = 15;

    private SubtitlesScenario() {}

    /** As before the first start of the mod. */
    public static void forgetSwitch(final Minecraft client) {
        client.options.showSubtitles().set(false);
        ConfigUtils.getConfig().subtitlesHudConfig.hasSwitchedSubtitlesOn = false;
    }

    /** The first tick switches the game's subtitles on. */
    public static List<String> checkSwitchedOn(final Minecraft client) {
        final List<String> faults = new ArrayList<>();
        if (!client.options.showSubtitles().get()) {
            faults.add("Show Subtitles is off after the first start");
        }
        if (!ConfigUtils.getConfig().subtitlesHudConfig.hasSwitchedSubtitlesOn) {
            faults.add("the config does not know that Show Subtitles was switched on");
        }
        return faults;
    }

    public static void playOne(final Minecraft client) {
        play(client, LONG_SOUNDS.subList(LONG_SOUNDS.size() - 1, LONG_SOUNDS.size()));
    }

    public static void play(final Minecraft client) {
        play(client, LONG_SOUNDS);
    }

    /** Behind the player, to the left and to the right in turn. */
    private static void play(final Minecraft client, final List<String> sounds) {
        final SubtitlesHud element = element();
        final var listener = client.getSoundManager().getListenerTransform();
        final Vec3 behind = listener.position().subtract(listener.forward());
        for (int i = 0; i < sounds.size(); i++) {
            final Identifier id = Identifier.withDefaultNamespace(sounds.get(i));
            final WeighedSoundEvents event = client.getSoundManager().getSoundEvent(id);
            if (event == null || event.getSubtitle() == null) {
                throw new AssertionError(id + " has no subtitle");
            }
            final Vec3 place = behind.add(listener.right().scale(i % 2 == 0 ? 1.0D : -1.0D));
            element.onPlaySound(
                    new SimpleSoundInstance(
                            id,
                            SoundSource.NEUTRAL,
                            1.0F,
                            1.0F,
                            SoundInstance.createUnseededRandom(),
                            false,
                            0,
                            SoundInstance.Attenuation.LINEAR,
                            place.x,
                            place.y,
                            place.z,
                            false),
                    event,
                    RANGE,
                    false);
        }
    }

    public static List<String> check(final Minecraft client, final int leastRows) {
        final List<String> faults = new ArrayList<>();
        final CoreSettings settings = element().getElementConfig().coreSettings;
        final ElementCorners box = corners(settings);
        if (settings.hasNoRoom || box.right <= box.left) {
            return List.of("the subtitles are gone");
        }
        final String where = "[%d,%d to %d,%d]".formatted(box.left, box.top, box.right, box.bottom);
        final int rows = HudRenderer.linesWithin(client.font, box.bottom - box.top, settings);
        System.out.printf("[STDOUT]: subtitles %s with %d rows%n", where, rows);
        if (rows < leastRows) {
            faults.add("%d rows of subtitles, not %d".formatted(rows, leastRows));
        }
        final int width = HudRenderer.getScaledWidth();
        final int height = HudRenderer.getScaledHeight();
        if (box.left < 0 || box.top < 0 || box.right > width || box.bottom > height) {
            faults.add("the subtitles leave the screen: " + where);
        }
        final int crosshairLeft = (width - CROSSHAIR_SIZE) / 2;
        final int crosshairTop = (height - CROSSHAIR_SIZE) / 2;
        if (overlap(
                box,
                new ElementCorners(
                        crosshairLeft,
                        crosshairTop,
                        crosshairLeft + CROSSHAIR_SIZE,
                        crosshairTop + CROSSHAIR_SIZE))) {
            faults.add("the subtitles cover the crosshair: " + where);
        }
        final int margin = HudSpace.screenMargin();
        final ElementCorners around =
                new ElementCorners(
                        box.left - margin,
                        box.top - margin,
                        box.right + margin,
                        box.bottom + margin);
        for (var other : HudRenderer.REGISTERED_ELEMENTS) {
            final CoreSettings others = other.getElementConfig().getCoreSettings();
            if (others != settings
                    && others.enabled
                    && !others.hasNoRoom
                    && corners(others).right > corners(others).left
                    && overlap(around, corners(others))) {
                faults.add("the subtitles " + where + " are too close to " + others.elementName);
            }
        }
        return faults;
    }

    private static SubtitlesHud element() {
        return HudRenderer.REGISTERED_ELEMENTS.stream()
                .filter(SubtitlesHud.class::isInstance)
                .map(SubtitlesHud.class::cast)
                .findFirst()
                .orElseThrow();
    }

    private static ElementCorners corners(final CoreSettings settings) {
        return HudElementEditor.CORE_SETTINGS_ELEMENTS.get(settings.elementId).corners;
    }

    private static boolean overlap(final ElementCorners first, final ElementCorners second) {
        return first.left < second.right
                && second.left < first.right
                && first.top < second.bottom
                && second.top < first.bottom;
    }
}
