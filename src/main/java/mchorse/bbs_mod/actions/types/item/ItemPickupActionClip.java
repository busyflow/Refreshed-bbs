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
import net.minecraft.util.math.Vec3d;

import java.util.IdentityHashMap;
import java.util.Map;

public class ItemPickupActionClip extends ItemActionClip
{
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
        /* Intentionally a no-op on playback.
         *
         * Item pickup is performed live, exactly like vanilla Minecraft:
         * the first-person / recording player collects items via vanilla
         * collision, and third-person actors collect them via the
         * ActorEntity vacuum. The drop clip re-spawns the item on playback,
         * so the same pickup naturally re-occurs, lands in the HUD/inventory
         * with the exact dropped count, and renders the vanilla pickup
         * animation from any camera.
         *
         * This clip is still recorded (see ItemEntityMixin) purely as a
         * timeline marker, so the action editor can preview the pickup and
         * the hands-on hotbar can reflect it. Re-applying the pickup here
         * would double up with the live vanilla pickup. */
    }
    protected Clip create()
    {
        return new ItemPickupActionClip();
    }

    private record PendingPickup(ItemStack stack, Vec3d pos)
    {}
}
