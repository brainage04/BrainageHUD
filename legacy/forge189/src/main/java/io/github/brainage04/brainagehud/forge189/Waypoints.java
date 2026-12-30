package io.github.brainage04.brainagehud.forge189;

import io.github.brainage04.brainagehud.legacy.LegacyHud;
import io.github.brainage04.brainagehud.legacy.WaypointRenderer;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

final class Waypoints implements WaypointRenderer {
    private static final ResourceLocation BEAM = new ResourceLocation("textures/entity/beacon_beam.png");
    private static final double FOCUS = Math.cos(Math.toRadians(5));
    private final Minecraft mc = Minecraft.getMinecraft();
    private Vec3 eye, look;
    private float partialTicks, time;
    private double eyeHeight;
    private boolean lighting, fog, depth, cull, blend, texture, lightmap, alpha, depthMask;

    void render(LegacyHud hud, float partialTicks) {
        this.partialTicks = partialTicks;
        hud.drawWaypoints(this);
        if (eye != null) restore();
    }

    // Only touch GL if there's a visible waypoint. Use GlStateManager throughout to keep its cache in sync.
    private void begin() {
        Entity camera = mc.getRenderViewEntity();
        eye = camera.getPositionEyes(partialTicks);
        eyeHeight = camera.getEyeHeight();
        look = camera.getLook(partialTicks);
        time = mc.theWorld.getTotalWorldTime() % 24000 + partialTicks;
        lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        fog = GL11.glIsEnabled(GL11.GL_FOG);
        depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        blend = GL11.glIsEnabled(GL11.GL_BLEND);
        texture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        lightmap = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
        GlStateManager.disableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        GlStateManager.disableLighting();
        GlStateManager.disableFog();
        GlStateManager.disableCull();
        GlStateManager.depthMask(false);
    }

    private void restore() {
        eye = null;
        GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
        if (lightmap) GlStateManager.enableTexture2D();
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        if (lighting) GlStateManager.enableLighting();
        if (fog) GlStateManager.enableFog();
        if (cull) GlStateManager.enableCull();
        if (texture) GlStateManager.enableTexture2D(); else GlStateManager.disableTexture2D();
        if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
        if (depth) GlStateManager.enableDepth(); else GlStateManager.disableDepth();
        if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
        GlStateManager.depthMask(depthMask);
        GlStateManager.color(1, 1, 1, 1);
    }

