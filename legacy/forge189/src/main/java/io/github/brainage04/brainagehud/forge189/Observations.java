package io.github.brainage04.brainagehud.forge189;

import io.github.brainage04.brainagehud.legacy.Fishing;
import io.github.brainage04.brainagehud.legacy.HudFrame;
import java.util.Locale;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAmbientCreature;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.world.EnumSkyBlock;

final class Observations {
    private static final String[] ARMOUR = {"Feet", "Legs", "Chest", "Head"};
    private final BlockPos.MutableBlockPos waterPos = new BlockPos.MutableBlockPos();
    private String worldId;
    private float[] lightTable, original;
    private float applied;

    void update(Minecraft mc, HudFrame frame, float fullbright) {
        EntityPlayerSP player = mc.thePlayer;
        WorldClient world = mc.theWorld;
        GameSettings keys = mc.gameSettings;
        if (worldId == null) {
            if (mc.isIntegratedServerRunning()) {
                worldId = "singleplayer/" + mc.getIntegratedServer().getFolderName();
            } else {
                String address = mc.getCurrentServerData() == null
                        ? mc.getNetHandler().getNetworkManager().getRemoteAddress().toString()
                        : mc.getCurrentServerData().serverIP;
                worldId = "server/" + address.toLowerCase(Locale.ROOT);
            }
        }
        lighting(world.provider.getLightBrightnessTable(), fullbright);
        frame.clearLists();
        frame.world = worldId;
        frame.dimension = player.dimension;
        frame.x = player.posX;
        frame.y = player.posY;
        frame.z = player.posZ;
        frame.eyeY = player.posY + player.getEyeHeight();
        frame.dx = player.posX - player.prevPosX;
        frame.dy = player.posY - player.prevPosY;
        frame.dz = player.posZ - player.prevPosZ;
        frame.yaw = player.rotationYaw;
        frame.pitch = player.rotationPitch;
        frame.fov = keys.fovSetting;
        frame.sprinting = player.isSprinting();
        frame.sneaking = player.isSneaking();
        frame.moving = player.movementInput.moveForward != 0 || player.movementInput.moveStrafe != 0;
        frame.sprintKey = keys.keyBindSprint.isKeyDown();
        frame.sneakKey = keys.keyBindSneak.isKeyDown();
        frame.forward = keys.keyBindForward.isKeyDown();
        frame.left = keys.keyBindLeft.isKeyDown();
        frame.back = keys.keyBindBack.isKeyDown();
        frame.right = keys.keyBindRight.isKeyDown();
        frame.jump = keys.keyBindJump.isKeyDown();
        frame.attack = keys.keyBindAttack.isKeyDown();
        frame.use = keys.keyBindUseItem.isKeyDown();
        BlockPos pos = new BlockPos(player);
        frame.skyLight = world.getLightFor(EnumSkyBlock.SKY, pos);
        frame.blockLight = world.getLightFor(EnumSkyBlock.BLOCK, pos);
        frame.biome = world.getBiomeGenForCoords(pos).biomeName;
        frame.sectionStats = mc.renderGlobal.getDebugInfoRenders();
        frame.entityStats = mc.renderGlobal.getDebugInfoEntities();
        frame.fps = Minecraft.getDebugFPS();
        NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(player.getUniqueID());
        frame.ping = mc.isSingleplayer() ? 0 : info == null ? -1 : info.getResponseTime();
        for (Entity entity : world.loadedEntityList) {
            if (entity instanceof IMob) frame.entity("Monsters");
            else if (entity instanceof EntityWaterMob) frame.entity("Water Creatures");
            else if (entity instanceof EntityAmbientCreature) frame.entity("Ambient");
            else if (entity instanceof EntityAnimal) frame.entity("Creatures");
            else frame.entity("Others");
        }
        for (PotionEffect effect : player.getActivePotionEffects()) {
            Potion potion = Potion.potionTypes[effect.getPotionID()];
            String name = StatCollector.translateToLocal(potion.getName());
            frame.effect(name, effect.getAmplifier(), effect.getIsPotionDurationMax() ? -1 : effect.getDuration(),
                    potion.hasStatusIcon() ? potion.getStatusIconIndex() : -1);
        }
        inventory(player, frame);
        target(mc.objectMouseOver, world, frame);
        if (player.fishEntity != null) fishing(player, world, frame);
    }

