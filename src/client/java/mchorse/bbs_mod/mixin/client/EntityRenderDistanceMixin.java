package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSSettings;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityRenderDistanceMixin
{
    @Inject(method = "shouldRender(DDD)Z", at = @At("HEAD"), cancellable = true)
    private void bbs$renderFromAnyCameraDistance(double cameraX, double cameraY, double cameraZ, CallbackInfoReturnable<Boolean> info)
    {
        if (BBSSettings.renderAllEntities != null && BBSSettings.renderAllEntities.get())
        {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "shouldRender(D)Z", at = @At("HEAD"), cancellable = true)
    private void bbs$renderAtAnySquaredDistance(double distance, CallbackInfoReturnable<Boolean> info)
    {
        if (BBSSettings.renderAllEntities != null && BBSSettings.renderAllEntities.get())
        {
            info.setReturnValue(true);
        }
    }
}
