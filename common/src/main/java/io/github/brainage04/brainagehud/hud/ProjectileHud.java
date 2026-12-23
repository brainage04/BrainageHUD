package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ProjectileHudConfig;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.List;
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
        final NumberLines rows = new NumberLines(config.coreSettings);
        add(rows, slots, config, config.showArrows, "Arrows", stack -> stack.is(ItemTags.ARROWS));
        add(
                rows,
                slots,
                config,
                config.showSnowballs,
                "Snowballs",
                stack -> stack.is(Items.SNOWBALL));
        add(rows, slots, config, config.showEggs, "Eggs", stack -> stack.is(ItemTags.EGGS));
        add(
                rows,
                slots,
                config,
                config.showEnderPearls,
                "Ender Pearls",
                stack -> stack.is(Items.ENDER_PEARL));
        add(
                rows,
                slots,
                config,
                config.showWindCharges,
                "Wind Charges",
                stack -> stack.is(Items.WIND_CHARGE));

        final TextList counts = rows.build();
        final TextList lines = new TextList();
        lines.add(InventoryCounter.header("Projectiles:", counts.isEmpty()));
        lines.addAll(counts);
        return lines;
    }

    private static void add(
            final NumberLines lines,
            final List<ItemStack> slots,
            final ProjectileHudConfig config,
            final boolean shown,
            final String label,
            final Predicate<ItemStack> matches) {
        if (!shown) {
            return;
        }
        final InventoryCounter.Count count = InventoryCounter.count(slots, matches);
        if (count.total() > 0) {
            InventoryCounter.addLine(lines, label, count, config.showSlotCounts);
        }
    }

    @Override
    public ProjectileHudConfig getElementConfig() {
        return getConfig().projectileHudConfig;
    }
}
