package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.util.ConfigUtils.getConfig;

import io.github.brainage04.brainagehud.config.hud.custom.enchant_info.EnchantInfoHudConfig;
import io.github.brainage04.brainagehud.util.EnchantmentUtils;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.HudRendererLib;
import io.github.brainage04.hudrendererlib.config.core.CoreSettings;
import io.github.brainage04.hudrendererlib.config.core.ElementCorners;
import io.github.brainage04.hudrendererlib.config.core.EnumElementAnchor;
import io.github.brainage04.hudrendererlib.hud.core.HudRenderer;
import io.github.brainage04.hudrendererlib.hud.core.IBasicCoreHudElement;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jetbrains.annotations.Nullable;

/**
 * Displays the enchantments on the held item, followed by the enchantments that could still be
 * added to it. Enchantments that cannot coexist are collapsed onto a single "choose one" line, and
 * blacklisted enchantments are never shown as missing. Compact mode puts the enchantments on one
 * line and the missing enchantments on another, without maximum levels, so that a panel that was
 * one line per enchantment becomes at most three lines tall. Every line is wrapped to the room the
 * panel has before it would touch another HUD element in the same band of the screen. A long list
 * of missing enchantments ends with how many are left out.
 */
public class EnchantInfoHud implements IBasicCoreHudElement<EnchantInfoHudConfig> {
    private static final TextList NO_LINES = new TextList();
    private static final String GROUP_SEPARATOR = ", ";
    private static final String NAME_SEPARATOR = " / ";
    private static final String WRAPPED_NAME_SEPARATOR = " /";

    static final int MAX_MISSING_LINES = 6;

    /** A long name from an anvil gets this short when the element has no place otherwise. */
    private static final int SHORT_NAME_LINES = 2;

    private static final int HASH_FACTOR = 31;

    /** The item's name and two lines, which the element keeps free for itself. */
    private static final int LEAST_LINES = 3;

    private static final int CONFIG_FLAG_SHOW_ITEM_NAME = 1;
    private static final int CONFIG_FLAG_SHOW_ENCHANTMENTS = 2;
    private static final int CONFIG_FLAG_SHOW_MAX_LEVELS = 4;
    private static final int CONFIG_FLAG_SHOW_MISSING_ENCHANTMENTS = 8;
    private static final int CONFIG_FLAG_SHOW_MISSING_HEADER = 16;
    private static final int CONFIG_FLAG_COMPACT_MODE = 32;

    // the lines only change with their inputs, so they are rebuilt only when an input changes
    // rather than walking the enchantment registry every frame
    private TextList cachedLines;
    private HolderLookup.RegistryLookup<Enchantment> cachedRegistry;
    private ItemStack cachedStack = ItemStack.EMPTY;
    private int cachedConfigFlags;
    private List<String> cachedBlacklist = List.of();
    private final List<ElementCorners> neighbours = new ArrayList<>();
    private int cachedLineCount = 1;
    private int cachedFirstWidth;
    private int cachedLineWidth;
    private boolean cachedWithheld;

    /** The lines with the whole item name, while there is only room for a short one, or 0. */
    private int cachedLongLineCount;

    /** From the room for each number of lines up to that. */
    private int cachedLongRooms;

    @Override
    public TextList getLines() {
        final Minecraft minecraft = Minecraft.getInstance();
        final LocalPlayer player = minecraft.player;
        final ClientLevel level = minecraft.level;

        if (player == null || level == null) {
            return NO_LINES;
        }

        final HolderLookup.RegistryLookup<Enchantment> registry =
                level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        final ItemStack stack = player.getMainHandItem();
        if (!stack.isEnchantable() && !stack.isEnchanted()) {
            return NO_LINES;
        }
        final EnchantInfoHudConfig config = this.getElementConfig();
        final int configFlags = configFlags(config);
        final List<String> blacklist = getConfig().enchantInfoConfig.blacklistedEnchantmentIds;

        final CoreSettings coreSettings = config.coreSettings;
        final Font font = minecraft.font;
        final int configuredMaxWidth = HudRendererLib.getMaxWidth(coreSettings);
        final ElementCorners place = HudSpace.corners(coreSettings);
        HudSpace.collectNeighbours(coreSettings, this.neighbours);
        HudSpace.addCrosshair(this.neighbours);
        final int firstRoom = this.panelRoom(coreSettings, place, 1);
        final int settledRoom =
                this.cachedLineCount <= 1
                        ? firstRoom
                        : this.panelRoom(coreSettings, place, this.cachedLineCount);

        if (this.needsRebuild(
                        registry,
                        stack,
                        configFlags,
                        blacklist,
                        firstRoom,
                        settledRoom,
                        configuredMaxWidth)
                || this.hasOtherLongRooms(coreSettings, place)) {
            return this.rebuild(
                    registry,
                    stack,
                    config,
                    configFlags,
                    blacklist,
                    configuredMaxWidth,
                    firstRoom,
                    lineCount -> this.panelRoom(coreSettings, place, lineCount),
                    font::width);
        }

        return isWithheld(settledRoom) ? NO_LINES : this.cachedLines;
    }