    private static void inventory(EntityPlayerSP player, HudFrame frame) {
        InventoryPlayer inventory = player.inventory;
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack == null) continue;
            Item item = stack.getItem();
            String projectile = item == Items.arrow ? "Arrows" : item == Items.snowball ? "Snowballs"
                    : item == Items.egg ? "Eggs" : item == Items.ender_pearl ? "Ender Pearls" : null;
            frame.slot(stack.getDisplayName(), stack.stackSize, item instanceof ItemFood, projectile, stack);
        }
        for (int i = inventory.armorInventory.length - 1; i >= 0; i--) {
            ItemStack stack = inventory.armorInventory[i];
            if (stack != null) frame.equipment(stack, stack.getDisplayName(), stack.getItemDamage(), stack.getMaxDamage(), false);
        }
        ItemStack held = player.getHeldItem();
        frame.heldName = held == null ? null : held.getDisplayName();
        frame.farmingTool = held != null && held.getItem() instanceof ItemHoe;
        if (held != null) {
            frame.equipment(held, frame.heldName, held.getItemDamage(), held.getMaxDamage(), true);
            Enchants.observe(held, frame);
        }
    }

    static String inventoryStats(InventoryPlayer inventory) {
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < inventory.getSizeInventory(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack == null) continue;
            if (rows.length() == 0) rows.append("Inventory stats:");
            int armour = i - inventory.mainInventory.length;
            rows.append('\n').append(armour < 0 ? "Slot " + i : ARMOUR[armour]).append(": ")
                    .append(stack.stackSize).append(" × ").append(stack.getDisplayName());
            Enchants.appendPresent(rows, stack);
            rows.append(" (").append(Item.itemRegistry.getNameForObject(stack.getItem())).append(')');
            if (stack.getItemDamage() != 0) rows.append(" {Damage:").append(stack.getItemDamage()).append('}');
            if (stack.hasTagCompound()) rows.append(' ').append(stack.getTagCompound());
        }
        return rows.length() == 0 ? "Your inventory is empty." : rows.toString();
    }

    private static void target(MovingObjectPosition hit, WorldClient world, HudFrame frame) {
        if (hit == null || hit.hitVec == null || hit.typeOfHit == MovingObjectPosition.MovingObjectType.MISS) return;
        double x = hit.hitVec.xCoord - frame.x, y = hit.hitVec.yCoord - frame.eyeY, z = hit.hitVec.zCoord - frame.z;
        Entity entity = hit.entityHit;
        BlockPos pos = entity == null ? hit.getBlockPos() : entity.getPosition();
        String name = entity == null ? world.getBlockState(pos).getBlock().getLocalizedName() : entity.getName();
        frame.target(name, pos.getX(), pos.getY(), pos.getZ(), Math.sqrt(x * x + y * y + z * z));
    }

    private void fishing(EntityPlayerSP player, WorldClient world, HudFrame frame) {
        Entity hook = player.fishEntity;
        if (!world.isAABBInMaterial(hook.getEntityBoundingBox(), Material.water)) {
            frame.fishing.add("Bobber: not in water");
            return;
        }
        boolean open = Fishing.openWater(MathHelper.floor_double(hook.posX),
                MathHelper.floor_double(hook.getEntityBoundingBox().minY), MathHelper.floor_double(hook.posZ),
                (x, y, z) -> {
                    IBlockState state = world.getBlockState(waterPos.set(x, y, z));
                    Block block = state.getBlock();
                    if (block == Blocks.air || block == Blocks.waterlily) return Fishing.Layer.CLEAR;
                    if ((block == Blocks.water || block == Blocks.flowing_water) && block.getMetaFromState(state) == 0)
                        return Fishing.Layer.SOURCE;
                    return Fishing.Layer.BLOCKED;
                });
        Fishing.catchInfo(frame, open, EnchantmentHelper.getLuckOfSeaModifier(player), EnchantmentHelper.getLureModifier(player));
    }

    private void lighting(float[] table, float amount) {
        if (lightTable != table || amount == 0) restoreLight();
        if (amount == 0 || amount == applied) return;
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
        if (lightTable == null) return;
        System.arraycopy(original, 0, lightTable, 0, original.length);
        lightTable = original = null;
        applied = 0;
    }

    void disconnect() {
        worldId = null;
        restoreLight();
    }
}
