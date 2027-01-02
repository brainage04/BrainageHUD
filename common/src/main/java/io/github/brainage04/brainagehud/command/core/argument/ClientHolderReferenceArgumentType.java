package io.github.brainage04.brainagehud.command.core.argument;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import com.mojang.brigadier.exceptions.Dynamic3CommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import org.jetbrains.annotations.Nullable;

public class ClientHolderReferenceArgumentType<T> implements ArgumentType<Holder.Reference<T>> {
    public static final Dynamic2CommandExceptionType NOT_FOUND_EXCEPTION =
            new Dynamic2CommandExceptionType(
                    (element, type) ->
                            Component.translatable("argument.resource.not_found", element, type));
    public static final Dynamic3CommandExceptionType INVALID_TYPE_EXCEPTION =
            new Dynamic3CommandExceptionType(
                    (element, type, expectedType) ->
                            Component.translatable(
                                    "argument.resource.invalid_type", element, type, expectedType));

    private final ResourceKey<? extends Registry<T>> registryRef;
    private final Supplier<HolderLookup.@Nullable Provider> registries;

    public ClientHolderReferenceArgumentType(
            final Supplier<HolderLookup.@Nullable Provider> registries,
            final ResourceKey<? extends Registry<T>> registryRef) {
        this.registryRef = registryRef;
        this.registries = registries;
    }

    public static <T> ClientHolderReferenceArgumentType<T> registryEntry(
            final Supplier<HolderLookup.@Nullable Provider> registries,
            final ResourceKey<? extends Registry<T>> registryRef) {
        return new ClientHolderReferenceArgumentType<>(registries, registryRef);
    }

    public static <S, T> Holder.Reference<T> getHolder(
            final CommandContext<S> context,
            final String name,
            final ResourceKey<Registry<T>> registryRef)
            throws CommandSyntaxException {
        @SuppressWarnings("unchecked")
        final Holder.Reference<T> reference = context.getArgument(name, Holder.Reference.class);
        final ResourceKey<T> registryKey = reference.key();
        if (registryKey.isFor(registryRef)) {
            return reference;
        } else {
            throw INVALID_TYPE_EXCEPTION.create(
                    registryKey.identifier(), registryKey.registry(), registryRef.identifier());
        }
    }

    public static <S> Holder.Reference<Enchantment> getEnchantment(
            final CommandContext<S> context, final String name) throws CommandSyntaxException {
        return getHolder(context, name, Registries.ENCHANTMENT);
    }

    public static <S> Holder.Reference<Item> getItem(
            final CommandContext<S> context, final String name) throws CommandSyntaxException {
        return getHolder(context, name, Registries.ITEM);
    }

    @Override
    public Holder.Reference<T> parse(final StringReader stringReader)
            throws CommandSyntaxException {
        final Identifier identifier = Identifier.read(stringReader);
        final ResourceKey<T> registryKey = ResourceKey.create(this.registryRef, identifier);
        final HolderLookup.RegistryLookup<T> lookup = this.lookup();
        if (lookup == null) {
            throw NOT_FOUND_EXCEPTION.createWithContext(
                    stringReader, identifier, this.registryRef.identifier());
        }
        return lookup.get(registryKey)
                .orElseThrow(
                        () ->
                                NOT_FOUND_EXCEPTION.createWithContext(
                                        stringReader, identifier, this.registryRef.identifier()));
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(
            final CommandContext<S> context, final SuggestionsBuilder builder) {
        final HolderLookup.RegistryLookup<T> lookup = this.lookup();
        if (lookup == null) {
            return Suggestions.empty();
        }
        return SuggestionContext.suggestResource(
                lookup.listElementIds().map(ResourceKey::identifier), builder);
    }

    private HolderLookup.@Nullable RegistryLookup<T> lookup() {
        final HolderLookup.Provider provider = this.registries.get();
        return provider == null ? null : provider.lookup(this.registryRef).orElse(null);
    }
}