    @Override
    public void draw(int x, int y, int z, int rgb, String name, boolean beam, boolean marker,
                     boolean label, boolean alwaysShowName, float labelScale) {
        if (eye == null) begin();
        double dx = x + 0.5 - eye.xCoord, dy = y - eye.yCoord, dz = z + 0.5 - eye.zCoord;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double distance = Math.sqrt(horizontal * horizontal + dy * dy);
        boolean standing = horizontal < 1 && dy > -2.5 && dy < 0.5;
        double far = Math.max(32, mc.gameSettings.renderDistanceChunks * 8);
        double scale = distance > far ? far / distance : 1;
        double size = Math.max(1, distance / 24);
        double centre = 0.1 + (1.3 + Math.sin(time * 0.08) * 0.12) * size;
        // The world matrix starts at the feet. Project distant markers about the eye to avoid far-plane clipping.
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, eyeHeight, 0);
        GlStateManager.scale(scale, scale, scale);
        GlStateManager.translate(dx, dy, dz);
        GlStateManager.enableDepth();
        GlStateManager.disableAlpha();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        if (beam && horizontal > 1.5) beam(y, horizontal, rgb);
        if (marker) {
            GlStateManager.disableTexture2D();
            if (distance < 48) pulse(rgb);
            if (!standing) gem(centre, size, rgb);
        }
        if (label && !standing) {
            double height = centre + size * 0.66;
            double dot = dx * look.xCoord + (dy + height) * look.yCoord + dz * look.zCoord;
            boolean focused = dot > FOCUS * Math.sqrt(horizontal * horizontal + (dy + height) * (dy + height));
            String text = Math.round(distance) < 1000 ? Math.round(distance) + " m" : String.format(Locale.ROOT, "%.1f km", distance / 1000);
            label(alwaysShowName || focused || distance < 16 ? name : null, text, height,
                    0.025 * labelScale * Math.max(1, distance / 12), rgb);
        }
        GlStateManager.popMatrix();
    }

    private static void color(int rgb, float shade, float alpha) {
        GlStateManager.color((rgb >> 16 & 255) * shade / 255, (rgb >> 8 & 255) * shade / 255,
                (rgb & 255) * shade / 255, alpha);
    }

    private void beam(int y, double distance, int rgb) {
        GlStateManager.enableTexture2D();
        mc.getTextureManager().bindTexture(BEAM);
        double radius = 0.09 * Math.max(1, distance / 64);
        double scroll = -time * 0.2;
        int height = mc.theWorld.getHeight();
        for (int layer = 0; layer < 2; layer++) {
            GlStateManager.tryBlendFuncSeparate(GL11.GL_SRC_ALPHA, layer == 0 ? GL11.GL_ONE : GL11.GL_ONE_MINUS_SRC_ALPHA,
                    GL11.GL_ONE, GL11.GL_ZERO);
            color(rgb, 1, layer == 0 ? 0.9f : 0.15f);
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int side = 0; side <= 4; side++) {
                double angle = side * Math.PI / 2 + (layer == 0 ? -time * 0.0375 : Math.PI / 4);
                double x = Math.cos(angle) * radius, z = Math.sin(angle) * radius;
                GL11.glTexCoord2d(side, scroll);
                GL11.glVertex3d(x, -y, z);
                GL11.glTexCoord2d(side, scroll + height * (layer == 0 ? 0.5 / radius : 1));
                GL11.glVertex3d(x, height - y, z);
            }
            GL11.glEnd();
            radius *= 2;
        }
    }

    private void pulse(int rgb) {
        for (int ring = 0; ring < 2; ring++) {
            double progress = (time / 50 + ring * 0.5) % 1;
            double radius = 0.3 + 1.5 * progress;
            color(rgb, 1, (float) ((1 - progress) * (1 - progress)));
            GL11.glBegin(GL11.GL_QUAD_STRIP);
            for (int i = 0; i <= 48; i++) {
                double x = Math.cos(i * Math.PI / 24), z = Math.sin(i * Math.PI / 24);
                GL11.glVertex3d(x * radius, 0.02, z * radius);
                GL11.glVertex3d(x * (radius - 0.08), 0.02, z * (radius - 0.08));
            }
            GL11.glEnd();
        }
    }

    private void gem(double centre, double size, int rgb) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, centre, 0);
        GlStateManager.rotate(time * 2.5f, 0, 1, 0);
        GlStateManager.scale(size * 0.25, size * 0.36, size * 0.25);
        GlStateManager.enableCull();
        GL11.glBegin(GL11.GL_TRIANGLES);
        for (int side = 0; side < 4; side++) {
            double angle = side * Math.PI / 2;
            double x = Math.cos(angle), z = Math.sin(angle);
            color(rgb, 1 - (side % 2) * 0.2f, 0.92f);
            GL11.glVertex3d(0, 1, 0);
            GL11.glVertex3d(-z, 0, x);
            GL11.glVertex3d(x, 0, z);
            color(rgb, 0.65f - (side % 2) * 0.2f, 0.92f);
            GL11.glVertex3d(0, -1, 0);
            GL11.glVertex3d(x, 0, z);
            GL11.glVertex3d(-z, 0, x);
        }
        GL11.glEnd();
        GlStateManager.disableCull();
        GlStateManager.popMatrix();
    }

    private void label(String name, String distance, double height, double size, int rgb) {
        GlStateManager.enableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.translate(0, height, 0);
        GlStateManager.rotate(-mc.getRenderManager().playerViewY, 0, 1, 0);
        GlStateManager.rotate(mc.getRenderManager().playerViewX, 1, 0, 0);
        GlStateManager.scale(-size, -size, size);
        FontRenderer font = mc.fontRendererObj;
        int nameHalf = name == null ? 0 : font.getStringWidth(name) / 2;
        int distanceHalf = font.getStringWidth(distance) / 2;
        int half = Math.max(nameHalf, distanceHalf);
        int top = name == null ? -font.FONT_HEIGHT : -2 * font.FONT_HEIGHT - 1;
        Gui.drawRect(-half - 2, top - 1, half + 2, 1, 0x60000000);
        GlStateManager.enableBlend();
        // A dim copy through walls, then a bright copy only where the label is unobstructed.
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) GlStateManager.enableDepth();
            int opacity = pass == 0 ? 0x6e000000 : 0xff000000;
            if (name != null) font.drawString(name, -nameHalf, top, opacity | rgb, false);
            font.drawString(distance, -distanceHalf, -font.FONT_HEIGHT, opacity | (name == null ? rgb : 0xe0e0e0), false);
        }
    }
}