    TextList getLines(
            final HolderLookup.RegistryLookup<Enchantment> registry,
            final ItemStack stack,
            final EnchantInfoHudConfig config,
            final List<String> blacklist,
            final int configuredMaxWidth,
            final IntUnaryOperator neighbourRoomForLines,
            final ToIntFunction<Component> measure) {
        final int configFlags = configFlags(config);

        final int firstRoom = neighbourRoomForLines.applyAsInt(1);
        final int settledRoom =
                this.cachedLineCount <= 1
                        ? firstRoom
                        : neighbourRoomForLines.applyAsInt(this.cachedLineCount);

        if (this.needsRebuild(
                        registry,
                        stack,
                        configFlags,
                        blacklist,
                        firstRoom,
                        settledRoom,
                        configuredMaxWidth)
                || longRooms(this.cachedLongLineCount, neighbourRoomForLines)
                        != this.cachedLongRooms) {
            return this.rebuild(
                    registry,
                    stack,
                    config,
                    configFlags,
                    blacklist,
                    configuredMaxWidth,
                    firstRoom,
                    neighbourRoomForLines,
                    measure);
        }

        return isWithheld(settledRoom) ? NO_LINES : this.cachedLines;
    }

    private boolean needsRebuild(
            final HolderLookup.RegistryLookup<Enchantment> registry,
            final ItemStack stack,
            final int configFlags,
            final List<String> blacklist,
            final int firstRoom,
            final int settledRoom,
            final int configuredMaxWidth) {
        if (this.cachedLines == null
                || registry != this.cachedRegistry
                || configFlags != this.cachedConfigFlags
                || !ItemStack.matches(stack, this.cachedStack)
                || !blacklist.equals(this.cachedBlacklist)) {
            return true;
        }

        final int firstWidth = HudSpace.clampToConfiguredMax(firstRoom, configuredMaxWidth);
        final int settledWidth = HudSpace.clampToConfiguredMax(settledRoom, configuredMaxWidth);

        return firstWidth != this.cachedFirstWidth
                || settledWidth != this.cachedLineWidth
                || (this.cachedWithheld && !isWithheld(settledRoom));
    }

