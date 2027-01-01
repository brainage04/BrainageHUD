package io.github.brainage04.brainagehud.forge1710;

import cpw.mods.fml.client.IModGuiFactory;
import io.github.brainage04.brainagehud.legacy.LegacyHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.util.Collections;
import java.util.Set;

public final class ConfigFactory implements IModGuiFactory {
    private Minecraft minecraft;

    @Override
    public void initialize(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return minecraft == null ? null : Editor.class;
    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return Collections.emptySet();
    }

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }

    public static final class Editor extends GuiScreen {
        private final GuiScreen parent;
        private final LegacyHud hud;
        private final Canvas canvas = new Canvas();

        public Editor(GuiScreen parent) {
            this(parent, Client.settings());
        }

        Editor(GuiScreen parent, LegacyHud hud) {
            this.parent = parent;
            this.hud = hud;
        }

        @Override
        public void initGui() {
            Keyboard.enableRepeatEvents(true);
        }

        @Override
        public void drawScreen(int x, int y, float partialTicks) {
            if (mc.theWorld == null) drawDefaultBackground();
            hud.drawEditor(canvas, width, height, x, y);
        }

        @Override
        protected void mouseClicked(int x, int y, int button) {
            if (hud.click(x, y, button)) mc.displayGuiScreen(parent);
        }

        @Override
        protected void mouseReleased(int x, int y, int button) {
            hud.release();
        }

        @Override
        public void handleMouseInput() {
            super.handleMouseInput();
            int wheel = Mouse.getEventDWheel();
            if (wheel != 0) hud.scroll(Integer.signum(wheel));
        }

        @Override
        protected void keyTyped(char typed, int code) {
            if (hud.key(typed, code)) mc.displayGuiScreen(parent);
        }

        @Override
        public void onGuiClosed() {
            Keyboard.enableRepeatEvents(false);
            hud.close();
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }
    }
}
