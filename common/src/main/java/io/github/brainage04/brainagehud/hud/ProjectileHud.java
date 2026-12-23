package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ProjectileHudConfig;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ProjectileHud implements IBasicCoreHudElement<ProjectileHudConfig> {
    @Override
    public TextList getLines() {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return new TextList();
        }

        final ProjectileHudConfig config = this.getElementConfig();
        final List<ItemStack> slots = InventoryCounter.slots(player);
        final Map<String, InventoryCounter.Count> counts = new LinkedHashMap<>();
        add(counts, slots, config.showArrows, "Arrows", stack -> stack.is(ItemTags.ARROWS));
        add(
                counts,
                slots,
                config.showSnowballs,
                "Snowballs",
                stack -> stack.is(Items.SNOWBALL));
        add(counts, slots, config.showEggs, "Eggs", stack -> stack.is(ItemTags.EGGS));
        add(
                counts,
                slots,
                config.showEnderPearls,
                "Ender Pearls",
                stack -> stack.is(Items.ENDER_PEARL));
        add(
                counts,
                slots,
                config.showWindCharges,
                "Wind Charges",
                stack -> stack.is(Items.WIND_CHARGE));

        final NumberLines lines = new NumberLines(config.coreSettings);
        lines.line("header").text(InventoryCounter.header("Projectiles:", counts.isEmpty()));
        counts.forEach(
                (label, count) ->
                        InventoryCounter.addLine(lines, label, count, config.showSlotCounts));
        return lines.build();
    }

    private static void add(
            final Map<String, InventoryCounter.Count> counts,
            final List<ItemStack> slots,
            final boolean shown,
            final String label,
            final Predicate<ItemStack> matches) {
        if (!shown) {
            return;
        }
        final InventoryCounter.Count count = InventoryCounter.count(slots, matches);
        if (count.total() > 0) {
            counts.put(label, count);
        }
    }

    @Override
    public ProjectileHudConfig getElementConfig() {
        return getConfig().projectileHudConfig;
    }
}