    private TextList rebuild(
            final HolderLookup.RegistryLookup<Enchantment> registry,
            final ItemStack stack,
            final EnchantInfoHudConfig config,
            final int configFlags,
            final List<String> blacklist,
            final int configuredMaxWidth,
            final int firstRoom,
            final IntUnaryOperator neighbourRoomForLines,
            final ToIntFunction<Component> measure) {
        final int firstWidth = HudSpace.clampToConfiguredMax(firstRoom, configuredMaxWidth);

        if (isWithheld(firstRoom)) {
            this.cachedLongLineCount = 0;
            this.cachedLongRooms = 0;
            this.cachedLines = NO_LINES;
            this.cachedLineCount = 1;
            this.cachedFirstWidth = firstWidth;
            this.cachedLineWidth = firstWidth;
            this.cachedWithheld = true;
            this.storeCacheKeys(registry, stack, configFlags, blacklist);
            return NO_LINES;
        }

        TextList fittedLines;
        int lineCount;
        int settledRoom;
        int nameLines = Integer.MAX_VALUE;
        int longLineCount = 0;
        while (true) {
            final int mostNameLines = nameLines;
            fittedLines =
                    HudSpace.fit(
                            firstWidth,
                            width ->
                                    getLines(
                                            registry,
                                            stack,
                                            config,
                                            blacklist,
                                            width,
                                            mostNameLines,
                                            measure),
                            count -> {
                                final int room =
                                        count <= 1
                                                ? firstRoom
                                                : neighbourRoomForLines.applyAsInt(count);
                                if (isWithheld(room)) {
                                    return HudSpace.STOP_FIT;
                                }
                                return HudSpace.clampToConfiguredMax(room, configuredMaxWidth);
                            },
                            TextList::size);
            lineCount = Math.max(1, fittedLines.size());
            settledRoom = lineCount <= 1 ? firstRoom : neighbourRoomForLines.applyAsInt(lineCount);
            if (!isWithheld(settledRoom) || nameLines == SHORT_NAME_LINES) {
                break;
            }
            nameLines = SHORT_NAME_LINES;
            longLineCount = lineCount;
        }
        final boolean withheld = isWithheld(settledRoom);

        this.cachedLongLineCount = longLineCount;
        this.cachedLongRooms = longRooms(longLineCount, neighbourRoomForLines);
        this.cachedLines = withheld ? NO_LINES : fittedLines;
        this.cachedLineCount = lineCount;
        this.cachedFirstWidth = firstWidth;
        this.cachedLineWidth = HudSpace.clampToConfiguredMax(settledRoom, configuredMaxWidth);
        this.cachedWithheld = withheld;
        this.storeCacheKeys(registry, stack, configFlags, blacklist);

        return this.cachedLines;
    }

    private static int longRooms(final int lineCount, final IntUnaryOperator roomForLines) {
        int rooms = 0;
        for (int lines = 1; lines <= lineCount; lines++) {
            rooms = addRoom(rooms, roomForLines.applyAsInt(lines));
        }
        return rooms;
    }

    /** Compares the rooms in every frame, without a lambda for {@link #longRooms}. */
    private boolean hasOtherLongRooms(
            final CoreSettings coreSettings, final @Nullable ElementCorners place) {
        int rooms = 0;
        for (int lines = 1; lines <= this.cachedLongLineCount; lines++) {
            rooms = addRoom(rooms, this.panelRoom(coreSettings, place, lines));
        }
        return rooms != this.cachedLongRooms;
    }

    private static int addRoom(final int rooms, final int room) {
        return rooms * HASH_FACTOR + room;
    }

    private void storeCacheKeys(
            final HolderLookup.RegistryLookup<Enchantment> registry,
            final ItemStack stack,
            final int configFlags,
            final List<String> blacklist) {
        this.cachedRegistry = registry;
        this.cachedStack = stack.copy();
        this.cachedConfigFlags = configFlags;
        this.cachedBlacklist = List.copyOf(blacklist);
    }

    /** The lines wrap to the room, so they are left out when neighbours leave too little. */
    static boolean isWithheld(final int neighbourRoom) {
        return neighbourRoom < HudSpace.MIN_TEXT_WIDTH;
    }

    /** The width between the neighbours for text that starts where the element is now. */
    private int panelRoom(
            final CoreSettings coreSettings,
            final @Nullable ElementCorners place,
            final int lineCount) {
        if (place == null || place.right <= place.left) {
            return HudSpace.MIN_TEXT_WIDTH;
        }
        if (HudSpace.isStacked(coreSettings)) {
            return place.right - place.left - HudRenderer.textPadding(coreSettings);
        }
        final int screenWidth = HudRenderer.getScaledWidth();
        final int padding = HudRendererLib.getPadding(coreSettings);
        final int height = HudSpace.boxHeight(coreSettings, lineCount);
        final EnumElementAnchor anchor = coreSettings.drawnAnchor();
        final int x =
                anchor.isRight()
                        ? place.right - screenWidth
                        : anchor.isLeft()
                                ? place.left
                                : (place.left + place.right - screenWidth) / 2;
        final int top =
                anchor.isBottom()
                        ? place.bottom - height
                        : anchor.isTop() ? place.top : (place.top + place.bottom - height) / 2;
        return HudSpace.availableWidth(
                anchor, x, padding, screenWidth, top, top + height, this.neighbours);
    }

