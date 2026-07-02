package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.items.GunItem;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public class UseItemActionClip extends ItemActionClip
{
    @Override
    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        Hand hand = this.hand.get() ? Hand.MAIN_HAND : Hand.OFF_HAND;
        ItemStack copy = this.itemStack.get().copy();

        GunItem.actor = actor;

        try
        {
            this.applyPositionRotation(player, replay, tick);

            if (actor != null && copy.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(copy))
            {
                CrossbowItem.shootAll(actor.getWorld(), actor, hand, copy, 3.15F, 1F);

                return;
            }

            player.setStackInHand(hand, copy);
            copy.use(player.getWorld(), player, hand);
        }
        finally
        {
            player.setStackInHand(hand, ItemStack.EMPTY);
            GunItem.actor = null;
        }
    }

    @Override
    protected Clip create()
    {
        return new UseItemActionClip();
    }
}
