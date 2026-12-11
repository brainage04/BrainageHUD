package io.github.brainage04.brainagehud;

import com.mojang.serialization.Lifecycle;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * Vanilla enchantment data is loaded from datapack tags, which a headless test cannot bind without
 * a full resource reload; this registry therefore defines its own enchantments. The mechanisms
 * under test (supported items, exclusivity, maximum levels) are the same ones vanilla data uses.
 */
public final class TestEnchantments {
    public static final String NAMESPACE = "brainagehud_test";

    private static MappedRegistry<Enchantment> registry;

    private TestEnchantments() {}

    public static synchronized MappedRegistry<Enchantment> registry() {
        if (registry == null) {
            registry = createRegistry();
        }
        return registry;
    }

    /**
     * A registry of {@code count} enchantments for a diamond sword that exclude nothing and have
     * long names, like the dozens a content mod adds. Their paths are {@code crowded_<n>}.
     */
    public static MappedRegistry<Enchantment> crowdedRegistry(final int count) {
        registry();
        final MappedRegistry<Enchantment> enchantments =
                new MappedRegistry<>(Registries.ENCHANTMENT, Lifecycle.stable());
        final HolderSet<Enchantment> noExclusivity = HolderSet.empty();

        for (int i = 0; i < count; i++) {
            register(
                    enchantments,
                    "crowded_" + i,
                    "Crowded Enchantment " + i,
                    1,
                    noExclusivity,
                    Items.DIAMOND_SWORD);
        }

        enchantments.freeze();
        return enchantments;
    }

    public static Holder.Reference<Enchantment> enchantment(final String path) {
        return registry().getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, identifier(path)));
    }

    public static Identifier identifier(final String path) {
        return Identifier.fromNamespaceAndPath(NAMESPACE, path);
    }

    private static MappedRegistry<Enchantment> createRegistry() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        bindItemComponents();

        final MappedRegistry<Enchantment> enchantments =
                new MappedRegistry<>(Registries.ENCHANTMENT, Lifecycle.stable());

        final TagKey<Enchantment> damageExclusive = enchantmentTag("damage_exclusive");
        final TagKey<Enchantment> maceExclusive = enchantmentTag("mace_exclusive");
        final HolderSet<Enchantment> damageExclusiveSet =
                enchantments.createRegistrationLookup().getOrThrow(damageExclusive);
        final HolderSet<Enchantment> maceExclusiveSet =
                enchantments.createRegistrationLookup().getOrThrow(maceExclusive);
        final HolderSet<Enchantment> noExclusivity = HolderSet.empty();

        final Holder.Reference<Enchantment> sharpness =
                register(
                        enchantments,
                        "sharpness",
                        "Sharpness",
                        5,
                        damageExclusiveSet,
                        Items.DIAMOND_SWORD,
                        Items.DIAMOND_AXE);
        final Holder.Reference<Enchantment> smite =
                register(
                        enchantments, "smite", "Smite", 5, damageExclusiveSet, Items.DIAMOND_SWORD);
        final Holder.Reference<Enchantment> baneOfArthropods =
                register(
                        enchantments,
                        "bane_of_arthropods",
                        "Bane of Arthropods",
                        5,
                        damageExclusiveSet,
                        Items.DIAMOND_SWORD);
        final Holder.Reference<Enchantment> breach =
                register(enchantments, "breach", "Breach", 4, maceExclusiveSet, Items.MACE);
        final Holder.Reference<Enchantment> density =
                register(enchantments, "density", "Density", 5, maceExclusiveSet, Items.MACE);
        register(enchantments, "wind_burst", "Wind Burst", 3, noExclusivity, Items.MACE);
        register(
                enchantments,
                "unbreaking",
                "Unbreaking",
                3,
                noExclusivity,
                Items.DIAMOND_SWORD,
                Items.DIAMOND_PICKAXE);
        register(
                enchantments,
                "mending",
                "Mending",
                1,
                noExclusivity,
                Items.DIAMOND_SWORD,
                Items.DIAMOND_PICKAXE,
                Items.MACE);
        register(enchantments, "fire_aspect", "Fire Aspect", 2, noExclusivity, Items.DIAMOND_SWORD);
        register(enchantments, "looting", "Looting", 3, noExclusivity, Items.DIAMOND_SWORD);

        enchantments.bindTags(
                Map.of(
                        damageExclusive, List.of(sharpness, smite, baneOfArthropods),
                        maceExclusive, List.of(breach, density)));
        enchantments.freeze();

        return enchantments;
    }

    private static void bindItemComponents() {
        // vanilla binds item components while loading a world, so a headless test applies them
        // itself in order for ItemStack construction - and therefore isEnchantable/isEnchanted -
        // to behave as it does in game
        final HolderLookup.Provider vanillaRegistries = VanillaRegistries.createWorldLookup();

        for (DataComponentInitializers.PendingComponents<?> pendingComponents :
                BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(vanillaRegistries)) {
            pendingComponents.apply();
        }
    }

    private static Holder.Reference<Enchantment> register(
            final MappedRegistry<Enchantment> enchantments,
            final String path,
            final String name,
            final int maxLevel,
            final HolderSet<Enchantment> exclusiveSet,
            final Item... supportedItems) {
        final Enchantment enchantment =
                new Enchantment(
                        Component.literal(name),
                        Enchantment.definition(
                                HolderSet.direct(
                                        Arrays.stream(supportedItems)
                                                .map(BuiltInRegistries.ITEM::wrapAsHolder)
                                                .toList()),
                                10,
                                maxLevel,
                                Enchantment.constantCost(1),
                                Enchantment.constantCost(21),
                                1,
                                EquipmentSlotGroup.ANY),
                        exclusiveSet,
                        DataComponentMap.EMPTY);

        return enchantments.register(
                ResourceKey.create(Registries.ENCHANTMENT, identifier(path)),
                enchantment,
                RegistrationInfo.BUILT_IN);
    }

    private static TagKey<Enchantment> enchantmentTag(final String path) {
        return TagKey.create(Registries.ENCHANTMENT, identifier(path));
    }
}
