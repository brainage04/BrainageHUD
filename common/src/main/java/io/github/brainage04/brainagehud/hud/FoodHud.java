package io.github.brainage04.brainagehud.hud;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.basic.FoodHudConfig;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.brainagehud.util.InventoryCounter;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public class FoodHud implements IBasicCoreHudElement<FoodHudConfig> {
    @Override
    public TextList getLines() {
        final TextList lines = new TextList();
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return lines;
        }

        final boolean showSlots = this.getElementConfig().showSlotCounts;
        final TextList rows = new TextList();
        InventoryCounter.countBy(
                        InventoryCounter.slots(player),
                        stack -> stack.has(DataComponents.FOOD),
                        ItemStack::getItem)
                .forEach(
                        (item, count) ->
                                rows.add(
                                        InventoryCounter.line(
                                                new ItemStack(item).getHoverName().getString(),
                                                count,
                                                showSlots)));

        lines.add(InventoryCounter.header("Food:", rows.isEmpty()));
        lines.addAll(rows);
        return HudSpace.linesAboveNext(this.getElementConfig().coreSettings, lines);
    }

    @Override
    public FoodHudConfig getElementConfig() {
        return getConfig().foodHudConfig;
    }
}
