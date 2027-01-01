package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.EntityHudConfig;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;

public class EntityHud implements IListHudElement<EntityHudConfig> {
    /** It is the first of its stack to go. */
    private static final int LEAVE_OUT_ORDER = 3;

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
    public int leaveOutOrder() {
        return LEAVE_OUT_ORDER;
    }

    @Override
    public NumberLines allLines() {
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

        lines.line("header").text(InventoryCounter.header("Entities:", false));
        addCount(lines, counts, EnumGroup.CREATURES, config.showCreatures);
        addCount(lines, counts, EnumGroup.WATER_CREATURES, config.showWaterCreatures);
        addCount(lines, counts, EnumGroup.AMBIENT, config.showAmbient);
        addCount(lines, counts, EnumGroup.MONSTERS, config.showMonsters);
        addCount(lines, counts, EnumGroup.OTHERS, config.showOthers);
        InventoryCounter.addLine(lines, "Total", total);
        return lines;
    }

    private static void addCount(
            final NumberLines lines,
            final Map<EnumGroup, Integer> counts,
            final EnumGroup group,
            final boolean shown) {
        if (shown) {
            InventoryCounter.addLine(lines, group.label, counts.getOrDefault(group, 0));
        }
    }

    @Override
    public EntityHudConfig getElementConfig() {
        return getConfig().entityHudConfig;
    }
}
