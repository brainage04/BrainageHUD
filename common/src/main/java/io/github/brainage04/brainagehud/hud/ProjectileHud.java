package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.ProjectileHudConfig;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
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
        final TextList lines = new TextList();
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return lines;
        }

        final ProjectileHudConfig config = this.getElementConfig();
        final List<ItemStack> slots = InventoryCounter.slots(player);
        final TextList rows = new TextList();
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

        lines.add(InventoryCounter.header("Projectiles:", rows.isEmpty()));
        lines.addAll(rows);
        return lines;
    }

    private static void add(
            final TextList lines,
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
            lines.add(InventoryCounter.format(label, count, config.showSlotCounts));
        }
    }

    @Override
    public ProjectileHudConfig getElementConfig() {
        return getConfig().projectileHudConfig;
    }
}
