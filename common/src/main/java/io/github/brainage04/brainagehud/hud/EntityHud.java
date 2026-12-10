package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.EntityHudConfig;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;

public class EntityHud implements IBasicCoreHudElement<EntityHudConfig> {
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

    @Override
    public TextList getLines() {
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
        lines.add("Entities: %d".formatted(total));
        addGroup(lines, counts, EnumGroup.CREATURES, config.showCreatures);
        addGroup(lines, counts, EnumGroup.WATER_CREATURES, config.showWaterCreatures);
        addGroup(lines, counts, EnumGroup.AMBIENT, config.showAmbient);
        addGroup(lines, counts, EnumGroup.MONSTERS, config.showMonsters);
        addGroup(lines, counts, EnumGroup.OTHERS, config.showOthers);
        return lines;
    }

    private static void addGroup(
            final TextList lines,
            final Map<EnumGroup, Integer> counts,
            final EnumGroup group,
            final boolean shown) {
        if (shown) {
            lines.add("  %s: %d".formatted(group.label, counts.getOrDefault(group, 0)));
        }
    }

    @Override
    public EntityHudConfig getElementConfig() {
        return getConfig().entityHudConfig;
    }
}
