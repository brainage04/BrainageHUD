package io.github.brainage04.brainagehud.forge1710;

import io.github.brainage04.brainagehud.legacy.Fishing;
import io.github.brainage04.brainagehud.legacy.HudFrame;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.gui.GuiPlayerInfo;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAmbientCreature;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition$MovingObjectType;
import net.minecraft.util.StatCollector;
import net.minecraft.world.EnumSkyBlock;

import java.util.Locale;

import static net.minecraft.util.MathHelper.floor_double;

final class Observations {
    private String worldId;
    private float[] lightTable, original;
    private float applied;

    void update(Minecraft mc, HudFrame frame, float fullbright) {
        EntityClientPlayerMP player = mc.thePlayer;
        GameSettings keys = mc.gameSettings;
        WorldClient world = mc.theWorld;
        if (worldId == null) {
            if (mc.isSingleplayer()) {
                worldId = "singleplayer/" + mc.getIntegratedServer().getFolderName();
            } else {
                String address = mc.getCurrentServerData() == null
                        ? mc.getNetHandler().getNetworkManager().getRemoteAddress().toString()
                        : mc.getCurrentServerData().serverIP;
                worldId = "server/" + address.toLowerCase(Locale.ROOT);
            }
        }
        lighting(world.provider.lightBrightnessTable, fullbright);
        frame.clearLists();
        frame.world = worldId;
        frame.dimension = player.dimension;
        frame.x = player.posX;
        // In 1.7 the local player's posY is at the camera rather than at the feet.
        frame.y = player.boundingBox.minY;
        frame.z = player.posZ;
        frame.eyeY = player.posY;
        frame.dx = player.posX - player.prevPosX;
        frame.dy = player.posY - player.prevPosY;
        frame.dz = player.posZ - player.prevPosZ;
        frame.yaw = player.rotationYaw;
        frame.pitch = player.rotationPitch;
        frame.fov = keys.fovSetting;
        frame.sprinting = player.isSprinting();
        frame.sneaking = player.isSneaking();
        frame.moving = player.movementInput.moveForward != 0 || player.movementInput.moveStrafe != 0;
        frame.sprintKey = keys.keyBindSprint.getIsKeyPressed();
        frame.sneakKey = keys.keyBindSneak.getIsKeyPressed();
        frame.forward = keys.keyBindForward.getIsKeyPressed();
        frame.left = keys.keyBindLeft.getIsKeyPressed();
        frame.back = keys.keyBindBack.getIsKeyPressed();
        frame.right = keys.keyBindRight.getIsKeyPressed();
        frame.jump = keys.keyBindJump.getIsKeyPressed();
        frame.attack = keys.keyBindAttack.getIsKeyPressed();
        frame.use = keys.keyBindUseItem.getIsKeyPressed();
        int x = floor_double(frame.x), y = floor_double(frame.y), z = floor_double(frame.z);
        frame.skyLight = world.getSavedLightValue(EnumSkyBlock.Sky, x, y, z);
        frame.blockLight = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z);
        frame.biome = world.getBiomeGenForCoords(x, z).biomeName;
        frame.sectionStats = mc.renderGlobal.getDebugInfoRenders();
        frame.entityStats = mc.renderGlobal.getDebugInfoEntities();
        frame.fps = 0;
        for (int i = 0; i < mc.debug.length() && Character.isDigit(mc.debug.charAt(i)); i++) {
            frame.fps = frame.fps * 10 + mc.debug.charAt(i) - '0';
        }
        frame.ping = mc.isSingleplayer() ? 0 : -1;
        for (Object entry : mc.getNetHandler().playerInfoList) {
            GuiPlayerInfo info = (GuiPlayerInfo) entry;
            if (info.name.equals(player.getCommandSenderName())) {
                frame.ping = info.responseTime;
                break;
            }
        }
        for (Object entity : world.loadedEntityList) {
            if (entity instanceof IMob) frame.entity("Monsters");
            else if (entity instanceof EntityWaterMob) frame.entity("Water Creatures");
            else if (entity instanceof EntityAmbientCreature) frame.entity("Ambient");
            else if (entity instanceof EntityAnimal) frame.entity("Creatures");
            else frame.entity("Others");
        }
        for (Object value : player.getActivePotionEffects()) {
            PotionEffect effect = (PotionEffect) value;
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            String name = StatCollector.translateToLocal(potion.getName());
            frame.effect(name, effect.getAmplifier(), effect.getIsPotionDurationMax() ? -1 : effect.getDuration(),
                    potion.hasStatusIcon() ? potion.getStatusIconIndex() : -1);
        }
        inventory(player, frame);
        target(mc.objectMouseOver, world, frame);
        if (player.fishEntity != null) fishing(player, world, frame);
    }

    private static void inventory(EntityClientPlayerMP player, HudFrame frame) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null) continue;
            Item item = stack.getItem();
            String projectile = item == Items.arrow ? "Arrows" : item == Items.snowball ? "Snowballs"
                    : item == Items.egg ? "Eggs" : item == Items.ender_pearl ? "Ender Pearls" : null;
            frame.slot(stack.getDisplayName(), stack.stackSize, item instanceof ItemFood, projectile, stack);
        }
        for (int i = player.inventory.armorInventory.length - 1; i >= 0; i--) {
            ItemStack stack = player.inventory.armorInventory[i];
            if (stack == null) continue;
            frame.slot(stack.getDisplayName(), stack.stackSize, false, null, stack);
            equipment(stack, false, frame);
        }
        ItemStack held = player.getHeldItem();
        frame.heldName = held == null ? null : held.getDisplayName();
        frame.farmingTool = held != null && held.getItem() instanceof ItemHoe;
        if (held != null) {
            equipment(held, true, frame);
            Enchants.observe(held, frame);
        }
    }

    static String inventoryStats(EntityClientPlayerMP player) {
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (stack == null) continue;
            String where;
            switch (i - player.inventory.mainInventory.length) {
                case 0: where = "Feet"; break;
                case 1: where = "Legs"; break;
                case 2: where = "Chest"; break;
                case 3: where = "Head"; break;
                default: where = "Slot " + i;
            }
            rows.append('\n').append(where).append(": ").append(stack.stackSize)
                    .append(" × ").append(stack.getDisplayName());
            if (stack.hasTagCompound()) rows.append(' ').append(stack.getTagCompound());
        }
        return rows.length() == 0 ? "Your inventory is empty." : "Inventory stats:" + rows;
    }

    private static void equipment(ItemStack stack, boolean main, HudFrame frame) {
        if (stack != null) frame.equipment(stack, stack.getDisplayName(), stack.getCurrentDurability(),
                stack.getMaxDurability(), main);
    }

    private static void target(MovingObjectPosition hit, WorldClient world, HudFrame frame) {
        if (hit == null || hit.typeOfHit == MovingObjectPosition$MovingObjectType.MISS) return;
        double x = hit.hitVec.xCoord - frame.x, y = hit.hitVec.yCoord - frame.eyeY, z = hit.hitVec.zCoord - frame.z;
        double distance = Math.sqrt(x * x + y * y + z * z);
        Entity entity = hit.entityHit;
        if (entity != null) {
            frame.target(entity.getCommandSenderName(), floor_double(entity.posX), floor_double(entity.boundingBox.minY),
                    floor_double(entity.posZ), distance);
        } else {
            String name = world.getBlock(hit.blockX, hit.blockY, hit.blockZ).getLocalizedName();
            frame.target(name, hit.blockX, hit.blockY, hit.blockZ, distance);
        }
    }

    private static void fishing(EntityClientPlayerMP player, WorldClient world, HudFrame frame) {
        Entity hook = player.fishEntity;
        if (!world.isAABBInMaterial(hook.boundingBox, Material.water)) {
            frame.fishing.add("Bobber: not in water");
            return;
        }
        boolean open = Fishing.openWater(floor_double(hook.posX), floor_double(hook.boundingBox.minY), floor_double(hook.posZ),
                (x, y, z) -> {
                    Block block = world.getBlock(x, y, z);
                    if (block == Blocks.air || block == Blocks.waterlily) return Fishing.Layer.CLEAR;
                    if ((block == Blocks.water || block == Blocks.flowing_water) && world.getBlockMetadata(x, y, z) == 0)
                        return Fishing.Layer.SOURCE;
                    return Fishing.Layer.BLOCKED;
                });
        Fishing.catchInfo(frame, open,
                EnchantmentHelper.getEnchantmentLevel(Enchantment.luckOfTheSea.effectId, player.getHeldItem()),
                EnchantmentHelper.getEnchantmentLevel(Enchantment.lure.effectId, player.getHeldItem()));
    }

    private void lighting(float[] table, float amount) {
        if (lightTable != table || amount == 0) restoreLight();
        if (amount == 0 || applied == amount) return;
        if (lightTable == null) {
            lightTable = table;
            original = table.clone();
        }
        for (int i = 0; i < 16; i++) {
            float darkness = 1 - i / 15f;
            table[i] = (1 - darkness) / (darkness * 3 + 1) * (1 - amount) + amount;
        }
        applied = amount;
    }

    private void restoreLight() {
        if (lightTable != null) {
            System.arraycopy(original, 0, lightTable, 0, original.length);
            lightTable = original = null;
            applied = 0;
        }
    }

    void disconnect() {
        worldId = null;
        restoreLight();
    }
}
