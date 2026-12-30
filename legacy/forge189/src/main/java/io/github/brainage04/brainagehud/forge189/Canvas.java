package io.github.brainage04.brainagehud.forge189;

import io.github.brainage04.brainagehud.legacy.HudCanvas;
import io.github.brainage04.brainagehud.legacy.HudLayout;
import io.github.brainage04.brainagehud.legacy.LegacyGlyphs;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.io.IOUtils;

final class Canvas extends Gui implements HudCanvas, IResourceManagerReloadListener {
    static final Canvas INSTANCE = new Canvas();
    private static final ResourceLocation INVENTORY = new ResourceLocation("textures/gui/container/inventory.png");
    private final Minecraft mc = Minecraft.getMinecraft();
    private final GuiButton button = new GuiButton(0, 0, 0, "");
    private boolean vanilla;
    private String lastLabel;
    private String[] runs;

    @Override
    public void onResourceManagerReload(IResourceManager manager) {
        // In development even Forge's pack can supply the vanilla font. Compare the actual files once per reload.
        ResourceLocation ascii = new ResourceLocation("textures/font/ascii.png");
        try (InputStream active = manager.getResource(ascii).getInputStream();
             InputStream original = mc.mcDefaultResourcePack.getInputStream(ascii)) {
            vanilla = IOUtils.contentEquals(active, original);
        } catch (IOException unavailable) {
            vanilla = false;
        }
    }

    private boolean defaultFont() {
        return vanilla && !mc.fontRendererObj.getUnicodeFlag() && !mc.fontRendererObj.getBidiFlag();
    }

    @Override
    public int movementWidth(String label) {
        if (!defaultFont()) return width(label);
        int result = 0;
        for (int i = 0; i < label.length(); i++) {
            char glyph = label.charAt(i);
            result += HudLayout.movementAdvance(glyph, mc.fontRendererObj.getCharWidth(glyph));
        }
        return result;
    }

    @Override
    public void movementText(String label, int x, int y, int argb, boolean shadow) {
        if (label.indexOf('(') < 0 && label.indexOf(')') < 0 || !defaultFont()) {
            text(label, x, y, argb, shadow);
            return;
        }
        if (!label.equals(lastLabel)) {
            lastLabel = label;
            runs = label.split("(?=[()])|(?<=[()])");
        }
        for (String run : runs) {
            int nativeWidth = width(run);
            int advance = run.length() == 1 ? HudLayout.movementAdvance(run.charAt(0), nativeWidth) : nativeWidth;
            if (advance == nativeWidth) {
                text(run, x, y, argb, shadow);
            } else {
                LegacyGlyphs.draw(this, run, x, y, advance, argb, shadow);
            }
            x += advance;
        }
    }

    static void begin() {
        GlStateManager.disableDepth();
        GlStateManager.disableLighting();
    }

    static void end() {
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableDepth();
    }

    @Override
    public int width(String text) {
        return mc.fontRendererObj.getStringWidth(text);
    }

    @Override
    public void fill(int x, int y, int w, int h, int argb) {
        drawRect(x, y, x + w, y + h, argb);
    }

    @Override
    public void button(String label, int x, int y, int width, boolean enabled, int mouseX, int mouseY) {
        button.displayString = label;
        button.xPosition = x;
        button.yPosition = y;
        button.setWidth(width);
        button.enabled = enabled;
        button.drawButton(mc, mouseX, mouseY);
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        mc.fontRendererObj.drawString(text, x, y, argb, shadow);
    }

    @Override
    public void push(int x, int y, float scale) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0);
        GlStateManager.scale(scale, scale, 1);
    }

    @Override
    public void pop() {
        GlStateManager.popMatrix();
    }

    @Override
    public void item(Object stack, int x, int y) {
        GlStateManager.enableDepth();
        RenderHelper.enableGUIStandardItemLighting();
        mc.getRenderItem().renderItemAndEffectIntoGUI((ItemStack) stack, x, y);
        RenderHelper.disableStandardItemLighting();
        GlStateManager.disableDepth();
    }

    @Override
    public void effectIcon(int textureIndex, int x, int y) {
        mc.getTextureManager().bindTexture(INVENTORY);
        GlStateManager.color(1, 1, 1, 1);
        drawTexturedModalRect(x, y, textureIndex % 8 * 18, 198 + textureIndex / 8 * 18, 18, 18);
    }
}
