package io.github.brainage04.brainagehud.test;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import io.github.brainage04.brainagehud.config.core.ModConfig;
import io.github.brainage04.brainagehud.config.hud.basic.PositionHudConfig;
import io.github.brainage04.brainagehud.event.ModItemLogEvents;
import io.github.brainage04.brainagehud.event.ModTickEvents;
import io.github.brainage04.brainagehud.hud.PositionHud;
import io.github.brainage04.brainagehud.hud.StatusEffectHud;
import io.github.brainage04.brainagehud.hud.ToggleSprintHud;
import io.github.brainage04.brainagehud.hud.custom.ItemLogHud;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.config.core.EnumTextStyle;
import io.github.brainage04.hudrendererlib.config.core.HudRendererLibConfig;
import io.github.brainage04.hudrendererlib.config.core.ICoreSettingsContainer;
import io.github.brainage04.hudrendererlib.hud.core.HudElementEditor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.ICoreHudElement;
import io.github.brainage04.hudrendererlib.util.NumberLines;
import io.github.brainage04.minecraftmodconventions.ClientGameTestRecordingSession;
import io.github.brainage04.minecraftmodconventions.ClientGameTestServers;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;

/**
 * Draws every HUD element that lists names and values, and fails when a row does not touch both
 * edges of its element, or is one piece of text. An item in front of a row takes the place of its
 * name. A new row or element is checked without a change here. Every fault of a run is reported
 * together.
 */
@SuppressWarnings("UnstableApiUsage") // Fabric marks its client GameTest API experimental
public final class HudRowsClientGameTest implements FabricClientGameTest {
    /** Titles, the count of the rows left out, and the sprint state are one piece on purpose. */
    private static final Pattern ONE_PIECE =
            Pattern.compile(
                    "(Entities|Food|Projectiles):( N/A)?|\\+\\p{Nd}+ more"
                            + "|\\[(Standing|(Sprinting|Sneaking|Walking) \\((Toggled|Vanilla)\\))]");

    private static final List<String> POSITION_ROWS =
            List.of("X", "Y", "Z", "C", "E", "direction", "rotation", "light", "biome");

    /** NumberLines draws the space between the edges with these (its font spacing.json). */
    private static final char NARROWEST_SPACE = '\u2000';

    private static final char WIDEST_SPACE = '\u2008';

    private static final int SETTLE_TICKS = 5;
    private static final int[] GUI_SCALES = {2, 3, 4};
    private static final int[] YAWS = {0, 45, 90, 135, 180, -135, -90, -45, -1};
    private static final int[] PITCHES = {-90, -7, 0, 90};

    /** From a short name to the longest one. */
    private static final List<String> BIOMES =
            List.of("plains", "savanna", "deep_dark", "dark_forest", "old_growth_spruce_taiga");

    private static final int ITEM_SIZE = 16;
    private static final int ITEM_LOG_GAP = 4;

    /** Half of the time that a row of the item log takes to fade out. */
    private static final int FADING_TICKS = 5;

    /** Of the 765 between black and white. The sky behind the icon is bright. */
    private static final int LEAST_FADE = 60;

    /** Longer than the item log takes to see the inventory settle. */
    private static final int ITEM_LOG_TICKS = 15;

    private final List<String> faults = new ArrayList<>();
    private final Set<String> checked = new HashSet<>();
    private final Set<String> biomeRows = new HashSet<>();
    private int usualWidth;

