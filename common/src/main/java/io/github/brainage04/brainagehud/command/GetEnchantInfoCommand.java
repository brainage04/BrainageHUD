package io.github.brainage04.brainagehud.command;

import io.github.brainage04.brainagehud.util.ChatFeedback;
import io.github.brainage04.brainagehud.util.EnchantmentUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.enchantment.Enchantment;

public class GetEnchantInfoCommand {
    public static void sendEnchantmentInfo(
            final HolderLookup.RegistryLookup<Enchantment> enchantmentRegistry,
            final Holder<Enchantment> enchantmentHolder) {
        final Enchantment enchantment = enchantmentHolder.value();

        ChatFeedback.info(
                Component.literal("Enchant info for ")
                        .append(EnchantmentUtils.getEnchantmentName(enchantmentHolder))
                        .append(":")
                        .withStyle(ChatFormatting.BOLD));

        ChatFeedback.detail(
                Component.literal(
                        "ID: %s".formatted(EnchantmentUtils.getEnchantmentId(enchantmentHolder))));
        ChatFeedback.detail(
                Component.literal("Max level: %d".formatted(enchantment.getMaxLevel())));
        ChatFeedback.detail(
                Component.literal("Incompatible with: ")
                        .append(
                                joinIncompatibleEnchantmentNames(
                                        enchantmentRegistry, enchantmentHolder)));
        ChatFeedback.detail(
                Component.literal("Applied to: ")
                        .append(
                                joinNames(
                                        enchantment.getSupportedItems().stream()
                                                .map(
                                                        item ->
                                                                item.value()
                                                                        .getName(
                                                                                item.value()
                                                                                        .getDefaultInstance()))
                                                .toList())));
    }

    public static List<Holder.Reference<Enchantment>> findMatches(
            final HolderLookup.RegistryLookup<Enchantment> enchantmentRegistry,
            final String query) {
        final String normalisedQuery = query.toLowerCase(Locale.ROOT);
        final List<Holder.Reference<Enchantment>> potentialMatches = new ArrayList<>();

        for (Holder.Reference<Enchantment> enchantment :
                enchantmentRegistry.listElements().toList()) {
            final String name =
                    EnchantmentUtils.getEnchantmentName(enchantment)
                            .getString()
                            .toLowerCase(Locale.ROOT);

            if (name.equals(normalisedQuery)) {
                return List.of(enchantment);
            }

            if (name.contains(normalisedQuery)) {
                potentialMatches.add(enchantment);
            }
        }

        return potentialMatches;
    }

    public static int execute(final String desiredEnchantmentString) {
        final HolderLookup.RegistryLookup<Enchantment> enchantmentRegistry =
                getEnchantmentRegistry();
        final List<Holder.Reference<Enchantment>> matches =
                findMatches(enchantmentRegistry, desiredEnchantmentString);

        if (matches.size() == 1) {
            sendEnchantmentInfo(enchantmentRegistry, matches.getFirst());

            return 1;
        }

        if (matches.isEmpty()) {
            ChatFeedback.error("No potential matches found!");

            return 0;
        }

        ChatFeedback.info("No exact match found. Potential matches:");

        for (Holder.Reference<Enchantment> enchantment : matches) {
            ChatFeedback.detail(
                    Component.empty()
                            .append(EnchantmentUtils.getEnchantmentName(enchantment))
                            .append(" - ")
                            .append(EnchantmentUtils.getEnchantmentId(enchantment)));
        }

        return 1;
    }

    public static int execute(final Holder<Enchantment> enchantmentHolder) {
        sendEnchantmentInfo(getEnchantmentRegistry(), enchantmentHolder);

        return 1;
    }

    private static Component joinIncompatibleEnchantmentNames(
            final HolderLookup.RegistryLookup<Enchantment> enchantmentRegistry,
            final Holder<Enchantment> baseEnchantment) {
        final List<Component> conflicts =
                enchantmentRegistry
                        .listElements()
                        .filter(enchantment -> enchantment.value() != baseEnchantment.value())
                        .filter(
                                enchantment ->
                                        !Enchantment.areCompatible(baseEnchantment, enchantment))
                        .<Component>map(EnchantmentUtils::getEnchantmentName)
                        .toList();

        return conflicts.isEmpty() ? Component.literal("N/A") : joinNames(conflicts);
    }

    private static Component joinNames(final List<Component> names) {
        final MutableComponent text = Component.empty();

        for (int i = 0; i < names.size(); i++) {
            if (i > 0) {
                text.append(", ");
            }

            text.append(names.get(i));
        }

        return text;
    }

    private static HolderLookup.RegistryLookup<Enchantment> getEnchantmentRegistry() {
        return Minecraft.getInstance().level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
    }
}
