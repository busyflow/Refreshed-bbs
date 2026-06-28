package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueDouble;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;

public class ItemDropActionClip extends ItemActionClip
{
    public final ValueDouble posX = new ValueDouble("x", 0D);
    public final ValueDouble posY = new ValueDouble("y", 0D);
    public final ValueDouble posZ = new ValueDouble("z", 0D);
    public final ValueFloat velocityX = new ValueFloat("vx", 0F);
    public final ValueFloat velocityY = new ValueFloat("vy", 0F);
    public final ValueFloat velocityZ = new ValueFloat("vz", 0F);
    public final ValueBoolean relative = new ValueBoolean("relative", false);

    public ItemDropActionClip()
    {
        super();

        this.add(this.posX);
        this.add(this.posY);
        this.add(this.posZ);
        this.add(this.velocityX);
        this.add(this.velocityY);
        this.add(this.velocityZ);
        this.add(this.relative);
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

        if (this.itemStack.get().isEmpty())
        {
            return;
        }

        LivingEntity dropper = actor == null ? player : actor;
        double x = this.relative.get() ? this.posX.get() + dropper.getPos().x : this.posX.get();
        double y = this.relative.get() ? this.posY.get() + dropper.getPos().y : this.posY.get();
        double z = this.relative.get() ? this.posZ.get() + dropper.getPos().z : this.posZ.get();
        ItemStack dropped = this.itemStack.get().copy();

        this.removeDroppedStack(dropper, dropped.copy(), replay, tick);

        /* Spawn a plain vanilla item entity (matching the original BBS
         * behaviour): smooth vanilla physics, default pickup delay, and
         * pickable by the first-person player (vanilla collision) and by
         * actors (ActorEntity vacuum). No replay-item tagging — tagging
         * combined with ItemEntityMixin used to cancel vanilla pickup,
         * which is why first-person playback never picked anything up.
         * Cleanup of these spawned items between playback runs is handled
         * by DamageControl via ServerWorldMixin. */
        ItemEntity entity = new ItemEntity(
            player.getServerWorld(),
            x, y, z, dropped,
            this.velocityX.get(), this.velocityY.get(), this.velocityZ.get()
        );

        entity.setToDefaultPickupDelay();
        player.getWorld().spawnEntity(entity);
    }

    private void removeDroppedStack(LivingEntity dropper, ItemStack dropped, Replay replay, int tick)
    {
        if (dropped.isEmpty())
        {
            return;
        }

        if (dropper instanceof ServerPlayerEntity player)
        {
            int slot = replay == null || replay.keyframes.selectedSlot.isEmpty()
                ? player.getInventory().selectedSlot
                : Math.max(0, Math.min(8, replay.keyframes.selectedSlot.interpolate(tick)));
            ItemStack stack = this.hand.get()
                ? player.getInventory().getStack(slot)
                : player.getOffHandStack();

            if (ItemStack.canCombine(stack, dropped))
            {
                int removed = Math.min(stack.getCount(), dropped.getCount());

                stack.decrement(removed);
                dropped.decrement(removed);
            }

            player.currentScreenHandler.sendContentUpdates();

            return;
        }

        ItemStack hand = dropper.getEquippedStack(EquipmentSlot.MAINHAND);

        if (ItemStack.canCombine(hand, dropped))
        {
            hand.decrement(Math.min(hand.getCount(), dropped.getCount()));
            dropper.equipStack(EquipmentSlot.MAINHAND, hand);
        }
    }

    @Override
    protected Clip create()
    {
        return new ItemDropActionClip();
    }
}
