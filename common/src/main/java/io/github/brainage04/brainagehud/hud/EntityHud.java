package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.EntityHudConfig;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;

public class EntityHud
        implements IBasicCoreHudElement<EntityHudConfig>, IYieldingHudElement<EntityHudConfig> {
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
    private NumberLines counted;

    @Override
    public TextList getLines() {
        final NumberLines lines = this.counted == null ? this.count() : this.counted;
        this.counted = null;
        return HudSpace.linesAboveNext(this.getElementConfig().coreSettings, lines);
    }

    private NumberLines count() {
        final EntityHudConfig config = this.getElementConfig();
        final NumberLines lines = new NumberLines(config.coreSettings);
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

        lines.line("counts").label("Entities: ").value(Integer.toString(total));
        addCount(lines, counts, EnumGroup.CREATURES, config.showCreatures);
        addCount(lines, counts, EnumGroup.WATER_CREATURES, config.showWaterCreatures);
        addCount(lines, counts, EnumGroup.AMBIENT, config.showAmbient);
        addCount(lines, counts, EnumGroup.MONSTERS, config.showMonsters);
        addCount(lines, counts, EnumGroup.OTHERS, config.showOthers);
        return lines;
    }

    private static void addCount(
            final NumberLines lines,
            final Map<EnumGroup, Integer> counts,
            final EnumGroup group,
            final boolean shown) {
        if (shown) {
            lines.line("counts")
                    .label("  %s: ".formatted(group.label))
                    .value(Integer.toString(counts.getOrDefault(group, 0)));
        }
    }

    @Override
    public Size size() {
        this.counted = this.count();
        return HudSpace.textSize(this.getElementConfig().coreSettings, this.counted.build(), 2);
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
