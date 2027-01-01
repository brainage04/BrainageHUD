package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.FoodHudConfig;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public class FoodHud implements IListHudElement<FoodHudConfig> {
    @Override
    public int leaveOutOrder() {
        return 1;
    }

    @Override
    public NumberLines allLines() {
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return new NumberLines(this.getElementConfig().coreSettings);
        }

        final FoodHudConfig config = this.getElementConfig();
        final var counts =
                InventoryCounter.countBy(
                        InventoryCounter.slots(player),
                        stack -> stack.has(DataComponents.FOOD),
                        ItemStack::getItem);
        final NumberLines lines = new NumberLines(config.coreSettings);
        lines.line("header").text(InventoryCounter.header("Food:", counts.isEmpty()));
        counts.forEach(
                (item, count) ->
                        InventoryCounter.addLine(
                                lines,
                                HudSpace.shortName(
                                        config.coreSettings,
                                        new ItemStack(item).getHoverName().getString()),
                                count,
                                config.showSlotCounts));
        return lines;
    }

    @Override
    public FoodHudConfig getElementConfig() {
        return getConfig().foodHudConfig;
    }
}
