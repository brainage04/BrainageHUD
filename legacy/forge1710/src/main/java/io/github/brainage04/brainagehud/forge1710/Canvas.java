package io.github.brainage04.brainagehud.forge1710;

import io.github.brainage04.brainagehud.legacy.HudCanvas;
import io.github.brainage04.brainagehud.legacy.HudLayout;
import io.github.brainage04.brainagehud.legacy.LegacyGlyphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

final class Canvas extends Gui implements HudCanvas {
    private static final ResourceLocation INVENTORY = new ResourceLocation("textures/gui/container/inventory.png");
    private final Minecraft mc = Minecraft.getMinecraft();
    private final RenderItem items = new RenderItem();
    private final Button button = new Button();

    private static final class Button extends GuiButton {
        Button() { super(0, 0, 0, ""); }
        void resize(int size) { width = size; }
    }

    @Override
    public void button(String label, int x, int y, int width, boolean enabled, int mouseX, int mouseY) {
        button.xPosition = x;
        button.yPosition = y;
        button.resize(width);
        button.displayString = label;
        button.enabled = enabled;
        button.drawButton(mc, mouseX, mouseY);
    }

    private String lastLabel;
    private String[] runs;

    private boolean defaultFont() {
        // This client does not expose the supplying pack on IResource.
        return mc.gameSettings.resourcePacks.isEmpty() && mc.getResourcePackRepository().getResourcePackInstance() == null
                && !mc.fontRendererObj.getUnicodeFlag() && !mc.fontRendererObj.getBidiFlag();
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
        if (label.indexOf('(') < 0 || !defaultFont()) {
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

    @Override
    public int width(String text) {
        return mc.fontRendererObj.getStringWidth(text);
    }

    @Override
    public void fill(int x, int y, int w, int h, int argb) {
        drawRect(x, y, x + w, y + h, argb);
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        mc.fontRendererObj.drawString(text, x, y, argb, shadow);
    }

    @Override
    public void push(int x, int y, float scale) {
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, 0);
        GL11.glScalef(scale, scale, 1);
    }

    @Override
    public void pop() {
        GL11.glPopMatrix();
    }

    @Override
    public void item(Object stack, int x, int y) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        RenderHelper.enableGUIStandardItemLighting();
        items.renderItemAndEffectIntoGUI(mc.fontRendererObj, mc.getTextureManager(), (ItemStack) stack, x, y);
        GL11.glPopAttrib();
    }

    @Override
    public void effectIcon(int textureIndex, int x, int y) {
        mc.getTextureManager().bindTexture(INVENTORY);
        GL11.glColor4f(1, 1, 1, 1);
        drawTexturedModalRect(x, y, textureIndex % 8 * 18, 198 + textureIndex / 8 * 18, 18, 18);
    }
}
