package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.EntityHudConfig;
import io.github.brainage04.brainagehud.util.FixedNumbers;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;

public class EntityHud
        implements IBasicCoreHudElement<EntityHudConfig>, IYieldingHudElement<EntityHudConfig> {
    static final String WIDEST_COUNT = "9999";

    enum EnumGroup {
        CREATURES("Creatures"),
        WATER_CREATURES("Water Creatures"),
        AMBIENT("Ambient"),
        MONSTERS("Monsters"),
        OTHERS("Others");

        final String label;

        EnumGroup(final String label) {
            this.label = label;
        }

        static EnumGroup of(final MobCategory category) {
            return switch (category) {
                case CREATURE -> CREATURES;
                case WATER_CREATURE, UNDERGROUND_WATER_CREATURE, WATER_AMBIENT, AXOLOTLS ->
                        WATER_CREATURES;
                case AMBIENT -> AMBIENT;
                case MONSTER -> MONSTERS;
                case MISC -> OTHERS;
            };
        }
    }

    /** What {@link #size} counted, so that a frame goes through the entities once. */
    private TextList counted;

    @Override
    public TextList getLines() {
        final TextList lines = this.counted == null ? this.count() : this.counted;
        this.counted = null;
        return HudSpace.linesAboveNext(this.getElementConfig().coreSettings, lines);
    }

    private TextList count() {
        final TextList lines = new TextList();
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return lines;
        }

        final Map<EnumGroup, Integer> counts = new EnumMap<>(EnumGroup.class);
        int total = 0;
        for (Entity entity : level.entitiesForRendering()) {
            counts.merge(EnumGroup.of(entity.getType().getCategory()), 1, Integer::sum);
            total++;
        }

        final EntityHudConfig config = this.getElementConfig();
        lines.add(
                FixedNumbers.endingIn(
                        config.coreSettings,
                        Component.literal("Entities: "),
                        Integer.toString(total),
                        WIDEST_COUNT));
        this.addGroup(lines, counts, EnumGroup.CREATURES, config.showCreatures);
        this.addGroup(lines, counts, EnumGroup.WATER_CREATURES, config.showWaterCreatures);
        this.addGroup(lines, counts, EnumGroup.AMBIENT, config.showAmbient);
        this.addGroup(lines, counts, EnumGroup.MONSTERS, config.showMonsters);
        this.addGroup(lines, counts, EnumGroup.OTHERS, config.showOthers);
        return lines;
    }

    private void addGroup(
            final TextList lines,
            final Map<EnumGroup, Integer> counts,
            final EnumGroup group,
            final boolean shown) {
        if (shown) {
            lines.add(
                    FixedNumbers.endingIn(
                            this.getElementConfig().coreSettings,
                            Component.literal("  %s: ".formatted(group.label)),
                            Integer.toString(counts.getOrDefault(group, 0)),
                            WIDEST_COUNT));
        }
    }

    @Override
    public Size size() {
        this.counted = this.count();
        return HudSpace.textSize(this.getElementConfig().coreSettings, this.counted, 2);
    }

    @Override
    public void extractRenderState(
            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
        IYieldingHudElement.super.extractRenderState(graphics, deltaTracker);
    }

    @Override
    public EntityHudConfig getElementConfig() {
        return getConfig().entityHudConfig;
    }
}
