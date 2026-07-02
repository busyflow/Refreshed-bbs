package mchorse.bbs_mod.actions.types;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

public abstract class ActionClip extends Clip
{
    public final ValueInt frequency = new ValueInt("frequency", 0, 0, 1000);

    public ActionClip()
    {
        this.add(this.frequency);
    }

    public boolean isClient()
    {
        return false;
    }

    public final void applyClient(IEntity entity, Film film, Replay replay, int tick)
    {
        if (!this.enabled.get())
        {
            return;
        }

        int relaive = tick - this.tick.get();
        int frequency = this.frequency.get();

        if (frequency == 0)
        {
            if (relaive == 0)
            {
                this.applyClientAction(entity, film, replay, tick);
            }
        }
        else if (relaive % frequency == 0)
        {
            this.applyClientAction(entity, film, replay, tick);
        }
    }

    protected void applyClientAction(IEntity entity, Film film, Replay replay, int tick)
    {}

    public final void apply(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        if (!this.enabled.get())
        {
            return;
        }

        int relaive = tick - this.tick.get();
        int frequency = this.frequency.get();

        if (frequency == 0)
        {
            if (relaive == 0)
            {
                this.applyAction(actor, player, film, replay, tick);
            }
        }
        else if (relaive % frequency == 0)
        {
            this.applyAction(actor, player, film, replay, tick);
        }
    }

    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {}

    protected void applyPositionRotation(SuperFakePlayer player, Replay replay, int tick)
    {
        ReplayKeyframes keyframes = replay.keyframes;
        float yawHead = keyframes.headYaw.interpolate(tick).floatValue();

        player.setPosition(keyframes.x.interpolate(tick), keyframes.y.interpolate(tick), keyframes.z.interpolate(tick));
        player.setYaw(yawHead);
        player.setHeadYaw(yawHead);
        player.setBodyYaw(keyframes.bodyYaw.interpolate(tick).floatValue());
        player.setPitch(keyframes.pitch.interpolate(tick).floatValue());
        player.setStackInHand(Hand.MAIN_HAND, keyframes.mainHand.interpolate(tick, ItemStack.EMPTY).copy());
        player.setStackInHand(Hand.OFF_HAND, keyframes.offHand.interpolate(tick, ItemStack.EMPTY).copy());
        player.getInventory().selectedSlot = keyframes.getSelectedSlotAt(tick, player.getInventory().selectedSlot);
        this.applyRecordedUseState(player, replay, tick);
    }

    private void applyRecordedUseState(SuperFakePlayer player, Replay replay, int tick)
    {
        MCEntity entity = new MCEntity(player);
        ReplayKeyframes keyframes = replay.keyframes;

        if (!keyframes.isUsingItem.isEmpty())
        {
            boolean usingNow = keyframes.isUsingItem.interpolate(tick).doubleValue() > 0.5D;
            int handIndex = (int) Math.round(keyframes.usingHand.interpolate(tick).doubleValue());
            int useTimeTicks = (int) Math.round(keyframes.useTime.interpolate(tick).doubleValue());

            entity.setItemUseState(usingNow, handIndex, useTimeTicks);
        }

        if (!keyframes.handSwingTicks.isEmpty())
        {
            int swingTicks = (int) Math.round(keyframes.handSwingTicks.interpolate(tick).doubleValue());
            int handIndex = (int) Math.round(keyframes.swingHand.interpolate(tick).doubleValue());

            entity.setHandSwingState(swingTicks > 0, swingTicks, handIndex);
        }
    }
}