    private static int configFlags(final EnchantInfoHudConfig config) {
        return (config.showItemName ? CONFIG_FLAG_SHOW_ITEM_NAME : 0)
                | (config.showEnchantments ? CONFIG_FLAG_SHOW_ENCHANTMENTS : 0)
                | (config.showMaxLevels ? CONFIG_FLAG_SHOW_MAX_LEVELS : 0)
                | (config.showMissingEnchantments ? CONFIG_FLAG_SHOW_MISSING_ENCHANTMENTS : 0)
                | (config.showMissingHeader ? CONFIG_FLAG_SHOW_MISSING_HEADER : 0)
                | (config.compactMode ? CONFIG_FLAG_COMPACT_MODE : 0);
    }

    public static TextList getLines(
            final HolderLookup.RegistryLookup<Enchantment> enchantmentRegistry,
            final ItemStack itemStack,
            final EnchantInfoHudConfig config,
            final Collection<String> blacklistedEnchantmentIds,
            final int maxLineWidth,
            final ToIntFunction<Component> measure) {
        return getLines(
                enchantmentRegistry,
                itemStack,
                config,
                blacklistedEnchantmentIds,
                maxLineWidth,
                Integer.MAX_VALUE,
                measure);
    }

    private static TextList getLines(
            final HolderLookup.RegistryLookup<Enchantment> enchantmentRegistry,
            final ItemStack itemStack,
            final EnchantInfoHudConfig config,
            final Collection<String> blacklistedEnchantmentIds,
            final int maxLineWidth,
            final int maxNameLines,
            final ToIntFunction<Component> measure) {
        final TextList lines = new TextList();

        if (!itemStack.isEnchantable() && !itemStack.isEnchanted()) {
            return lines;
        }

        final ItemEnchantments enchantments = itemStack.getEnchantments();

        if (config.showItemName) {
            final Component header = itemStack.getHoverName().copy().withStyle(ChatFormatting.BOLD);
            addItemName(lines, header, maxLineWidth, maxNameLines, measure);
        }

        if (config.showEnchantments) {
            final List<Component> presentEnchantments = new ArrayList<>();

            // registry order keeps the line order stable instead of following the enchantment
            // component's hash order
            enchantmentRegistry
                    .listElements()
                    .forEach(
                            enchantmentHolder -> {
                                final int level = enchantments.getLevel(enchantmentHolder);

                                if (level <= 0) {
                                    return;
                                }

                                presentEnchantments.add(
                                        formatPresentEnchantment(enchantmentHolder, level, config));
                            });

            if (config.compactMode) {
                if (!presentEnchantments.isEmpty()) {
                    final List<List<Component>> groups = new ArrayList<>();

                    for (Component enchantment : presentEnchantments) {
                        groups.add(List.of(enchantment));
                    }

                    addCompactLine(lines, Component.empty(), groups, maxLineWidth, measure);
                }
            } else {
                for (Component enchantment : presentEnchantments) {
                    addWrapped(lines, enchantment, maxLineWidth, measure);
                }
            }
        }

        if (config.showMissingEnchantments) {
            final List<Holder.Reference<Enchantment>> missingEnchantments =
                    EnchantmentUtils.getMissingEnchantments(
                            enchantmentRegistry,
                            itemStack,
                            enchantments,
                            blacklistedEnchantmentIds);

            final List<List<Holder.Reference<Enchantment>>> conflictGroups =
                    EnchantmentUtils.groupConflictingEnchantments(missingEnchantments);

            if (missingEnchantments.isEmpty()) {
                return lines;
            }

            final List<List<Component>> groups = new ArrayList<>();
            for (List<Holder.Reference<Enchantment>> conflictGroup : conflictGroups) {
                final List<Component> names = new ArrayList<>();
                for (Holder.Reference<Enchantment> enchantment : conflictGroup) {
                    names.add(
                            config.compactMode
                                    ? formatCompactEnchantmentName(enchantment)
                                    : Enchantment.getFullname(
                                            enchantment, enchantment.value().getMaxLevel()));
                }
                groups.add(names);
            }

            final Component prefix =
                    config.showMissingHeader
                            ? Component.literal(config.compactMode ? "Missing: " : "Missing:")
                                    .withStyle(ChatFormatting.BOLD)
                            : Component.empty();
            if (config.compactMode) {
                addMissing(
                        lines,
                        groups,
                        shown -> {
                            final TextList wrapped = new TextList();
                            addCompactLine(wrapped, prefix, shown, maxLineWidth, measure);
                            return wrapped;
                        },
                        maxLineWidth,
                        measure);
                return lines;
            }

            if (config.showMissingHeader) {
                addWrapped(lines, prefix, maxLineWidth, measure);
            }
            addMissing(
                    lines,
                    groups,
                    shown -> {
                        final TextList wrapped = new TextList();
                        for (List<Component> group : shown) {
                            addCompactLine(
                                    wrapped,
                                    Component.empty(),
                                    List.of(group),
                                    maxLineWidth,
                                    measure);
                        }
                        return wrapped;
                    },
                    maxLineWidth,
                    measure);
        }

        return lines;
    }

