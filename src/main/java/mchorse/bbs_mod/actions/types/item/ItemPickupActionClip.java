package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.IdentityHashMap;
import java.util.Map;

public class ItemPickupActionClip extends ItemActionClip
{
    private static final double PICKUP_RADIUS = 1.25D;
    private static final double PICKUP_RADIUS_SQUARED = PICKUP_RADIUS * PICKUP_RADIUS;
    private static final Map<ItemEntity, PendingPickup> PENDING_PICKUPS = new IdentityHashMap<>();

    public final ValueDouble posX = new ValueDouble("x", 0D);
    public final ValueDouble posY = new ValueDouble("y", 0D);
    public final ValueDouble posZ = new ValueDouble("z", 0D);
    public final ValueBoolean relative = new ValueBoolean("relative", false);

    public ItemPickupActionClip()
    {
        super();

        this.add(this.posX);
        this.add(this.posY);
        this.add(this.posZ);
        this.add(this.relative);
    }

    public static void remember(ItemEntity entity)
    {
        if (!entity.getWorld().isClient)
        {
            PENDING_PICKUPS.put(entity, new PendingPickup(entity.getStack().copy(), entity.getPos()));
        }
    }

    public static void forget(ItemEntity entity)
    {
        PENDING_PICKUPS.remove(entity);
    }

    public static ItemPickupActionClip fromItemEntity(ItemEntity entity)
    {
        PendingPickup pickup = PENDING_PICKUPS.get(entity);
        Vec3d pos = pickup == null ? entity.getPos() : pickup.pos;
        ItemStack stack = pickup == null ? entity.getStack().copy() : pickup.stack.copy();

        if (pickup != null && !stack.isEmpty())
        {
            int remaining = entity.getStack().isEmpty() ? 0 : entity.getStack().getCount();
            int pickedUp = Math.max(0, pickup.stack.getCount() - remaining);

            if (pickedUp > 0)
            {
                stack.setCount(pickedUp);
            }
        }

        ItemPickupActionClip clip = new ItemPickupActionClip();

        clip.posX.set(pos.x);
        clip.posY.set(pos.y);
        clip.posZ.set(pos.z);
        clip.itemStack.set(stack);

        return clip;
    }

    public void shift(double dx, double dy, double dz)
    {
        this.posX.set(this.posX.get() + dx);
        this.posY.set(this.posY.get() + dy);
        this.posZ.set(this.posZ.get() + dz);
    }

    @Override
    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        this.applyPositionRotation(player, replay, tick);

        LivingEntity picker = actor == null ? player : actor;
        double x = this.relative.get() ? this.posX.get() + picker.getX() : this.posX.get();
        double y = this.relative.get() ? this.posY.get() + picker.getY() : this.posY.get();
        double z = this.relative.get() ? this.posZ.get() + picker.getZ() : this.posZ.get();
        Box box = new Box(
            x - PICKUP_RADIUS, y - PICKUP_RADIUS, z - PICKUP_RADIUS,
            x + PICKUP_RADIUS, y + PICKUP_RADIUS, z + PICKUP_RADIUS
        );
        ItemEntity item = this.findMatchingItem(player, picker, film, replay, box, x, y, z);

        if (item == null)
        {
            return;
        }

        int pickedUp = this.itemStack.get().isEmpty() ? item.getStack().getCount() : Math.min(this.itemStack.get().getCount(), item.getStack().getCount());

        if (pickedUp <= 0)
        {
            return;
        }

        ItemStack pickedStack = item.getStack().copy();

        pickedStack.setCount(pickedUp);

        int accepted = this.givePickedStack(picker, pickedStack);

        if (accepted <= 0)
        {
            return;
        }

        this.sendPickupAnimation(player.getServerWorld(), item, picker, accepted);
        this.consumeItem(item, accepted);
    }

    private int givePickedStack(LivingEntity picker, ItemStack pickedStack)
    {
        if (pickedStack.isEmpty())
        {
            return 0;
        }

        if (picker instanceof ServerPlayerEntity player)
        {
            ItemStack remaining = pickedStack.copy();
            int before = remaining.getCount();

            player.getInventory().insertStack(remaining);
            player.currentScreenHandler.sendContentUpdates();

            return before - remaining.getCount();
        }

        ItemStack hand = picker.getEquippedStack(EquipmentSlot.MAINHAND);

        if (hand.isEmpty())
        {
            picker.equipStack(EquipmentSlot.MAINHAND, pickedStack.copy());

            return pickedStack.getCount();
        }

        if (ItemStack.canCombine(hand, pickedStack) && hand.getCount() < hand.getMaxCount())
        {
            int accepted = Math.min(pickedStack.getCount(), hand.getMaxCount() - hand.getCount());

            hand.increment(accepted);
            picker.equipStack(EquipmentSlot.MAINHAND, hand);

            return accepted;
        }

        return 0;
    }

    private ItemEntity findMatchingItem(SuperFakePlayer player, LivingEntity picker, Film film, Replay replay, Box box, double x, double y, double z)
    {
        ItemStack expected = this.itemStack.get();
        ItemEntity closest = null;
        double bestDistance = Double.MAX_VALUE;

        for (Entity entity : player.getWorld().getOtherEntities(player, box, (entity) -> entity instanceof ItemEntity))
        {
            ItemEntity item = (ItemEntity) entity;

            if (item.isRemoved() || item.cannotPickup() || !this.matches(expected, item.getStack()) || !this.canPickerReachItem(picker, item))
            {
                continue;
            }

            if (isReplayItem(item) && !isReplayItem(item, film, replay))
            {
                continue;
            }

            if (picker instanceof SuperFakePlayer && !isReplayItem(item, film, replay))
            {
                continue;
            }

            double distance = item.squaredDistanceTo(x, y, z);

            if (distance < bestDistance)
            {
                bestDistance = distance;
                closest = item;
            }
        }

        return closest;
    }

    private boolean canPickerReachItem(LivingEntity picker, ItemEntity item)
    {
        if (picker == null || item == null || picker.getWorld() != item.getWorld())
        {
            return false;
        }

        Box pickupBox = picker.getBoundingBox().expand(PICKUP_RADIUS, 0.5D, PICKUP_RADIUS);

        return item.getBoundingBox().intersects(pickupBox) || picker.squaredDistanceTo(item) <= PICKUP_RADIUS_SQUARED;
    }

    private boolean matches(ItemStack expected, ItemStack actual)
    {
        return expected.isEmpty() || ItemStack.canCombine(expected, actual);
    }

    private void sendPickupAnimation(ServerWorld world, ItemEntity item, LivingEntity picker, int count)
    {
        world.getChunkManager().sendToOtherNearbyPlayers(item, new ItemPickupAnimationS2CPacket(item.getId(), picker.getId(), count));
    }

    private void consumeItem(ItemEntity item, int count)
    {
        if (count <= 0)
        {
            return;
        }

        ItemStack stack = item.getStack();

        if (stack.getCount() <= count)
        {
            item.discard();

            return;
        }

        stack.decrement(count);
        item.setStack(stack);
    }

    @Override
    protected Clip create()
    {
        return new ItemPickupActionClip();
    }

    private record PendingPickup(ItemStack stack, Vec3d pos)
    {}
}