    @Override
    public void runTest(final ClientGameTestContext context) {
        if (ClientGameTestRecordingSession.isEnabled()) {
            return;
        }
        ClientGameTestServers.withDedicatedServer(
                context,
                ClientGameTestServers.flatServerProperties(),
                "BrainageHUD rows GameTest",
                server -> {
                    ClientGameTestServers.assertClientWorldAndPlayerAvailable(context);
                    final Consumer<String> commands = server::runCommand;
                    commands.accept("gamerule spawn_mobs false");
                    for (String item :
                            List.of("arrow", "snowball", "egg", "ender_pearl", "wind_charge")) {
                        commands.accept("give @a minecraft:" + item);
                    }
                    commands.accept(
                            "item replace entity @a armor.chest with minecraft:iron_chestplate[damage=150]");
                    commands.accept(
                            "item replace entity @a armor.feet with minecraft:iron_boots[damage=9]");
                    final int[] original =
                            context.computeOnClient(
                                    client ->
                                            new int[] {
                                                client.getWindow().getWidth(),
                                                client.getWindow().getHeight(),
                                                client.options.guiScale().get()
                                            });
                    final ModConfig config = context.computeOnClient(_ -> ConfigUtils.getConfig());
                    final CoreSettings position = config.positionHudConfig.coreSettings;
                    final int x = position.x;
                    final List<CoreSettings> hidden =
                            context.computeOnClient(
                                    _ ->
                                            HudRenderer.REGISTERED_ELEMENTS.stream()
                                                    .map(HudRowsClientGameTest::settings)
                                                    .filter(settings -> !settings.enabled)
                                                    .toList());
                    // a small screen has no room for every element at once
                    resize(context, 1920, 1080, 2);
                    context.runOnClient(_ -> hidden.forEach(settings -> settings.enabled = true));
                    this.checkMovement(context);
                    context.runOnClient(
                            _ -> {
                                config.toggleSprintHudConfig.showInternalValues = true;
                                config.armourInfoHudConfig.showItemNames = true;
                            });
                    this.checkHiddenIcons(context, commands);
                    context.runOnClient(client -> this.checkRows(client, "every element"));
                    this.checkItemLog(context, commands);
                    context.runOnClient(client -> this.checkRows(client, "every element"));
                    // alone in its stack, the Position HUD is as wide as its own rows need
                    context.runOnClient(_ -> setOthersInStack(config, false));
                    try {
                        for (int scale : GUI_SCALES) {
                            resize(context, 1920, 1080, scale);
                            for (EnumElementAnchor anchor :
                                    List.of(
                                            EnumElementAnchor.TOP_LEFT,
                                            EnumElementAnchor.TOP_RIGHT)) {
                                context.runOnClient(
                                        _ -> {
                                            position.elementAnchor = anchor;
                                            position.x =
                                                    anchor == EnumElementAnchor.TOP_LEFT ? x : -x;
                                        });
                                this.checkEverything(
                                        context, commands, "scale %d %s".formatted(scale, anchor));
                            }
                        }
                    } finally {
                        context.runOnClient(
                                _ -> {
                                    position.elementAnchor = EnumElementAnchor.TOP_LEFT;
                                    position.x = x;
                                    setOthersInStack(config, true);
                                    hidden.forEach(settings -> settings.enabled = false);
                                    config.toggleSprintHudConfig.showInternalValues = false;
                                    config.armourInfoHudConfig.showItemNames = false;
                                });
                        resize(context, original[0], original[1], original[2]);
                    }
                });
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final String name = settings(element).elementName;
            if (element.listsNamesAndValues() && !this.checked.contains(name)) {
                this.faults.add("The " + name + " showed no row with a name and a value");
            }
        }
        if (this.biomeRows.size() != 3) {
            this.faults.add("The biomes only give rows with a " + this.biomeRows);
        }
        if (!this.faults.isEmpty()) {
            throw new AssertionError(
                    this.faults.size() + " row faults:\n" + String.join("\n", this.faults));
        }
    }

    /** An element with its own layout must follow the setting like the others. */
    private void checkTextStyles(final Minecraft client, final Set<String> withText) {
        final HudRendererLibConfig config =
                io.github.brainage04.hudrendererlib.util.ConfigUtils.getConfig();
        final EnumTextStyle original = config.textStyle;
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            final String name = settings(element).elementName;
            final int[] texts = new int[EnumTextStyle.values().length];
            for (EnumTextStyle style : EnumTextStyle.values()) {
                config.textStyle = style;
                final Drawing drawing = new Drawing(client);
                element.extractRenderState(drawing, client.getDeltaTracker());
                texts[style.ordinal()] = drawing.rows.size();
                if (drawing.shadows != (style == EnumTextStyle.OUTLINE ? 0 : drawing.rows.size())) {
                    this.faults.add(
                            "%s of %d texts in the %s have a shadow in the style %s"
                                    .formatted(drawing.shadows, drawing.rows.size(), name, style));
                }
            }
            if (withText.contains(name) && texts[EnumTextStyle.SHADOW.ordinal()] == 0) {
                this.faults.add("The %s draws no text to check".formatted(name));
            }
            if (texts[EnumTextStyle.OUTLINE.ordinal()]
                    != 2 * texts[EnumTextStyle.SHADOW.ordinal()]) {
                this.faults.add("The %s has no outline".formatted(name));
            }
        }
        config.textStyle = original;
    }

    private static void setOthersInStack(final ModConfig config, final boolean enabled) {
        config.performanceHudConfig.coreSettings.enabled = enabled;
        config.networkHudConfig.coreSettings.enabled = enabled;
        config.statusEffectHudConfig.coreSettings.enabled = enabled;
    }

    private void checkMovement(final ClientGameTestContext context) {
        context.runOnClient(_ -> this.checkState("standing still", "[Standing]"));
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(_ -> this.checkState("walking", "[Walking (Vanilla)]"));
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(SETTLE_TICKS);
    }

    private void checkState(final String where, final String expected) {
        final String state =
                new ToggleSprintHud()
                        .getLines()
                        .getLast()
                        .getString()
                        .replaceAll("[\u2000-\u2008]", "");
        if (!state.equals(expected)) {
            this.faults.add(
                    "%s: the Toggle Sprint HUD says %s, not %s".formatted(where, state, expected));
        }
    }

    /** A server can hide the icon of an effect. The game's inventory shows it anyway. */
    private void checkHiddenIcons(
            final ClientGameTestContext context, final Consumer<String> commands) {
        commands.accept("effect give @a minecraft:strength infinite 1 true");
        commands.accept("effect give @a minecraft:resistance infinite 3");
        context.waitTicks(SETTLE_TICKS);
        context.runOnClient(
                client -> {
                    if (client.player.getEffect(MobEffects.STRENGTH).showIcon()) {
                        this.faults.add("The server did not hide the icon of Strength");
                    }
                    for (var element : HudRenderer.REGISTERED_ELEMENTS) {
                        if (element instanceof StatusEffectHud) {
                            final Drawing drawing = new Drawing(client);
                            element.extractRenderState(drawing, client.getDeltaTracker());
                            if (!drawing.sprites.equals(
                                    Set.of(
                                            Hud.getMobEffectSprite(MobEffects.STRENGTH),
                                            Hud.getMobEffectSprite(MobEffects.RESISTANCE)))) {
                                this.faults.add(
                                        "The Status Effect HUD draws the icons "
                                                + drawing.sprites
                                                + " for Strength and Resistance");
                            }
                        }
                    }
                });
        context.takeScreenshot("status-effect-icon-hidden-by-server");
        context.runOnClient(
                client ->
                        this.checkTextStyles(
                                client,
                                Set.of("Status Effect HUD", "Armour Info HUD", "Keystrokes HUD")));
        commands.accept("effect clear @a");
        context.waitTicks(SETTLE_TICKS);
    }

    /** Each icon stands beside its text, however short, and fades with it. */
    private void checkItemLog(
            final ClientGameTestContext context, final Consumer<String> commands) {
        commands.accept("clear @a");
        context.waitTicks(ITEM_LOG_TICKS);
        context.runOnClient(_ -> ModItemLogEvents.log().reset());
        // the log first has to see the inventory without the items
        context.waitTicks(ITEM_LOG_TICKS);
        commands.accept("give @a minecraft:coal_block");
        commands.accept("give @a minecraft:enchanted_golden_apple");
        context.waitTicks(ITEM_LOG_TICKS);
        context.runOnClient(this::checkItemLogRows);
        context.runOnClient(client -> this.checkTextStyles(client, Set.of("Item Log HUD")));
        final int full = this.darkest(context, "item-log-full");
        context.waitFor(
                _ ->
                        ModItemLogEvents.log().size() > 0
                                && ModItemLogEvents.log().row(0).expiresAtTick()
                                                - ModTickEvents.getTicks()
                                        <= FADING_TICKS);
        final int fading = this.darkest(context, "item-log-fading");
        System.out.printf("[STDOUT]: item log icon: full %d, fading %d%n", full, fading);
        if (fading < full + LEAST_FADE) {
            this.faults.add(
                    "The item log icon does not fade: its darkest pixel is %d, then %d"
                            .formatted(full, fading));
        }
    }

    private void checkItemLogRows(final Minecraft client) {
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            if (!(element instanceof ItemLogHud)) {
                continue;
            }
            final Drawing drawing = new Drawing(client);
            element.extractRenderState(drawing, client.getDeltaTracker());
            if (drawing.rows.size() != 2 || drawing.itemColumns.size() != 2) {
                this.faults.add("The item log does not show its two rows: " + drawing.rows);
                return;
            }
            for (int i = 0; i < 2; i++) {
                final Row row = drawing.rows.get(i);
                final int gap = row.wordsX - drawing.itemColumns.get(i) - ITEM_SIZE;
                if (gap != ITEM_LOG_GAP) {
                    this.faults.add(
                            "\"%s\" is %d pixels away from its icon in the item log"
                                    .formatted(row.words(), gap));
                }
            }
        }
    }

    /** The brightness of the darkest pixel of the item log, where the block of coal is. */
    private int darkest(final ClientGameTestContext context, final String name) {
        final ElementCorners corners =
                context.computeOnClient(
                        _ ->
                                HudElementEditor.CORE_SETTINGS_ELEMENTS.get(
                                                ConfigUtils.getConfig()
                                                        .itemLogHudConfig
                                                        .coreSettings
                                                        .elementId)
                                        .corners);
        final int scale = context.computeOnClient(client -> client.getWindow().getGuiScale());
        final BufferedImage image;
        try {
            image = ImageIO.read(context.takeScreenshot(name).toFile());
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        int darkest = Integer.MAX_VALUE;
        for (int y = corners.top * scale; y < corners.bottom * scale; y++) {
            for (int x = corners.left * scale; x < corners.right * scale; x++) {
                final int colour = image.getRGB(x, y);
                darkest =
                        Math.min(
                                darkest,
                                (colour >> 16 & 0xFF) + (colour >> 8 & 0xFF) + (colour & 0xFF));
            }
        }
        return darkest;
    }

    private static CoreSettings settings(
            final ICoreHudElement<? extends ICoreSettingsContainer> element) {
        return element.getElementConfig().getCoreSettings();
    }

    private static void resize(
            final ClientGameTestContext context,
            final int width,
            final int height,
            final int scale) {
        context.getInput().resizeWindow(width, height);
        context.runOnClient(
                client -> {
                    // film-setting: every GUI size is checked, outside recordings
                    client.options.guiScale().set(scale);
                    client.resizeGui();
                });
        context.waitTicks(SETTLE_TICKS);
    }

    private void checkEverything(
            final ClientGameTestContext context,
            final Consumer<String> commands,
            final String where) {
        for (String biome : BIOMES) {
            commands.accept("fillbiome 0 -64 0 15 -50 15 minecraft:" + biome);
            commands.accept("tp @a 8.5 -60 8.5 0 0");
            commands.accept("give @a minecraft:bread");
            context.waitTicks(ITEM_LOG_TICKS);
            context.runOnClient(client -> this.checkTurning(client, where + " in " + biome));
            context.takeScreenshot(
                    "hud-rows-" + (where + " " + biome).replace(' ', '-').toLowerCase());
        }
    }

    /** Every direction and pitch, in one width. */
    private void checkTurning(final Minecraft client, final String where) {
        final Set<Integer> widths = new HashSet<>();
        this.usualWidth = usualWidth();
        for (int yaw : YAWS) {
            for (int pitch : PITCHES) {
                client.player.setYRot(yaw);
                client.player.setXRot(pitch);
                this.checkRows(client, where + " at yaw " + yaw + " and pitch " + pitch);
                widths.add(width(new PositionHud().getLines()));
            }
        }
        client.player.setYRot(0);
        client.player.setXRot(0);
        if (widths.size() > 1) {
            this.faults.add(where + ": the Position HUD is " + widths + " wide while turning");
        }
    }

    private void checkRows(final Minecraft client, final String where) {
        for (var element : HudRenderer.REGISTERED_ELEMENTS) {
            if (!element.listsNamesAndValues()) {
                continue;
            }
            final Drawing drawing = new Drawing(client);
            element.extractRenderState(drawing, client.getDeltaTracker());
            if (drawing.rows.isEmpty()) {
                continue;
            }
            final String name = element.getElementConfig().getCoreSettings().elementName;
            final int left = drawing.rows.stream().mapToInt(Row::x).min().orElseThrow();
            final int right = drawing.rows.stream().mapToInt(Row::right).max().orElseThrow();
            boolean hasPair = false;
            for (Row row : drawing.rows) {
                if (!ONE_PIECE.matcher(row.words()).matches()) {
                    hasPair = true;
                    this.checkRow(
                            where + ": " + name,
                            row,
                            left,
                            right,
                            drawing.itemRows.stream()
                                    .anyMatch(y -> y <= row.y && row.y < y + ITEM_SIZE),
                            element.getElementConfig() instanceof PositionHudConfig
                                    && row == drawing.rows.getLast());
                }
            }
            if (hasPair) {
                this.checked.add(name);
            }
            if (element.getElementConfig() instanceof PositionHudConfig) {
                if (drawing.rows.size() == POSITION_ROWS.size()
                        && where.startsWith("every element")) {
                    continue;
                }
                if (drawing.rows.size() == POSITION_ROWS.size()) {
                    this.checkBiome(client, where, drawing.rows, right - left);
                } else {
                    this.faults.add(
                            "%s: the Position HUD has %d rows instead of %s"
                                    .formatted(where, drawing.rows.size(), POSITION_ROWS));
                }
            }
        }
    }

    /**
     * "Biome:" shows while the name fits beside it. Otherwise the name stands alone, and widens the
     * element by what is missing.
     */
    private void checkBiome(
            final Minecraft client, final String where, final List<Row> rows, final int width) {
        final Font font = client.font;
        final String name =
                client.level
                        .getBiome(client.player.blockPosition())
                        .unwrapKey()
                        .map(key -> key.identifier().toLanguageKey("biome"))
                        .map(key -> Component.translatable(key).getString())
                        .orElseThrow();
        final int gap = font.width(" ") * NumberLines.EDGE_GAP_SPACES;
        final boolean fits = font.width("Biome:" + name) + gap <= this.usualWidth;
        final String expected = fits ? "Biome: " + name : name;
        final int expectedWidth = Math.max(this.usualWidth, font.width(name));
        if (!rows.getLast().words().equals(expected) || width != expectedWidth) {
            this.faults.add(
                    "%s: \"%s\" in %d pixels instead of \"%s\" in %d"
                            .formatted(
                                    where, rows.getLast().words(), width, expected, expectedWidth));
        }
        this.biomeRows.add(fits ? "label" : width == this.usualWidth ? "name" : "wide name");
    }

    /** The width of the Position HUD without its biome row. */
    private static int usualWidth() {
        final PositionHudConfig config = ConfigUtils.getConfig().positionHudConfig;
        config.showBiome = false;
        try {
            return width(new PositionHud().getLines());
        } finally {
            config.showBiome = true;
        }
    }

    private void checkRow(
            final String where,
            final Row row,
            final int left,
            final int right,
            final boolean hasItem,
            final boolean isName) {
        final String text = row.text;
        final String fault;
        if (row.x != left || isSpacing(text.charAt(0)) && !hasItem && !isName) {
            fault = "starts away from the left edge";
        } else if (row.right() != right || isSpacing(text.charAt(text.length() - 1))) {
            fault = "ends away from the right edge";
        } else if (text.equals(row.words()) && !hasItem && !isName) {
            fault = "is one piece";
        } else {
            return;
        }
        this.faults.add("%s: \"%s\" %s".formatted(where, row.words(), fault));
    }

    private record Row(String text, int x, int wordsX, int y, int width) {
        int right() {
            return this.x + this.width;
        }

        String words() {
            return this.text.replaceAll("[\u2000-\u2008]", "");
        }
    }

    /** Keeps the rows that an element draws, and where it draws items. */
    private static final class Drawing extends GuiGraphicsExtractor {
        private final List<Row> rows = new ArrayList<>();
        private final Set<Identifier> sprites = new HashSet<>();
        private final List<Integer> itemRows = new ArrayList<>();
        private final List<Integer> itemColumns = new ArrayList<>();
        private int shadows;

        Drawing(final Minecraft client) {
            super(client, new GuiRenderState(), 0, 0);
        }

        @Override
        public void text(
                final Font font,
                final FormattedCharSequence row,
                final int x,
                final int y,
                final int color,
                final boolean dropShadow) {
            final StringBuilder text = new StringBuilder();
            final int[] wordsX = {x};
            final boolean[] begun = {false};
            row.accept(
                    (_, style, character) -> {
                        text.appendCodePoint(character);
                        begun[0] |= !isSpacing((char) character);
                        if (!begun[0]) {
                            wordsX[0] +=
                                    font.width(FormattedCharSequence.codepoint(character, style));
                        }
                        return true;
                    });
            if (!text.isEmpty()) {
                this.shadows += dropShadow ? 1 : 0;
                this.rows.add(new Row(text.toString(), x, wordsX[0], y, font.width(row)));
            }
        }

        @Override
        public void blitSprite(
                final RenderPipeline pipeline,
                final Identifier sprite,
                final int x,
                final int y,
                final int width,
                final int height) {
            this.sprites.add(sprite);
        }

        @Override
        public void item(final ItemStack stack, final int x, final int y) {
            this.itemRows.add(y);
            this.itemColumns.add(x);
        }
    }

    private static boolean isSpacing(final char character) {
        return character >= NARROWEST_SPACE && character <= WIDEST_SPACE;
    }

    private static int width(final List<Component> rows) {
        final Font font = Minecraft.getInstance().font;
        return rows.stream().mapToInt(font::width).max().orElse(0);
    }
}
