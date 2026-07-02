package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.actions.types.item.ItemActionClip;
import mchorse.bbs_mod.actions.types.item.ItemPickupActionClip;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemEntity.class)
public class ItemEntityMixin
{
    @Inject(method = "canMerge", at = @At("HEAD"), cancellable = true)
    private void bbs$preventReplayItemMerging(CallbackInfoReturnable<Boolean> info)
    {
        if (ItemActionClip.isReplayItem((ItemEntity) (Object) this))
        {
            info.setReturnValue(false);
        }
    }

    @Inject(method = "onPlayerCollision", at = @At("HEAD"))
    public void onPlayerCollisionStart(PlayerEntity player, CallbackInfo info)
    {
        if (player instanceof SuperFakePlayer)
        {
            return;
        }

        /* Snapshot the stack/position before vanilla pickup runs so a
         * recording can store the exact amount that was picked up. We no
         * longer cancel pickup for "replay items" — pickup is plain vanilla,
         * exactly like the original BBS, so first-person playback collects
         * dropped items normally. */
        ItemPickupActionClip.remember((ItemEntity) (Object) this);
    }

    @Inject(method = "onPlayerCollision", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;sendPickup(Lnet/minecraft/entity/Entity;I)V"))
    public void onPickup(PlayerEntity player, CallbackInfo info)
    {
        if (player instanceof SuperFakePlayer)
        {
            return;
        }

        if (player instanceof ServerPlayerEntity serverPlayer)
        {
            ItemEntity entity = (ItemEntity) (Object) this;

            BBSMod.getActions().addAction(serverPlayer, () -> ItemPickupActionClip.fromItemEntity(entity));
        }
    }

    @Inject(method = "onPlayerCollision", at = @At("RETURN"))
    public void onPlayerCollisionEnd(PlayerEntity player, CallbackInfo info)
    {
        if (player instanceof SuperFakePlayer)
        {
            return;
        }

        ItemPickupActionClip.forget((ItemEntity) (Object) this);
    }
}
