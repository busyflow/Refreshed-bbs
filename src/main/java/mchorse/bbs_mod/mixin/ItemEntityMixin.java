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

@Mixin(ItemEntity.class)
public class ItemEntityMixin
{
    @Inject(method = "onPlayerCollision", at = @At("HEAD"), cancellable = true)
    public void onPlayerCollisionStart(PlayerEntity player, CallbackInfo info)
    {
        ItemEntity entity = (ItemEntity) (Object) this;

        if (ItemActionClip.isReplayItem(entity))
        {
            info.cancel();

            return;
        }

        if (player instanceof SuperFakePlayer)
        {
            return;
        }

        ItemPickupActionClip.remember(entity);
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
