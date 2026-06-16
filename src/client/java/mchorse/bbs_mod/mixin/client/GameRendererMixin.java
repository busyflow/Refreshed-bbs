package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.camera.controller.ICameraController;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.FirstPersonReplayHands;
import mchorse.bbs_mod.items.GunZoom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin
{
    @Shadow
    private Camera camera;

    @Shadow
    private void renderHand(MatrixStack matrices, Camera camera, float tickDelta)
    {}

    private boolean bbs$renderedReplayHands;
    private boolean bbs$forcingReplayHands;

    @Inject(method = "renderWorld", at = @At("HEAD"))
    public void onRenderWorld(float tickDelta, long limitTime, MatrixStack matrices, CallbackInfo info)
    {
        this.bbs$renderedReplayHands = false;

        CameraController controller = BBSModClient.getCameraController();

        controller.setup(controller.camera, tickDelta);
    }

    /**
     * This injection cancels bobbing when camera controller takes over
     */
    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    public void onBob(CallbackInfo ci)
    {
        if (BBSModClient.getCameraController().getCurrent() != null)
        {
            ci.cancel();
        }
    }

    /**
     * This injection replaces the camera FOV when camera controller takes over
     */
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    public void onGetFov(CallbackInfoReturnable<Double> info)
    {
        GunZoom gunZoom = BBSModClient.getGunZoom();

        if (gunZoom != null)
        {
            info.setReturnValue((double) gunZoom.getFOV(info.getReturnValue().floatValue()));

            return;
        }

        CameraController controller = BBSModClient.getCameraController();

        if (controller.getCurrent() != null && !BBSRendering.isIrisShadowPass())
        {
            info.setReturnValue(controller.getFOV());
        }
    }

    /**
     * This injection replaces the camera roll when camera controller takes over
     */
    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    public void onTiltViewWhenHurt(MatrixStack matrices, float tickDelta, CallbackInfo info)
    {
        CameraController controller = BBSModClient.getCameraController();

        if (controller.getCurrent() != null && !BBSRendering.isIrisShadowPass())
        {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(controller.getRoll()));

            info.cancel();
        }
    }

    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    public void onRenderHand(MatrixStack matrices, Camera camera, float tickDelta, CallbackInfo info)
    {
        if (FirstPersonReplayHands.begin(tickDelta))
        {
            this.bbs$renderedReplayHands = FirstPersonReplayHands.canVanillaRenderHands();

            return;
        }

        ICameraController current = BBSModClient.getCameraController().getCurrent();

        if (current instanceof PlayCameraController)
        {
            info.cancel();
        }
    }

    @Inject(method = "renderHand", at = @At("TAIL"))
    public void onRenderHandTail(MatrixStack matrices, Camera camera, float tickDelta, CallbackInfo info)
    {
        FirstPersonReplayHands.end();
    }

    private void bbs$renderEditorReplayHands(MatrixStack matrices, float tickDelta)
    {
        if (this.bbs$renderedReplayHands || this.bbs$forcingReplayHands || !FirstPersonReplayHands.shouldRenderEditorHands(tickDelta))
        {
            return;
        }

        this.bbs$forcingReplayHands = true;

        MinecraftClient mc = MinecraftClient.getInstance();
        Perspective previousPerspective = mc.options.getPerspective();
        boolean previousHudHidden = mc.options.hudHidden;

        try
        {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.options.hudHidden = false;

            this.renderHand(matrices, this.camera, tickDelta);
            this.bbs$renderedReplayHands = true;
        }
        finally
        {
            mc.options.setPerspective(previousPerspective);
            mc.options.hudHidden = previousHudHidden;
            this.bbs$forcingReplayHands = false;
        }
    }

    @Inject(at = @At("HEAD"), method = "renderWorld")
    private void onWorldRenderBegin(CallbackInfo callbackInfo)
    {
        BBSRendering.onWorldRenderBegin();
    }

    @Inject(at = @At("RETURN"), method = "renderWorld")
    private void onWorldRenderEnd(float tickDelta, long limitTime, MatrixStack matrices, CallbackInfo callbackInfo)
    {
        this.bbs$renderEditorReplayHands(matrices, tickDelta);
        BBSRendering.onWorldRenderEnd();
    }

    @Inject(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;hudHidden:Z", opcode = Opcodes.GETFIELD, ordinal = 0))
    private void onBeforeHudRendering(float tickDelta, long startTime, boolean tick, CallbackInfo info)
    {
        ICameraController current = BBSModClient.getCameraController().getCurrent();

        if (MinecraftClient.getInstance().options.hudHidden && current == null)
        {
            BBSRendering.onRenderBeforeScreen();
        }
    }
}
