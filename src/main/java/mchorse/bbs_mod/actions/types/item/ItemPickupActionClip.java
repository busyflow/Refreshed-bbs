package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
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
    private static final double PICKUP_SEARCH_RADIUS = 1.5D;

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
        ItemStack expected = this.itemStack.get();

        if (expected.isEmpty())
        {
            return;
        }

        LivingEntity picker = actor == null ? player : actor;

        if (picker == null || picker.getWorld().isClient)
        {
            return;
        }

        ServerWorld world = (ServerWorld) picker.getWorld();
        Vec3d pickupPos = this.resolvePickupPosition(picker);
        ItemEntity item = this.findMatchingReplayItem(world, film, expected, pickupPos, picker.getPos());

        if (item == null)
        {
            return;
        }

        this.consumeItem(item, picker, expected.getCount());
    }

    protected Clip create()
    {
        return new ItemPickupActionClip();
    }

    private Vec3d resolvePickupPosition(LivingEntity picker)
    {
        double x = this.posX.get();
        double y = this.posY.get();
        double z = this.posZ.get();

        if (this.relative.get())
        {
            Vec3d pos = picker.getPos();

            x += pos.x;
            y += pos.y;
            z += pos.z;
        }

        return new Vec3d(x, y, z);
    }

    private ItemEntity findMatchingReplayItem(ServerWorld world, Film film, ItemStack expected, Vec3d pickupPos, Vec3d pickerPos)
    {
        Box box = new Box(
            pickupPos.x - PICKUP_SEARCH_RADIUS,
            pickupPos.y - PICKUP_SEARCH_RADIUS,
            pickupPos.z - PICKUP_SEARCH_RADIUS,
            pickupPos.x + PICKUP_SEARCH_RADIUS,
            pickupPos.y + PICKUP_SEARCH_RADIUS,
            pickupPos.z + PICKUP_SEARCH_RADIUS
        );
        ItemEntity closest = null;
        double closestScore = Double.MAX_VALUE;

        for (ItemEntity item : world.getEntitiesByClass(ItemEntity.class, box, (entity) -> this.matchesReplayItem(entity, film, expected)))
        {
            Vec3d pos = item.getPos();
            double score = pos.squaredDistanceTo(pickupPos) + pos.squaredDistanceTo(pickerPos) * 0.25D;

            if (score < closestScore)
            {
                closest = item;
                closestScore = score;
            }
        }

        return closest;
    }

    private boolean matchesReplayItem(ItemEntity entity, Film film, ItemStack expected)
    {
        return !entity.isRemoved()
            && isReplayItem(entity, film)
            && !entity.getStack().isEmpty()
            && ItemStack.canCombine(expected, entity.getStack());
    }

    private void consumeItem(ItemEntity item, LivingEntity picker, int requested)
    {
        ItemStack stack = item.getStack();
        int count = Math.min(Math.max(0, requested), stack.getCount());

        if (count <= 0)
        {
            return;
        }

        if (picker instanceof ServerPlayerEntity serverPlayer)
        {
            ItemStack inserted = stack.copy();

            inserted.setCount(count);

            int before = inserted.getCount();

            serverPlayer.getInventory().insertStack(inserted);

            count = before - inserted.getCount();

            if (count <= 0)
            {
                return;
            }

            serverPlayer.sendPickup(item, count);
            serverPlayer.currentScreenHandler.sendContentUpdates();
        }
        else if (picker.getWorld() instanceof ServerWorld world)
        {
            world.getChunkManager().sendToOtherNearbyPlayers(item, new ItemPickupAnimationS2CPacket(item.getId(), picker.getId(), count));
        }

        stack.decrement(count);
        item.setStack(stack);

        if (stack.isEmpty())
        {
            item.discard();
        }
    }

    private record PendingPickup(ItemStack stack, Vec3d pos)
    {}
}
