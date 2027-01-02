package io.github.brainage04.brainagehud.command.core;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import io.github.brainage04.brainagehud.command.BlacklistedEnchantsCommand;
import io.github.brainage04.brainagehud.command.GetEnchantInfoCommand;
import io.github.brainage04.brainagehud.command.GetEnchantsCommand;
import io.github.brainage04.brainagehud.command.WaypointsCommand;
import io.github.brainage04.brainagehud.command.core.argument.ClientHolderReferenceArgumentType;
import io.github.brainage04.brainagehud.util.ChatFeedback;
import io.github.brainage04.brainagehud.util.ConfigUtils;
import java.math.BigDecimal;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;

public final class ModCommands {
    private ModCommands() {}

    public static <S> void registerClientCommands(
            final CommandDispatcher<S> dispatcher, final CommandBuildContext buildContext) {
        registerClientCommands(dispatcher, ModCommands::clientRegistries);
    }

    public static <S> void registerClientCommands(
            final CommandDispatcher<S> dispatcher,
            final Supplier<HolderLookup.@Nullable Provider> registries) {
        dispatcher.register(
                LiteralArgumentBuilder.<S>literal("getenchantinfo")
                        .then(
                                RequiredArgumentBuilder.<S, Holder.Reference<Enchantment>>argument(
                                                "enchantmentId",
                                                ClientHolderReferenceArgumentType.registryEntry(
                                                        registries, Registries.ENCHANTMENT))
                                        .executes(
                                                context ->
                                                        GetEnchantInfoCommand.execute(
                                                                ClientHolderReferenceArgumentType
                                                                        .getEnchantment(
                                                                                context,
                                                                                "enchantmentId"))))
                        .then(
                                RequiredArgumentBuilder.<S, String>argument(
                                                "enchantmentName", StringArgumentType.string())
                                        .executes(
                                                context ->
                                                        GetEnchantInfoCommand.execute(
                                                                StringArgumentType.getString(
                                                                        context,
                                                                        "enchantmentName")))));

        dispatcher.register(
                LiteralArgumentBuilder.<S>literal("getenchants")
                        .executes(context -> GetEnchantsCommand.execute())
                        .then(
                                RequiredArgumentBuilder.<S, Holder.Reference<Item>>argument(
                                                "item",
                                                ClientHolderReferenceArgumentType.registryEntry(
                                                        registries, Registries.ITEM))
                                        .executes(
                                                context ->
                                                        GetEnchantsCommand.execute(
                                                                ClientHolderReferenceArgumentType
                                                                        .getItem(
                                                                                context,
                                                                                "item")))));

        dispatcher.register(
                LiteralArgumentBuilder.<S>literal("blacklistedenchants")
                        .then(
                                LiteralArgumentBuilder.<S>literal("add")
                                        .then(
                                                RequiredArgumentBuilder
                                                        .<S, Holder.Reference<Enchantment>>argument(
                                                                "enchantmentId",
                                                                ClientHolderReferenceArgumentType
                                                                        .registryEntry(
                                                                                registries,
                                                                                Registries
                                                                                        .ENCHANTMENT))
                                                        .executes(
                                                                context ->
                                                                        BlacklistedEnchantsCommand
                                                                                .executeAdd(
                                                                                        ClientHolderReferenceArgumentType
                                                                                                .getEnchantment(
                                                                                                        context,
                                                                                                        "enchantmentId")))))
                        .then(
                                LiteralArgumentBuilder.<S>literal("remove")
                                        .then(
                                                RequiredArgumentBuilder
                                                        .<S, Holder.Reference<Enchantment>>argument(
                                                                "enchantmentId",
                                                                ClientHolderReferenceArgumentType
                                                                        .registryEntry(
                                                                                registries,
                                                                                Registries
                                                                                        .ENCHANTMENT))
                                                        .executes(
                                                                context ->
                                                                        BlacklistedEnchantsCommand
                                                                                .executeRemove(
                                                                                        ClientHolderReferenceArgumentType
                                                                                                .getEnchantment(
                                                                                                        context,
                                                                                                        "enchantmentId")))))
                        .then(
                                LiteralArgumentBuilder.<S>literal("query")
                                        .executes(
                                                context ->
                                                        BlacklistedEnchantsCommand
                                                                .executeQuery())));

        WaypointsCommand.register(dispatcher);

        dispatcher.register(
                LiteralArgumentBuilder.<S>literal("fullbright")
                        .then(
                                RequiredArgumentBuilder.<S, Float>argument(
                                                "amount", FloatArgumentType.floatArg(-1, 1))
                                        .executes(
                                                context ->
                                                        setFullbright(
                                                                FloatArgumentType.getFloat(
                                                                        context, "amount")))));
    }

    private static HolderLookup.@Nullable Provider clientRegistries() {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            return minecraft.level.registryAccess();
        }
        return minecraft.getConnection() != null
                ? minecraft.getConnection().registryAccess()
                : null;
    }

    private static int setFullbright(final float amount) {
        ConfigUtils.getConfig().qualityOfLifeConfig.fullbright = amount;
        ConfigUtils.saveConfig();

        ChatFeedback.success("Fullbright set to %s.".formatted(formatFullbright(amount)));

        return 1;
    }

    static String formatFullbright(final float amount) {
        return new BigDecimal(Float.toString(amount)).stripTrailingZeros().toPlainString();
    }
}