    private static Component formatPresentEnchantment(
            final Holder<Enchantment> enchantmentHolder,
            final int level,
            final EnchantInfoHudConfig config) {
        final MutableComponent text = Enchantment.getFullname(enchantmentHolder, level).copy();
        final int maxLevel = enchantmentHolder.value().getMaxLevel();

        // an enchantment shown without a maximum level is already at that maximum; compact mode
        // never shows it, so that every enchantment fits on one line
        if (config.showMaxLevels && !config.compactMode && level < maxLevel) {
            text.append(" (max %d)".formatted(maxLevel));
        }

        return text;
    }

    private static void addWrapped(
            final TextList lines,
            final Component text,
            final int maxLineWidth,
            final ToIntFunction<Component> measure) {
        addCompactLine(lines, Component.empty(), List.of(List.of(text)), maxLineWidth, measure);
    }

    private static void addItemName(
            final TextList lines,
            final Component name,
            final int maxLineWidth,
            final int maxNameLines,
            final ToIntFunction<Component> measure) {
        final TextList wrapped = new TextList();
        addWrapped(wrapped, name, maxLineWidth, measure);
        if (wrapped.size() <= maxNameLines) {
            lines.addAll(wrapped);
            return;
        }
        lines.addAll(wrapped.subList(0, maxNameLines - 1));
        String last = wrapped.get(maxNameLines - 1).getString();
        Component shortened;
        do {
            shortened = Component.literal(last + HudSpace.ELLIPSIS).withStyle(name.getStyle());
            last = last.substring(0, Math.max(0, last.length() - 1));
        } while (!last.isEmpty() && measure.applyAsInt(shortened) > maxLineWidth);
        lines.add(shortened);
    }

    /**
     * Adds the compact form of one section: its groups joined with {@code ", "} on one line, each
     * group's names joined with {@code " / "}. A line is wrapped between groups once the next group
     * would make it wider than {@code maxLineWidth}, so conflict groups stay together. A group
     * wider than a line of its own is wrapped between its names, each line but the last ending in
     * {@code " /"}, and a name wider than a line is wrapped between its words.
     */
    private static void addCompactLine(
            final TextList lines,
            final Component prefix,
            final List<List<Component>> groups,
            final int maxLineWidth,
            final ToIntFunction<Component> measure) {
        final CompactLineBuilder builder =
                new CompactLineBuilder(lines, prefix, maxLineWidth, measure);

        for (List<Component> group : groups) {
            builder.addGroup(group);
        }

        builder.finish();
    }

    /** Adds the groups as {@code layout} puts them on lines, or the first ones and a count. */
    private static void addMissing(
            final TextList lines,
            final List<List<Component>> groups,
            final Function<List<List<Component>>, TextList> layout,
            final int maxLineWidth,
            final ToIntFunction<Component> measure) {
        TextList fitting = layout.apply(groups);
        if (fitting.size() <= MAX_MISSING_LINES) {
            lines.addAll(fitting);
            return;
        }

        final int total = groups.stream().mapToInt(List::size).sum();
        final int nameLines = MAX_MISSING_LINES - countLines(total, maxLineWidth, measure).size();
        fitting = new TextList();
        final List<List<Component>> shown = new ArrayList<>();
        int leftOut = 0;
        for (List<Component> group : groups) {
            final List<Component> names = new ArrayList<>();
            shown.add(names);
            for (Component name : group) {
                if (leftOut == 0) {
                    names.add(name);
                    final TextList longer = layout.apply(shown);
                    if (longer.size() <= nameLines) {
                        fitting = longer;
                        continue;
                    }
                }
                leftOut++;
            }
        }
        lines.addAll(fitting);
        lines.addAll(countLines(leftOut, maxLineWidth, measure));
    }

