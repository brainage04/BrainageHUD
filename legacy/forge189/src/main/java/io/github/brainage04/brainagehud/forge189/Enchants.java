package io.github.brainage04.brainagehud.forge189;

import io.github.brainage04.brainagehud.legacy.HudFrame;
import io.github.brainage04.brainagehud.legacy.LegacyHud;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

final class Enchants {
    private static final Map<Enchantment, String> IDS = new IdentityHashMap<>();
    private static final List<Enchantment> ALL = new ArrayList<>();
    static {
        for (ResourceLocation key : Enchantment.func_181077_c()) {
            String id = key.toString();
            Enchantment enchantment = Enchantment.getEnchantmentByLocation(id);
            IDS.put(enchantment, id);
            ALL.add(enchantment);
        }
        ALL.sort(Comparator.comparingInt(e -> e.effectId));
    }

    private static String name(Enchantment e) {
        return StatCollector.translateToLocal(e.getName());
    }

    private static String levelName(Enchantment e, int level) {
        return level == 1 && e.getMaxLevel() == 1 ? name(e) : e.getTranslatedName(level);
    }

    private static boolean incompatible(Enchantment a, Enchantment b) {
        return !a.canApplyTogether(b) || !b.canApplyTogether(a);
    }

    private static boolean applies(Enchantment e, ItemStack stack) {
        return stack.getItem() == Items.book || stack.getItem() == Items.enchanted_book || e.canApply(stack);
    }

    static void observe(ItemStack stack, HudFrame frame) {
        Map<Integer, Integer> present = EnchantmentHelper.getEnchantments(stack);
        outer: for (Enchantment e : ALL) {
            Integer level = present.get(e.effectId);
            if (level != null) {
                frame.enchant(IDS.get(e), name(e), level, e.getMaxLevel());
            } else if (applies(e, stack)) {
                for (int other : present.keySet()) {
                    Enchantment existing = Enchantment.getEnchantmentById(other);
                    if (existing != null && incompatible(e, existing)) continue outer;
                }
                frame.availableEnchant(IDS.get(e), name(e), e.getMaxLevel());
            }
        }
    }

    static void appendPresent(StringBuilder rows, ItemStack stack) {
        String separator = " ";
        for (Map.Entry<Integer, Integer> entry : EnchantmentHelper.getEnchantments(stack).entrySet()) {
            Enchantment e = Enchantment.getEnchantmentById(entry.getKey());
            if (e == null) continue;
            rows.append(separator).append(levelName(e, entry.getValue()));
            separator = ", ";
        }
    }

    static void highlight(ItemStack stack, List<String> lines) {
        if (stack == null || !stack.hasTagCompound()) return;
        for (Map.Entry<Integer, Integer> entry : EnchantmentHelper.getEnchantments(stack).entrySet()) {
            Enchantment e = Enchantment.getEnchantmentById(entry.getKey());
            if (e == null || entry.getValue() != e.getMaxLevel()) continue;
            String text = e.getTranslatedName(entry.getValue());
            for (int i = 1; i < lines.size(); i++) {
                String line = lines.get(i);
                if (!text.equals(EnumChatFormatting.getTextWithoutFormattingCodes(line))) continue;
                // Insert after any colour prefix (a colour code resets bold), skipping the item's own name.
                int first = 0;
                while (first + 1 < line.length() && line.charAt(first) == '§') first += 2;
                lines.set(i, line.substring(0, first) + "§l" + line.substring(first) + "§r");
                break;
            }
        }
    }

    static String list(LegacyHud hud, ItemStack held, String[] args) {
        if (args.length > 1) return "Usage: /getenchants [item]";
        if (args.length == 1) {
            Item item = Item.getByNameOrId(args[0]);
            if (item == null) return "Unknown item: " + args[0];
            held = new ItemStack(item);
        }
        if (held == null) return "Hold an item or use /getenchants <item>.";
        Map<Integer, Integer> present = EnchantmentHelper.getEnchantments(held);
        List<List<Enchantment>> groups = new ArrayList<>();
        outer: for (Enchantment e : ALL) {
            if (!applies(e, held) || hud.blacklisted(IDS.get(e))) continue;
            for (List<Enchantment> group : groups) {
                if (group.stream().allMatch(other -> incompatible(e, other))) {
                    group.add(e);
                    continue outer;
                }
            }
            List<Enchantment> group = new ArrayList<>();
            group.add(e);
            groups.add(group);
        }
        StringJoiner result = new StringJoiner(", ");
        for (List<Enchantment> group : groups) {
            StringJoiner alternatives = new StringJoiner(" / ");
            for (Enchantment e : group) {
                String max = levelName(e, e.getMaxLevel());
                Integer level = present.get(e.effectId);
                if (level != null) max += level == e.getMaxLevel() ? " (maxed)" : " (have " + level + ")";
                alternatives.add(max);
            }
            result.add(alternatives.toString());
        }
        return held.getDisplayName() + ": " + result.setEmptyValue("No enchantments");
    }

    private static String query(String[] args, int start) {
        return String.join(" ", Arrays.asList(args).subList(start, args.length)).replace("\"", "").trim().toLowerCase(Locale.ROOT);
    }

    private static Enchantment exact(String query) {
        for (Enchantment e : ALL) {
            String id = IDS.get(e);
            if (id.equals(query) || id.substring(id.indexOf(':') + 1).equals(query) || name(e).equalsIgnoreCase(query)) return e;
        }
        return null;
    }

    static String blacklist(LegacyHud hud, String[] args) {
        if (args.length >= 2 && (args[0].equalsIgnoreCase("add") || args[0].equalsIgnoreCase("remove"))) {
            String query = query(args, 1);
            Enchantment e = exact(query);
            if (e == null && !hud.blacklisted(query)) return "Unknown enchantment: " + query;
            args = new String[]{args[0], e == null ? query : IDS.get(e)};
        }
        return hud.command("blacklistedenchants", args);
    }

    static List<String> suggestions(LegacyHud hud, boolean remove) {
        List<String> ids = new ArrayList<>();
        if (remove) hud.blacklistedIds().forEach(ids::add);
        else for (Enchantment e : ALL) if (!hud.blacklisted(IDS.get(e))) ids.add(IDS.get(e));
        return ids;
    }

    static String info(String[] args) {
        String query = query(args, 0);
        if (query.isEmpty()) return "Usage: /getenchantinfo <enchantment>";
        Enchantment match = exact(query);
        if (match != null) return describe(match);
        StringJoiner matches = new StringJoiner(", ");
        int count = 0;
        for (Enchantment e : ALL) {
            if (!name(e).toLowerCase(Locale.ROOT).contains(query) && !IDS.get(e).contains(query)) continue;
            matches.add(name(e) + " (" + IDS.get(e) + ")");
            match = e;
            count++;
        }
        return count == 1 ? describe(match) : matches.setEmptyValue("Unknown enchantment: " + query).toString();
    }

    private static String describe(Enchantment enchantment) {
        StringJoiner conflicts = new StringJoiner(", ");
        for (Enchantment e : ALL) {
            if (e != enchantment && incompatible(e, enchantment)) conflicts.add(name(e));
        }
        StringJoiner items = new StringJoiner(", ");
        for (Item item : Item.itemRegistry) {
            ItemStack stack = new ItemStack(item);
            if (applies(enchantment, stack)) items.add(stack.getDisplayName());
        }
        return name(enchantment) + " (" + IDS.get(enchantment) + ") — max level " + enchantment.getMaxLevel()
                + "\nConflicts: " + conflicts.setEmptyValue("None") + "\nItems: " + items.setEmptyValue("None");
    }
}
