package io.github.brainage04.brainagehud.util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public class EnchantmentUtils {
    public static Component getEnchantmentName(
            final Holder<Enchantment> enchantmentHolder, final ItemStack itemStack) {
        final int maxLevel = enchantmentHolder.value().getMaxLevel();
        final Component enchantmentName = withLevel(enchantmentHolder, maxLevel);
        final int currentLevel = itemStack.getEnchantments().getLevel(enchantmentHolder);

        if (currentLevel <= 0) {
            return enchantmentName;
        }

        if (currentLevel == maxLevel) {
            return Component.empty().append("You already have ").append(enchantmentName);
        }

        return Component.empty()
                .append(enchantmentName)
                .append(" - you have ")
                .append(withLevel(enchantmentHolder, currentLevel));
    }

    private static Component withLevel(final Holder<Enchantment> enchantment, final int level) {
        return colouredForChat(enchantment, Enchantment.getFullname(enchantment, level));
    }

    public static MutableComponent getEnchantmentName(final Holder<Enchantment> enchantmentHolder) {
        return colouredForChat(enchantmentHolder, enchantmentHolder.value().description());
    }

    /** White, since the game's grey is the colour of the names beside it. Curses stay red. */
    private static MutableComponent colouredForChat(
            final Holder<Enchantment> enchantment, final Component name) {
        return name.copy()
                .withStyle(
                        enchantment.is(EnchantmentTags.CURSE)
                                ? ChatFormatting.RED
                                : ChatFormatting.WHITE);
    }

    public static Component joinEnchantmentNames(
            final List<? extends Holder<Enchantment>> enchantments, final ItemStack itemStack) {
        final MutableComponent text = Component.empty();

        for (int i = 0; i < enchantments.size(); i++) {
            if (i > 0) {
                text.append(", ");
            }

            text.append(getEnchantmentName(enchantments.get(i), itemStack));
        }

        return text;
    }

    public static String getEnchantmentId(final Holder<Enchantment> enchantmentHolder) {
        return enchantmentHolder
                .unwrapKey()
                .map(key -> key.identifier().toString())
                .orElseGet(enchantmentHolder::getRegisteredName);
    }

    public static List<Holder.Reference<Enchantment>> getMissingEnchantments(
            final HolderLookup.RegistryLookup<Enchantment> enchantmentRegistry,
            final ItemStack itemStack,
            final ItemEnchantments presentEnchantments,
            final Collection<String> blacklistedEnchantmentIds) {
        final List<Holder.Reference<Enchantment>> missingEnchantments = new ArrayList<>();
        final Set<Holder<Enchantment>> presentHolders = presentEnchantments.keySet();

        enchantmentRegistry
                .listElements()
                .forEach(
                        enchantmentHolder -> {
                            if (blacklistedEnchantmentIds.contains(
                                    getEnchantmentId(enchantmentHolder))) {
                                return;
                            }

                            if (presentEnchantments.getLevel(enchantmentHolder) > 0) {
                                return;
                            }

                            if (!enchantmentHolder.value().canEnchant(itemStack)) {
                                return;
                            }

                            for (Holder<Enchantment> presentHolder : presentHolders) {
                                if (!Enchantment.areCompatible(presentHolder, enchantmentHolder)) {
                                    return;
                                }
                            }

                            missingEnchantments.add(enchantmentHolder);
                        });

        return missingEnchantments;
    }

    public static List<List<Holder.Reference<Enchantment>>> groupConflictingEnchantments(
            final List<Holder.Reference<Enchantment>> enchantments) {
        final List<List<Holder.Reference<Enchantment>>> conflictGroups = new ArrayList<>();
        final int size = enchantments.size();
        final boolean[] grouped = new boolean[size];

        for (int i = 0; i < size; i++) {
            if (grouped[i]) {
                continue;
            }

            final List<Holder.Reference<Enchantment>> group = new ArrayList<>();
            final Deque<Integer> queue = new ArrayDeque<>();
            grouped[i] = true;
            queue.addLast(i);

            while (!queue.isEmpty()) {
                final Holder.Reference<Enchantment> currentEnchantment =
                        enchantments.get(queue.removeFirst());
                group.add(currentEnchantment);

                for (int j = 0; j < size; j++) {
                    if (grouped[j]) {
                        continue;
                    }

                    if (Enchantment.areCompatible(currentEnchantment, enchantments.get(j))) {
                        continue;
                    }

                    grouped[j] = true;
                    queue.addLast(j);
                }
            }

            conflictGroups.add(group);
        }

        return conflictGroups;
    }
}