    private static TextList countLines(
            final int count, final int maxLineWidth, final ToIntFunction<Component> measure) {
        final TextList lines = new TextList();
        final Component text = HudSpace.leftOut(count).copy().withStyle(ChatFormatting.GRAY);
        addWrapped(lines, text, maxLineWidth, measure);
        return lines;
    }

    private static final class CompactLineBuilder {
        private final TextList lines;
        private final int maxWidth;
        private final ToIntFunction<Component> measure;
        private final int groupSeparatorWidth;
        private final int nameSeparatorWidth;
        private final int wrappedSeparatorWidth;
        private MutableComponent line;
        private int width;
        private boolean hasGroup;

        private CompactLineBuilder(
                final TextList lines,
                final Component prefix,
                final int maxWidth,
                final ToIntFunction<Component> measure) {
            this.lines = lines;
            this.maxWidth = maxWidth;
            this.measure = measure;
            this.groupSeparatorWidth = measure.applyAsInt(Component.literal(GROUP_SEPARATOR));
            this.nameSeparatorWidth = measure.applyAsInt(Component.literal(NAME_SEPARATOR));
            this.wrappedSeparatorWidth =
                    measure.applyAsInt(Component.literal(WRAPPED_NAME_SEPARATOR));
            this.line = Component.empty().append(prefix);
            this.width = measure.applyAsInt(prefix);
        }

        private void addGroup(final List<Component> group) {
            final int groupWidth = groupWidth(group, this.measure, this.nameSeparatorWidth);

            if (this.hasGroup) {
                if (this.width + this.groupSeparatorWidth + groupWidth <= this.maxWidth) {
                    this.line.append(GROUP_SEPARATOR);
                    this.width += this.groupSeparatorWidth;
                    this.append(join(NAME_SEPARATOR, group), groupWidth);
                    return;
                }
                this.newLine();
            }

            final boolean fitsOnFreshLine = groupWidth <= this.maxWidth;
            if (this.width > 0 && this.width + groupWidth > this.maxWidth && fitsOnFreshLine) {
                this.newLine();
            }

            if (this.width + groupWidth <= this.maxWidth) {
                this.append(join(NAME_SEPARATOR, group), groupWidth);
            } else {
                this.addNames(group);
            }

            this.hasGroup = true;
        }

        private void addNames(final List<Component> group) {
            boolean lineHasName = false;

            for (int i = 0; i < group.size(); i++) {
                final Component name = group.get(i);
                final int nameWidth = this.measure.applyAsInt(name);
                final int reserved = i == group.size() - 1 ? 0 : this.wrappedSeparatorWidth;

                if (lineHasName) {
                    if (this.width + this.nameSeparatorWidth + nameWidth + reserved
                            > this.maxWidth) {
                        this.line.append(WRAPPED_NAME_SEPARATOR);
                        this.newLine();
                    } else {
                        this.line.append(NAME_SEPARATOR);
                        this.width += this.nameSeparatorWidth;
                    }
                }

                if (this.width > 0 && this.width + nameWidth + reserved > this.maxWidth) {
                    this.newLine();
                }

                if (nameWidth + reserved <= this.maxWidth) {
                    this.append(name, nameWidth);
                } else {
                    this.addWords(name, reserved);
                }
                lineHasName = true;
            }
        }

        private void addWords(final Component name, final int reserved) {
            final Style style = name.getStyle();
            final int limit = Math.max(1, this.maxWidth - reserved);
            String current = "";

            for (String word : name.getString().split(" ")) {
                String rest = word;

                while (!this.fits(rest, style, limit) && rest.length() > 1) {
                    if (!current.isEmpty()) {
                        this.emit(current, style);
                        current = "";
                    }

                    int end = 1;
                    while (end < rest.length()
                            && this.fits(rest.substring(0, end + 1), style, limit)) {
                        end++;
                    }
                    this.emit(rest.substring(0, end), style);
                    rest = rest.substring(end);
                }

                final String candidate = current.isEmpty() ? rest : current + " " + rest;

                if (!current.isEmpty() && !this.fits(candidate, style, limit)) {
                    this.emit(current, style);
                    current = rest;
                } else {
                    current = candidate;
                }
            }

            final Component last = Component.literal(current).withStyle(style);
            this.append(last, this.measure.applyAsInt(last));
        }

