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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToIntFunction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.MappedRegistry;
import net.minecraft.network.chat.Component;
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
    void longMissingListWrapsToTheRoomBesideTheClock() {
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
        assertEquals(
                CROWDED_COUNT,
                rendered(lines).stream()
                        .mapToInt(line -> line.split("Crowded Enchantment", -1).length - 1)
                        .sum(),
                "wrapping must not drop or repeat a name");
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

        // non-compact mode is never withheld regardless of neighbour room
        config.compactMode = false;
        neighbourRoom.set(0);
        assertFalse(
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
