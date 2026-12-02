package io.github.brainage04.brainagehud.command;

import io.github.brainage04.brainagehud.util.ChatFeedback;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import io.github.brainage04.brainagehud.util.EnchantmentUtils;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.enchantment.Enchantment;

public class BlacklistedEnchantsCommand {
    public static int executeAdd(final Holder<Enchantment> enchantmentHolder) {
        final List<String> blacklist = getBlacklist();
        final String enchantmentId = EnchantmentUtils.getEnchantmentId(enchantmentHolder);

        if (blacklist.contains(enchantmentId)) {
            ChatFeedback.warning(
                    Component.empty()
                            .append(EnchantmentUtils.getEnchantmentName(enchantmentHolder))
                            .append(" is already blacklisted!"));

            return 0;
        }

        blacklist.add(enchantmentId);
        ConfigUtils.saveConfig();

        ChatFeedback.success(
                Component.empty()
                        .append(EnchantmentUtils.getEnchantmentName(enchantmentHolder))
                        .append(" is now blacklisted."));

        return 1;
    }

    public static int executeRemove(final Holder<Enchantment> enchantmentHolder) {
        if (!getBlacklist().remove(EnchantmentUtils.getEnchantmentId(enchantmentHolder))) {
            ChatFeedback.warning(
                    Component.empty()
                            .append(EnchantmentUtils.getEnchantmentName(enchantmentHolder))
                            .append(" is not blacklisted!"));

            return 0;
        }

        ConfigUtils.saveConfig();

        ChatFeedback.success(
                Component.empty()
                        .append(EnchantmentUtils.getEnchantmentName(enchantmentHolder))
                        .append(" is no longer blacklisted."));

        return 1;
    }

    public static int executeQuery() {
        final List<String> blacklist = getBlacklist();
        if (blacklist.isEmpty()) {
            ChatFeedback.info("No blacklisted enchantments.");

            return 1;
        }

        final var enchantmentRegistry =
                Minecraft.getInstance()
                        .level
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT);

        ChatFeedback.info("Enchantment blacklist:");

        for (String enchantmentId : blacklist) {
            final Identifier identifier = Identifier.tryParse(enchantmentId);
            final Component name =
                    identifier == null
                            ? Component.literal(enchantmentId)
                            : enchantmentRegistry
                                    .get(ResourceKey.create(Registries.ENCHANTMENT, identifier))
                                    .<Component>map(EnchantmentUtils::getEnchantmentName)
                                    .orElseGet(() -> Component.literal(enchantmentId));

            ChatFeedback.detail(Component.literal(" - ").append(name));
        }

        return 1;
    }

    private static List<String> getBlacklist() {
        return ConfigUtils.getConfig().enchantInfoConfig.blacklistedEnchantmentIds;
    }
}