        private boolean fits(final String text, final Style style, final int limit) {
            return this.measure.applyAsInt(Component.literal(text).withStyle(style)) <= limit;
        }

        private void emit(final String text, final Style style) {
            final Component piece = Component.literal(text).withStyle(style);
            this.append(piece, this.measure.applyAsInt(piece));
            this.newLine();
        }

        private void append(final Component part, final int partWidth) {
            this.line.append(part);
            this.width += partWidth;
        }

        private void newLine() {
            if (this.width > 0) {
                this.lines.add(this.line);
            }
            this.line = Component.empty();
            this.width = 0;
            this.hasGroup = false;
        }

        private void finish() {
            this.lines.add(this.line);
        }
    }

    private static int groupWidth(
            final List<Component> group,
            final ToIntFunction<Component> measure,
            final int nameSeparatorWidth) {
        int width = nameSeparatorWidth * (group.size() - 1);

        for (Component name : group) {
            width += measure.applyAsInt(name);
        }

        return width;
    }

    /** Joins the parts onto one line, separated by {@code separator}. */
    private static MutableComponent join(final String separator, final List<Component> parts) {
        final MutableComponent text = Component.empty();

        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                text.append(separator);
            }

            text.append(parts.get(i));
        }

        return text;
    }

    /**
     * An enchantment's name in the colour {@link Enchantment#getFullname} gives it, without the
     * level that would make the compact missing line long.
     */
    private static Component formatCompactEnchantmentName(
            final Holder<Enchantment> enchantmentHolder) {
        final ChatFormatting colour =
                enchantmentHolder.is(EnchantmentTags.CURSE)
                        ? ChatFormatting.RED
                        : ChatFormatting.GRAY;

        return enchantmentHolder.value().description().copy().withStyle(colour);
    }

    /**
     * The layout only knows the least size of the lines, which then grow into the room beside them.
     * Were it to place the lines as they are, their width would depend on the places of the others,
     * and those on this width.
     */
    @Override
    public void extractRenderState(
            final GuiGraphicsExtractor graphics, final DeltaTracker deltaTracker) {
        final CoreSettings settings = this.getElementConfig().coreSettings;
        if (!settings.enabled) {
            HudRenderer.render(graphics, deltaTracker, this);
            return;
        }
        final LocalPlayer player = Minecraft.getInstance().player;
        final ItemStack stack = player == null ? ItemStack.EMPTY : player.getMainHandItem();
        if (!stack.isEnchantable() && !stack.isEnchanted()) {
            HudRenderer.hide(settings);
            return;
        }
        final Font font = Minecraft.getInstance().font;
        final int padding = HudRenderer.textPadding(settings);
        final boolean isStacked = HudSpace.isStacked(settings);
        final int lineCount = isStacked ? this.getLines().size() : LEAST_LINES;
        final ElementCorners place =
                HudRenderer.place(
                        settings,
                        HudSpace.MIN_TEXT_WIDTH + padding,
                        HudSpace.boxHeight(settings, lineCount));
        if (settings.hasNoRoom) {
            return;
        }
        final TextList lines = this.getLines();
        ElementCorners box = place;
        if (!isStacked) {
            int width = 0;
            for (Component line : lines) {
                width = Math.max(width, font.width(line));
            }
            box =
                    lines.isEmpty()
                            ? new ElementCorners()
                            : grow(
                                    settings.drawnAnchor(),
                                    place,
                                    width + padding,
                                    HudSpace.boxHeight(settings, lines.size()));
            HudRenderer.setGrownBounds(settings, box);
        }
        if (!lines.isEmpty()) {
            HudRenderer.drawLines(font, graphics, lines, box, settings);
        }
    }

    /** A box of another size at the same place, seen from the anchor. */
    private static ElementCorners grow(
            final EnumElementAnchor anchor,
            final ElementCorners place,
            final int width,
            final int height) {
        final int left = place.left + anchor.offsetX(place.right - place.left - width);
        final int top = place.top + anchor.offsetY(place.bottom - place.top - height);
        return new ElementCorners(left, top, left + width, top + height);
    }

    @Override
    public EnchantInfoHudConfig getElementConfig() {
        return getConfig().enchantInfoHudConfig;
    }
}
