package io.github.brainage04.brainagehud.forge1710;

import io.github.brainage04.brainagehud.legacy.HudFrame;
import io.github.brainage04.brainagehud.legacy.LegacyHud;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

final class Enchants {
    // 1.7.10 has only numeric enchantment IDs. Use the modern names for portable blacklists.
    private static final String[] IDS = new String[Enchantment.enchantmentsList.length];
    static {
        register(0, "protection", "fire_protection", "feather_falling", "blast_protection",
                "projectile_protection", "respiration", "aqua_affinity", "thorns");
        register(16, "sharpness", "smite", "bane_of_arthropods", "knockback", "fire_aspect", "looting");
        register(32, "efficiency", "silk_touch", "unbreaking", "fortune");
        register(48, "power", "punch", "flame", "infinity");
        register(61, "luck_of_the_sea", "lure");
    }

    private static void register(int start, String... names) {
        for (String name : names) IDS[start++] = "minecraft:" + name;
    }

    private static String id(Enchantment enchantment) {
        String id = IDS[enchantment.effectId];
        return id == null ? enchantment.getName() : id;
    }

    private static String name(Enchantment enchantment) {
        return StatCollector.translateToLocal(enchantment.getName());
    }

    private static boolean incompatible(Enchantment a, Enchantment b) {
        return !a.canApplyTogether(b) || !b.canApplyTogether(a);
    }

    private static boolean applies(Enchantment enchantment, ItemStack stack) {
        return stack.getItem() == Items.book || stack.getItem() == Items.enchanted_book || enchantment.canApply(stack);
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, Integer> present(ItemStack stack) {
        return EnchantmentHelper.getEnchantments(stack);
    }

    static void observe(ItemStack stack, HudFrame frame) {
        Map<Integer, Integer> present = present(stack);
        outer: for (Enchantment e : Enchantment.enchantmentsList) {
            if (e == null) continue;
            Integer level = present.get(e.effectId);
            if (level != null) {
                frame.enchant(id(e), name(e), level, e.getMaxLevel());
            } else if (applies(e, stack)) {
                for (int other : present.keySet()) {
                    Enchantment existing = byNumber(other);
                    if (existing != null && incompatible(e, existing)) continue outer;
                }
                frame.availableEnchant(id(e), name(e), e.getMaxLevel());
            }
        }
    }

    private static Enchantment byNumber(int number) {
        return number >= 0 && number < Enchantment.enchantmentsList.length ? Enchantment.enchantmentsList[number] : null;
    }

    static void highlight(ItemStack stack, List<String> lines) {
        if (!stack.hasTagCompound()) return;
        for (Map.Entry<Integer, Integer> entry : present(stack).entrySet()) {
            Enchantment enchantment = byNumber(entry.getKey());
            if (enchantment == null || entry.getValue() < enchantment.getMaxLevel()) continue;
            String text = enchantment.getTranslatedName(entry.getValue());
            int index = lines.indexOf(text);
            if (index > 0) lines.set(index, "\u00a7l" + text + "\u00a7r");
        }
    }

    static String list(LegacyHud hud, ItemStack held, String[] args) {
        if (args.length > 1) return "Usage: /getenchants [item]";
        if (args.length == 1) {
            Item item = (Item) Item.itemRegistry.getObject(args[0]);
            if (item == null) return "Unknown item: " + args[0];
            held = new ItemStack(item);
        }
        if (held == null) return "Hold an item or use /getenchants <item>.";
        List<List<Enchantment>> choices = new ArrayList<>();
        outer: for (Enchantment e : Enchantment.enchantmentsList) {
            if (e == null || !applies(e, held) || hud.blacklisted(id(e))) continue;
            for (List<Enchantment> group : choices) {
                if (group.stream().allMatch(other -> incompatible(e, other))) {
                    group.add(e);
                    continue outer;
                }
            }
            List<Enchantment> group = new ArrayList<>();
            group.add(e);
            choices.add(group);
        }
        StringJoiner result = new StringJoiner(", ");
        for (List<Enchantment> group : choices) {
            StringJoiner alternatives = new StringJoiner(" / ");
            for (Enchantment e : group) alternatives.add(e.getTranslatedName(e.getMaxLevel()));
            result.add(alternatives.toString());
        }
        return held.getDisplayName() + ": " + result.setEmptyValue("No enchantments");
    }

    static String info(String[] args) {
        String query = String.join(" ", args).replace("\"", "").trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) return "Usage: /getenchantinfo <enchantment>";
        StringJoiner matches = new StringJoiner(", ");
        for (Enchantment e : Enchantment.enchantmentsList) {
            if (e == null) continue;
            String name = name(e).toLowerCase(Locale.ROOT);
            String id = id(e);
            if (id.equals(query) || id.equals("minecraft:" + query) || name.equals(query)) return describe(e);
            if (name.contains(query) || id.contains(query)) matches.add(name(e));
        }
        return matches.setEmptyValue("Unknown enchantment: " + query).toString();
    }

    private static String describe(Enchantment enchantment) {
        StringJoiner conflicts = new StringJoiner(", ");
        for (Enchantment e : Enchantment.enchantmentsList) {
            if (e != null && e != enchantment && incompatible(e, enchantment)) conflicts.add(name(e));
        }
        StringJoiner items = new StringJoiner(", ");
        for (Object item : Item.itemRegistry) {
            ItemStack stack = new ItemStack((Item) item);
            if (applies(enchantment, stack)) items.add(stack.getDisplayName());
        }
        return name(enchantment) + " (" + id(enchantment) + ") — max level " + enchantment.getMaxLevel()
                + "\nConflicts: " + conflicts.setEmptyValue("None") + "\nItems: " + items.setEmptyValue("None");
    }
}
