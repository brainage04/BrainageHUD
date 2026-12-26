package io.github.brainage04.brainagehud.hud.custom;

import static io.github.brainage04.brainagehud.TestEnchantments.enchantment;
import static io.github.brainage04.brainagehud.TestEnchantments.identifier;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.brainage04.brainagehud.TestEnchantments;
import io.github.brainage04.brainagehud.config.hud.custom.enchant_info.EnchantInfoHudConfig;
import io.github.brainage04.brainagehud.util.HudSpace;
import io.github.brainage04.hudrendererlib.util.TextList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EnchantInfoHudTest {
    private static final int UNLIMITED_WIDTH = 10_000;
    private static final int WRAP_AT_70_CHARACTERS = 420;
    private static final int NARROW_WIDTH = 64;
    private static final int CROWDED_COUNT = 30;
    private static final int MONOSPACE_WIDTH = 6;
    // Thomas's layout at GUI scale 3: the panel starts at x=154 and the clock's left edge is at
    // about x=466 of the 640-unit-wide screen
    private static final int ROOM_BESIDE_CLOCK = 312;

    private static MappedRegistry<Enchantment> enchantments;

    @BeforeAll
    static void bootstrapRegistries() {
        enchantments = TestEnchantments.registry();
    }

    @Test
    void diamondSwordListsPresentLevelsThenMissingEnchantments() {
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment("sharpness"), 3);
        sword.enchant(enchantment("unbreaking"), 3);

        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = false;

        final TextList lines =
                lines(enchantments, sword, config, List.of(identifier("fire_aspect").toString()));

        printLines("diamond sword: sharpness III + unbreaking III, fire aspect blacklisted", lines);

        assertEquals(
                List.of(
                        "Diamond Sword",
                        "Sharpness III (max 5)",
                        "Unbreaking III",
                        "Missing:",
                        "Mending",
                        "Looting III"),
                rendered(lines));
    }

    @Test
    void maceGroupsMutuallyExclusiveEnchantmentsOntoOneLine() {
        final ItemStack mace = new ItemStack(Items.MACE);

        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = false;

        final TextList lines = lines(enchantments, mace, config, List.of());

        printLines("mace: no enchantments", lines);

        assertEquals(
                List.of("Mace", "Missing:", "Breach IV / Density V", "Wind Burst III", "Mending"),
                rendered(lines));
    }

    @Test
    void maxedItemReportsNoMissingEnchantments() {
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment("sharpness"), 5);
        sword.enchant(enchantment("unbreaking"), 3);
        sword.enchant(enchantment("mending"), 1);
        sword.enchant(enchantment("looting"), 3);

        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = false;

        final TextList lines =
                lines(enchantments, sword, config, List.of(identifier("fire_aspect").toString()));

        printLines(
                "diamond sword: sharpness V + unbreaking III + mending + looting III, fire aspect"
                        + " blacklisted",
                lines);

        assertEquals(
                List.of("Diamond Sword", "Sharpness V", "Unbreaking III", "Mending", "Looting III"),
                rendered(lines));
    }

    @Test
    void rendersNothingWhenNothingIsHeldOrTheItemIsNotApplicable() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();

        assertTrue(lines(enchantments, ItemStack.EMPTY, config, List.of()).isEmpty());
        assertTrue(lines(enchantments, new ItemStack(Items.STONE), config, List.of()).isEmpty());
    }

    @Test
    void disabledSectionsDoNotLeaveHeadersOrLevelSuffixes() {
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment("sharpness"), 3);
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = false;
        config.showItemName = false;
        config.showMaxLevels = false;
        config.showMissingEnchantments = false;

        assertEquals(
                List.of("Sharpness III"), rendered(lines(enchantments, sword, config, List.of())));

        config.showEnchantments = false;
        assertTrue(lines(enchantments, sword, config, List.of()).isEmpty());
    }

    @Test
    void missingCandidatesRemainVisibleWithoutTheirHeader() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = false;
        config.showItemName = false;
        config.showEnchantments = false;
        config.showMissingHeader = false;

        assertEquals(
                List.of("Breach IV / Density V", "Wind Burst III", "Mending"),
                rendered(lines(enchantments, new ItemStack(Items.MACE), config, List.of())));
    }

    @Test
    void compactModeUsesOneLinePerSectionWithoutMaximumLevels() {
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment("sharpness"), 3);
        sword.enchant(enchantment("unbreaking"), 3);

        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;

        final TextList lines =
                lines(enchantments, sword, config, List.of(identifier("fire_aspect").toString()));

        printLines(
                "compact: diamond sword: sharpness III + unbreaking III, fire aspect blacklisted",
                lines);

        // the maximum levels are dropped and the missing enchantments lose their levels too, so
        // the panel is three lines instead of six
        assertEquals(
                List.of(
                        "Diamond Sword",
                        "Sharpness III, Unbreaking III",
                        "Missing: Mending, Looting"),
                rendered(lines));
    }

    @Test
    void compactModeKeepsEachConflictGroupTogetherOnTheMissingLine() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;

        final TextList lines = lines(enchantments, new ItemStack(Items.MACE), config, List.of());

        printLines("compact: mace: no enchantments", lines);

        // groups are separated by commas and the enchantments within a group by slashes, as in
        // the full format
        assertEquals(
                List.of("Mace", "Missing: Breach / Density, Wind Burst, Mending"), rendered(lines));
    }

    @Test
    void compactModeOffKeepsTheFullFormat() {
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantment("sharpness"), 2);

        final EnchantInfoHudConfig compact = new EnchantInfoHudConfig();
        compact.compactMode = true;
        final EnchantInfoHudConfig full = new EnchantInfoHudConfig();
        full.compactMode = false;

        assertEquals(
                List.of(
                        "Diamond Sword",
                        "Sharpness II",
                        "Missing: Unbreaking, Mending, Fire Aspect, Looting"),
                rendered(lines(enchantments, sword, compact, List.of())));

        assertEquals(
                List.of(
                        "Diamond Sword",
                        "Sharpness II (max 5)",
                        "Missing:",
                        "Unbreaking III",
                        "Mending",
                        "Fire Aspect II",
                        "Looting III"),
                rendered(lines(enchantments, sword, full, List.of())));
    }

    @Test
    void compactModeWithoutTheMissingHeaderStillShowsTheMissingEnchantments() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showEnchantments = false;
        config.showMissingHeader = false;

        assertEquals(
                List.of("Breach / Density, Wind Burst, Mending"),
                rendered(lines(enchantments, new ItemStack(Items.MACE), config, List.of())));
    }

    @Test
    void compactModeWrapsALongMissingLineBetweenConflictGroups() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;

        final TextList lines =
                lines(
                        enchantments,
                        new ItemStack(Items.DIAMOND_SWORD),
                        config,
                        List.of(),
                        WRAP_AT_70_CHARACTERS);

        printLines("compact: plain diamond sword, no enchantments", lines);

        // five missing groups would make one line of 90 characters; it wraps at 70 between groups
        assertEquals(
                List.of(
                        "Missing: Sharpness / Smite / Bane of Arthropods, Unbreaking, Mending",
                        "Fire Aspect, Looting"),
                rendered(lines));
    }

    @Test
    void longMissingListStaysShortAndCountsTheRest() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;

        final TextList lines =
                lines(
                        TestEnchantments.crowdedRegistry(CROWDED_COUNT),
                        new ItemStack(Items.DIAMOND_SWORD),
                        config,
                        List.of(),
                        ROOM_BESIDE_CLOCK);

        printLines("compact: crowded registry, no enchantments", lines);

        assertTrue(lines.size() > 1, "thirty names should not fit on one line");
        for (String line : rendered(lines)) {
            assertTrue(
                    line.length() * MONOSPACE_WIDTH <= ROOM_BESIDE_CLOCK,
                    "line is wider than the room beside the clock: " + line);
        }
        assertEquals(EnchantInfoHud.MAX_MISSING_LINES, lines.size());
        final int shown =
                rendered(lines).stream()
                        .mapToInt(line -> line.split("Crowded Enchantment", -1).length - 1)
                        .sum();
        assertTrue(shown > 0, "some names must show");
        assertEquals("+%d more".formatted(CROWDED_COUNT - shown), rendered(lines).getLast());
    }

    @Test
    void fullFormatStaysShortToo() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = false;
        config.showItemName = false;

        final List<String> lines =
                rendered(
                        lines(
                                TestEnchantments.crowdedRegistry(CROWDED_COUNT),
                                new ItemStack(Items.DIAMOND_SWORD),
                                config,
                                List.of(),
                                ROOM_BESIDE_CLOCK));

        final int shown = EnchantInfoHud.MAX_MISSING_LINES - 1;
        assertEquals("Missing:", lines.getFirst());
        assertEquals("Crowded Enchantment 0", lines.get(1));
        assertEquals("+%d more".formatted(CROWDED_COUNT - shown), lines.getLast());
        assertEquals(1 + EnchantInfoHud.MAX_MISSING_LINES, lines.size());
    }

    @Test
    void fullFormatWrapsAGroupAtASlash() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = false;
        config.showItemName = false;
        config.showMissingHeader = false;

        assertEquals(
                List.of("Breach IV /", "Density V", "Wind Burst III", "Mending"),
                rendered(
                        lines(
                                enchantments,
                                new ItemStack(Items.MACE),
                                config,
                                List.of(),
                                14 * MONOSPACE_WIDTH)));
    }

    @Test
    void groupWiderThanALineWrapsBetweenItsNamesAndKeepsTheSlashes() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showMissingHeader = false;

        // Sharpness / Smite / Bane of Arthropods is 38 characters, wider than 25
        final TextList lines =
                lines(
                        enchantments,
                        new ItemStack(Items.DIAMOND_SWORD),
                        config,
                        List.of(),
                        25 * MONOSPACE_WIDTH);

        printLines("compact: plain diamond sword at 25 characters", lines);

        assertEquals(
                List.of(
                        "Sharpness / Smite /",
                        "Bane of Arthropods",
                        "Unbreaking, Mending",
                        "Fire Aspect, Looting"),
                rendered(lines));
    }

    @Test
    void wrappedGroupEndsALineWithASlashOnlyWhenTheSlashFits() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showMissingHeader = false;
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

        // "Sharpness / Smite /" is 19 characters, exactly the width
        assertEquals(
                List.of(
                        "Sharpness / Smite /",
                        "Bane of Arthropods",
                        "Unbreaking, Mending",
                        "Fire Aspect",
                        "Looting"),
                rendered(lines(enchantments, sword, config, List.of(), 19 * MONOSPACE_WIDTH)));

        // one character less and the slash after Smite no longer fits, so Smite moves down
        assertEquals(
                List.of("Sharpness /", "Smite /", "Bane of Arthropods"),
                rendered(lines(enchantments, sword, config, List.of(), 18 * MONOSPACE_WIDTH))
                        .subList(0, 3));
    }

    @Test
    void groupThatFitsALineOfItsOwnMovesBelowTheHeaderInsteadOfOverflowing() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;

        final List<String> rendered =
                rendered(
                        lines(
                                enchantments,
                                new ItemStack(Items.MACE),
                                config,
                                List.of(),
                                20 * MONOSPACE_WIDTH));

        assertEquals(List.of("Missing: ", "Breach / Density", "Wind Burst, Mending"), rendered);
    }

    @Test
    void nameWiderThanALineWrapsBetweenItsWords() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showMissingHeader = false;

        final TextList lines =
                lines(
                        TestEnchantments.crowdedRegistry(1),
                        new ItemStack(Items.DIAMOND_SWORD),
                        config,
                        List.of(),
                        13 * MONOSPACE_WIDTH);

        assertEquals(List.of("Crowded", "Enchantment 0"), rendered(lines));
    }

    @Test
    void everyLineFitsWhenSlashesAndLongWordsLeaveLittleRoom() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;

        for (MappedRegistry<Enchantment> registry :
                List.of(enchantments, TestEnchantments.crowdedRegistry(CROWDED_COUNT))) {
            for (String line :
                    rendered(
                            lines(
                                    registry,
                                    new ItemStack(Items.DIAMOND_SWORD),
                                    config,
                                    List.of(),
                                    NARROW_WIDTH))) {
                assertTrue(
                        line.length() * MONOSPACE_WIDTH <= NARROW_WIDTH,
                        "line is wider than " + NARROW_WIDTH + ": " + line);
            }
        }
    }

    @Test
    void longSingleWordWrapsToFitBothAloneAndBeforeAConflictGroupSlash() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showMissingHeader = false;
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        final int fiveChars = 5 * MONOSPACE_WIDTH;

        final List<String> onlySharpness =
                List.of(
                        identifier("smite").toString(),
                        identifier("bane_of_arthropods").toString(),
                        identifier("unbreaking").toString(),
                        identifier("mending").toString(),
                        identifier("fire_aspect").toString(),
                        identifier("looting").toString());
        assertEquals(
                List.of("Sharp", "ness"),
                rendered(lines(enchantments, sword, config, onlySharpness, fiveChars)));

        final List<String> sharpnessAndSmite =
                List.of(
                        identifier("bane_of_arthropods").toString(),
                        identifier("unbreaking").toString(),
                        identifier("mending").toString(),
                        identifier("fire_aspect").toString(),
                        identifier("looting").toString());
        assertEquals(
                List.of("Sha", "rpn", "ess /", "Smite"),
                rendered(lines(enchantments, sword, config, sharpnessAndSmite, fiveChars)));
    }

    @Test
    void theCountOfALongMissingListWrapsToANarrowWidth() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showMissingHeader = false;
        final int fiveChars = 5 * MONOSPACE_WIDTH;

        final List<String> lines =
                rendered(
                        lines(
                                TestEnchantments.crowdedRegistry(CROWDED_COUNT),
                                new ItemStack(Items.DIAMOND_SWORD),
                                config,
                                List.of(),
                                fiveChars));

        // no whole name fits beside the count
        assertEquals(List.of("+%d".formatted(CROWDED_COUNT), "more"), lines);
    }

    @Test
    void configuredMaximumNarrowerThanTheMinimumTracksNeighbourRoomTransitions() {
        final EnchantInfoHud hud = new EnchantInfoHud();
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showMissingHeader = false;
        final ItemStack mace = new ItemStack(Items.MACE);
        final int configuredMaxWidth = 8 * MONOSPACE_WIDTH;
        assertTrue(configuredMaxWidth < HudSpace.MIN_TEXT_WIDTH);

        final AtomicInteger neighbourRoom = new AtomicInteger(ROOM_BESIDE_CLOCK);
        final ToIntFunction<Component> measure =
                component -> component.getString().length() * MONOSPACE_WIDTH;

        final TextList openRoom =
                hud.getLines(
                        enchantments,
                        mace,
                        config,
                        List.of(),
                        configuredMaxWidth,
                        lineCount -> neighbourRoom.get(),
                        measure);
        assertFalse(openRoom.isEmpty());
        for (String line : rendered(openRoom)) {
            assertTrue(
                    line.length() * MONOSPACE_WIDTH <= configuredMaxWidth,
                    "line exceeds configured maximum: " + line);
        }

        // neighbour shrinks below MIN_TEXT_WIDTH while staying above configuredMaxWidth, so the
        // clamped maxLineWidth is unchanged and withholding must still update
        neighbourRoom.set(HudSpace.MIN_TEXT_WIDTH - MONOSPACE_WIDTH);
        assertTrue(
                hud.getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                configuredMaxWidth,
                                lineCount -> neighbourRoom.get(),
                                measure)
                        .isEmpty());

        // neighbour clears again while clamped maxLineWidth stays at configuredMaxWidth
        neighbourRoom.set(ROOM_BESIDE_CLOCK);
        assertEquals(
                rendered(openRoom),
                rendered(
                        hud.getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                configuredMaxWidth,
                                lineCount -> neighbourRoom.get(),
                                measure)));

        // neighbour narrower than configuredMaxWidth also withholds in compact mode
        neighbourRoom.set(configuredMaxWidth - MONOSPACE_WIDTH);
        assertTrue(
                hud.getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                configuredMaxWidth,
                                lineCount -> neighbourRoom.get(),
                                measure)
                        .isEmpty());

        // the full format keeps clear of the neighbours in the same way
        config.compactMode = false;
        assertTrue(
                hud.getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                configuredMaxWidth,
                                lineCount -> neighbourRoom.get(),
                                measure)
                        .isEmpty());
    }

    @Test
    void cacheStoresSettledPostFitWidthAndStartsNewItemsFromOneLineRoom() {
        final EnchantInfoHud hud = new EnchantInfoHud();
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        config.showEnchantments = false;

        final int wideRoom = 50 * MONOSPACE_WIDTH;
        final int narrowRoom = 20 * MONOSPACE_WIDTH;
        final AtomicInteger measureCalls = new AtomicInteger();
        final ToIntFunction<Component> measure =
                component -> {
                    measureCalls.incrementAndGet();
                    return component.getString().length() * MONOSPACE_WIDTH;
                };

        // 1 line sits above a lower neighbour (300px), 2+ lines reach it (120px)
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        final TextList fittedSword =
                hud.getLines(
                        enchantments,
                        sword,
                        config,
                        List.of(),
                        0,
                        lineCount -> lineCount >= 2 ? narrowRoom : wideRoom,
                        measure);
        assertTrue(fittedSword.size() >= 2);
        for (String line : rendered(fittedSword)) {
            assertTrue(
                    line.length() * MONOSPACE_WIDTH <= narrowRoom,
                    "settled line exceeds narrow band width: " + line);
        }

        // next frame for the same sword must hit the cache because the post-fit width was stored
        final int callsAfterFirstBuild = measureCalls.get();
        final TextList cachedSword =
                hud.getLines(
                        enchantments,
                        sword,
                        config,
                        List.of(),
                        0,
                        lineCount -> lineCount >= 2 ? narrowRoom : wideRoom,
                        measure);
        assertEquals(rendered(fittedSword), rendered(cachedSword));
        assertEquals(callsAfterFirstBuild, measureCalls.get());

        // switching to a mace whose missing line fits on 1 line at wideRoom must start fit from
        // the 1-line width rather than the sword's cached multi-line band
        final TextList maceLines =
                hud.getLines(
                        enchantments,
                        new ItemStack(Items.MACE),
                        config,
                        List.of(),
                        0,
                        lineCount -> lineCount >= 2 ? narrowRoom : wideRoom,
                        measure);
        assertEquals(
                List.of("Missing: Breach / Density, Wind Burst, Mending"), rendered(maceLines));
    }

    @Test
    void withheldZeroRoomRecoversWithoutPoisoningCachedLineCount() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        final ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);

        final AtomicInteger measureCalls = new AtomicInteger();
        final ToIntFunction<Component> measure =
                component -> {
                    measureCalls.incrementAndGet();
                    return component.getString().length() * MONOSPACE_WIDTH;
                };

        // Frame 1: width 0 at line 1 skips fitting completely instead of building ~75 1-char lines
        final EnchantInfoHud hud = new EnchantInfoHud();
        assertTrue(
                hud.getLines(enchantments, sword, config, List.of(), 0, lineCount -> 0, measure)
                        .isEmpty());
        assertEquals(0, measureCalls.get());

        // Frame 2: same item opens to ROOM_BESIDE_CLOCK for 1..19 lines while 20+ lines stay 0
        final TextList recovered =
                hud.getLines(
                        enchantments,
                        sword,
                        config,
                        List.of(),
                        0,
                        lineCount -> lineCount >= 20 ? 0 : ROOM_BESIDE_CLOCK,
                        measure);
        assertFalse(recovered.isEmpty());
        for (String line : rendered(recovered)) {
            assertTrue(
                    line.length() * MONOSPACE_WIDTH <= ROOM_BESIDE_CLOCK,
                    "recovered line exceeds room beside clock: " + line);
        }

        // Mid-fit width 0: 1-line room is open (>= MIN_TEXT_WIDTH) so pass 0 wraps to a few lines,
        // then hits room 0 at line 2+. Stopping before rebuilding at width 0 keeps cachedLineCount
        // below 20 so Frame 2 recovers even when 1-line room is unchanged and 20+ lines stay 0.
        final int narrowOpenRoom = 15 * MONOSPACE_WIDTH;
        final EnchantInfoHud midFitHud = new EnchantInfoHud();
        assertTrue(
                midFitHud
                        .getLines(
                                enchantments,
                                sword,
                                config,
                                List.of(),
                                0,
                                lineCount -> lineCount >= 2 ? 0 : narrowOpenRoom,
                                measure)
                        .isEmpty());

        final TextList midFitRecovered =
                midFitHud.getLines(
                        enchantments,
                        sword,
                        config,
                        List.of(),
                        0,
                        lineCount -> lineCount >= 20 ? 0 : narrowOpenRoom,
                        measure);
        assertFalse(midFitRecovered.isEmpty());
        for (String line : rendered(midFitRecovered)) {
            assertTrue(
                    line.length() * MONOSPACE_WIDTH <= narrowOpenRoom,
                    "mid-fit recovered line exceeds narrow room: " + line);
        }
    }

    @Test
    void sameItemRecoversWhenOneLineRoomWidensWhileLowerBandStaysBlocked() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = false;
        final ItemStack mace = new ItemStack(Items.MACE);
        final ToIntFunction<Component> measure =
                component -> component.getString().length() * MONOSPACE_WIDTH;
        final List<String> expected = List.of("Missing: Breach / Density, Wind Burst, Mending");

        // 1-line room starts at 40 (< MIN_TEXT_WIDTH) with 2+ lines at 0, then 1-line widens to 312
        final EnchantInfoHud blockedFromStart = new EnchantInfoHud();
        assertTrue(
                blockedFromStart
                        .getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                0,
                                lineCount -> lineCount >= 2 ? 0 : 40,
                                measure)
                        .isEmpty());
        assertEquals(
                expected,
                rendered(
                        blockedFromStart.getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                0,
                                lineCount -> lineCount >= 2 ? 0 : ROOM_BESIDE_CLOCK,
                                measure)));

        // Uniform 48 (< MIN_TEXT_WIDTH) everywhere, then 1-line opens to 300 while 2+ stays 48
        final EnchantInfoHud uniformBlocked = new EnchantInfoHud();
        assertTrue(
                uniformBlocked
                        .getLines(
                                enchantments, mace, config, List.of(), 0, lineCount -> 48, measure)
                        .isEmpty());
        assertEquals(
                expected,
                rendered(
                        uniformBlocked.getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                0,
                                lineCount -> lineCount >= 2 ? 48 : 300,
                                measure)));

        // 1-line starts open at 80 (wraps to multi-line, cachedLineCount > 1, withheld by 2+ = 0),
        // then 1-line widens to 312 while 2+ stays 0; settledRoom at cachedLineCount is still 0
        final EnchantInfoHud wrappedThenWidened = new EnchantInfoHud();
        assertTrue(
                wrappedThenWidened
                        .getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                0,
                                lineCount -> lineCount >= 2 ? 0 : 80,
                                measure)
                        .isEmpty());
        assertEquals(
                expected,
                rendered(
                        wrappedThenWidened.getLines(
                                enchantments,
                                mace,
                                config,
                                List.of(),
                                0,
                                lineCount -> lineCount >= 2 ? 0 : ROOM_BESIDE_CLOCK,
                                measure)));
    }

    @Test
    void longItemNameHeaderWrapsAndAccountsForExpandedRowsDuringFitting() {
        final EnchantInfoHudConfig config = new EnchantInfoHudConfig();
        config.compactMode = true;
        config.showItemName = true;
        config.showEnchantments = false;

        final ItemStack mace = new ItemStack(Items.MACE);
        mace.set(
                DataComponents.CUSTOM_NAME,
                Component.literal("Super Long Anvil Name That Wraps Onto Three Header Rows"));
        final List<String> onlyMendingMissing =
                List.of(
                        identifier("breach").toString(),
                        identifier("density").toString(),
                        identifier("wind_burst").toString());
        final ToIntFunction<Component> measure =
                component -> component.getString().length() * MONOSPACE_WIDTH;

        final int wideRoom = 22 * MONOSPACE_WIDTH;
        final int narrowRoom = 14 * MONOSPACE_WIDTH;

        // Without header wrapping, logical size would be 2 (1 header + "Missing: Mending"), missing
        // a lower neighbour starting at line 3 even when configuredMaxWidth would later wrap the
        // header in HudRenderer. Wrapping expands the header onto 3 rows (4 total), so fitting sees
        // the lower neighbour at line 3+ and refits every row to narrowRoom.
        final EnchantInfoHud refitHud = new EnchantInfoHud();
        final TextList refitted =
                refitHud.getLines(
                        enchantments,
                        mace,
                        config,
                        onlyMendingMissing,
                        wideRoom,
                        lineCount -> lineCount >= 3 ? narrowRoom : ROOM_BESIDE_CLOCK,
                        measure);
        assertEquals(
                List.of(
                        "Super Long",
                        "Anvil Name",
                        "That Wraps",
                        "Onto Three",
                        "Header Rows",
                        "Missing: ",
                        "Mending"),
                rendered(refitted));
        for (int i = 0; i < 5; i++) {
            assertAllSpansBold(refitted.get(i));
        }

        final EnchantInfoHud shorteningHud = new EnchantInfoHud();
        for (int room : new int[] {0, narrowRoom, 0}) {
            final TextList shortened =
                    shorteningHud.getLines(
                            enchantments,
                            mace,
                            config,
                            onlyMendingMissing,
                            narrowRoom,
                            lineCount -> lineCount >= 5 ? room : narrowRoom,
                            measure);
            assertEquals(
                    room == 0
                            ? List.of("Super Long", "Anvil Name\u2026", "Missing: ", "Mending")
                            : rendered(refitted),
                    rendered(shortened));
        }

        // only the room for four lines changes, which the whole name needs
        final EnchantInfoHud wideningHud = new EnchantInfoHud();
        for (int room : new int[] {narrowRoom, wideRoom}) {
            final TextList widened =
                    wideningHud.getLines(
                            enchantments,
                            mace,
                            config,
                            onlyMendingMissing,
                            wideRoom,
                            lineCount -> lineCount >= 5 ? 0 : lineCount == 4 ? room : wideRoom,
                            measure);
            assertEquals(
                    room == wideRoom, rendered(widened).contains("Header Rows"), room + " wide");
        }

        // Same lower neighbour at line 3+ leaving room 0: expanded header rows reach line 3+, so
        // fitting withholds the panel instead of overflowing into the lower neighbour.
        final EnchantInfoHud withholdHud = new EnchantInfoHud();
        assertTrue(
                withholdHud
                        .getLines(
                                enchantments,
                                mace,
                                config,
                                onlyMendingMissing,
                                wideRoom,
                                lineCount -> lineCount >= 3 ? 0 : ROOM_BESIDE_CLOCK,
                                measure)
                        .isEmpty());

        // With configuredMaxWidth == 0 and a side neighbour at wideRoom, the header still wraps
        final EnchantInfoHud sideNeighbourHud = new EnchantInfoHud();
        final TextList sideFitted =
                sideNeighbourHud.getLines(
                        enchantments,
                        mace,
                        config,
                        onlyMendingMissing,
                        0,
                        lineCount -> wideRoom,
                        measure);
        assertEquals(
                List.of(
                        "Super Long Anvil Name",
                        "That Wraps Onto Three",
                        "Header Rows",
                        "Missing: Mending"),
                rendered(sideFitted));
        for (int i = 0; i < 3; i++) {
            assertAllSpansBold(sideFitted.get(i));
        }
    }

    private static void assertAllSpansBold(final Component line) {
        assertTrue(
                line.visit(
                                (style, text) ->
                                        text.isEmpty() || style.isBold()
                                                ? Optional.empty()
                                                : Optional.of(text),
                                Style.EMPTY)
                        .isEmpty(),
                "expected bold header styling on: " + line.getString());
    }

    private static TextList lines(
            final HolderLookup.RegistryLookup<Enchantment> registry,
            final ItemStack stack,
            final EnchantInfoHudConfig config,
            final Collection<String> blacklist) {
        return lines(registry, stack, config, blacklist, UNLIMITED_WIDTH);
    }

    private static TextList lines(
            final HolderLookup.RegistryLookup<Enchantment> registry,
            final ItemStack stack,
            final EnchantInfoHudConfig config,
            final Collection<String> blacklist,
            final int maxLineWidth) {
        return EnchantInfoHud.getLines(
                registry,
                stack,
                config,
                blacklist,
                maxLineWidth,
                component -> component.getString().length() * MONOSPACE_WIDTH);
    }

    private static List<String> rendered(final TextList lines) {
        return lines.stream().map(Component::getString).toList();
    }

    private static void printLines(final String label, final TextList lines) {
        System.out.println(label);
        for (Component line : lines) {
            System.out.println("  " + line.getString());
        }
    }
}
