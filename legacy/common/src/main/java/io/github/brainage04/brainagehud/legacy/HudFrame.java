package io.github.brainage04.brainagehud.legacy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** Client tick observations, in world coordinates and scaled GUI units, not simulated game state. */
public final class HudFrame {
    public double x, y, z, dx, dy, dz, eyeY;
    public float yaw, pitch, fov;
    public int skyLight, blockLight, fps, dimension;
    public int ping = -1;
    public double gpuUsage = -1, gpuFrameTime = -1;
    /** Resolve native slot metadata only when Inventory Stats is invoked. */
    public Supplier<String> inventoryStats;
    public String biome, sectionStats, entityStats, world, heldName;
    public boolean moving, sprinting, sneaking, sprintKey, sneakKey, farmingTool;
    public boolean forward, left, back, right, jump, attack, use;
    public final List<String> fishing = new ArrayList<>();
    Map<String, Count> inventory = new LinkedHashMap<>();
    Map<String, Count> previousInventory = new LinkedHashMap<>();
    final Map<String, Integer> entities = new LinkedHashMap<>();
    final List<Equipment> equipment = new ArrayList<>();
    final List<Effect> effects = new ArrayList<>();
    final Map<String, Integer> enchants = new LinkedHashMap<>();
    final Map<String, Integer> available = new LinkedHashMap<>();
    final Map<String, String> enchantNames = new LinkedHashMap<>();
    String target;
    int targetX, targetY, targetZ;
    double distance;

    /** Called before collecting a new snapshot so disappeared stacks, effects and targets go away. */
    public void clearLists() {
        target = null;
        fishing.clear();
        // The item log compares two consecutive snapshots. Swap buffers instead of copying every slot.
        Map<String, Count> reuse = previousInventory;
        previousInventory = inventory;
        inventory = reuse;
        inventory.clear();
        entities.clear();
        equipment.clear();
        effects.clear();
        enchants.clear();
        available.clear();
        enchantNames.clear();
    }

    public void target(String name, int x, int y, int z, double distance) {
        target = name;
        targetX = x;
        targetY = y;
        targetZ = z;
        this.distance = distance;
    }

    public void slot(String name, int count, boolean food, String projectile, Object stack) {
        Count item = inventory.get(name);
        if (item == null) {
            item = new Count(food, projectile, stack);
            inventory.put(name, item);
        }
        item.total += count;
        item.slots.add(count);
    }

    public void equipment(Object stack, String name, int damage, int maxDamage, boolean mainHand) {
        equipment.add(new Equipment(stack, name, damage, maxDamage, mainHand));
    }

    public void effect(String name, int amplifier, int ticks, int textureIndex) {
        if (amplifier >= 1 && amplifier <= 9) name += " " + HudLayout.level(amplifier + 1);
        effects.add(new Effect(name, ticks, textureIndex));
    }

    public void enchant(String id, String name, int level, int maxLevel) {
        enchants.put(id, level);
        availableEnchant(id, name, maxLevel);
    }

    public void availableEnchant(String id, String name, int maxLevel) {
        available.put(id, maxLevel);
        enchantNames.put(id, name);
    }

    public void entity(String category) {
        entities.merge(category, 1, Integer::sum);
    }

    static final class Count {
        final boolean food;
        final String projectile;
        final Object stack;
        final List<Integer> slots = new ArrayList<>(1);
        int total;

        Count(boolean food, String projectile, Object stack) {
            this.food = food;
            this.projectile = projectile;
            this.stack = stack;
        }
    }

    static final class Equipment {
        final Object stack;
        final String name;
        final int damage, maxDamage;
        final boolean mainHand;

        Equipment(Object stack, String name, int damage, int maxDamage, boolean mainHand) {
            this.stack = stack;
            this.name = name;
            this.damage = damage;
            this.maxDamage = maxDamage;
            this.mainHand = mainHand;
        }
    }

    static final class Effect {
        final String name;
        final int ticks, textureIndex;

        Effect(String name, int ticks, int textureIndex) {
            this.name = name;
            this.ticks = ticks;
            this.textureIndex = textureIndex;
        }
    }
}
