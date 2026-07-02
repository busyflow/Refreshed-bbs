package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.mixin.LivingEntityAccessor;
import mchorse.bbs_mod.mixin.client.HeldItemRendererAccessor;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.controller.UIFilmController;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.MatrixStackUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.GameMode;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class FirstPersonReplayHands
{
    private static final float ARM_HOLDING_X = 0.64000005F;
    private static final float ARM_HOLDING_Y = -0.6F;
    private static final float ARM_HOLDING_Z = -0.71999997F;
    private static final float ARM_HOLDING_YAW = 45F;
    private static final float ARM_MODEL_X = -1F;
    private static final float ARM_MODEL_Y = 3.6F;
    private static final float ARM_MODEL_Z = 3.5F;
    private static final float ARM_MODEL_ROLL = 120F;
    private static final float ARM_MODEL_PITCH = 200F;
    private static final float ARM_MODEL_YAW = -135F;
    private static final float ARM_MODEL_SIDE_X = 5.6F;
    private static final float ARM_MODEL_PIVOT_X = -5F / 16F;
    private static final float ARM_MODEL_PIVOT_Y = 2F / 16F;
    private static final int SHIELD_IMPACT_WINDOW_TICKS = 6;

    private static Active active;
    private static Snapshot snapshot;
    private static final HeldItemsState heldItemsState = new HeldItemsState();
    private static final Transform HIDDEN_OFF_HAND = createHiddenTransform();
    private static boolean hideReplayOffhand;

    public static boolean begin(float tickDelta)
    {
        if (snapshot != null)
        {
            return true;
        }

        active = resolve(tickDelta);

        if (active == null)
        {
            return false;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;

        if (player == null)
        {
            active = null;

            return false;
        }

        snapshot = new Snapshot(player);
        apply(player, active);

        return true;
    }

    public static void end()
    {
        if (snapshot != null)
        {
            snapshot.restore();
            snapshot = null;
        }

        active = null;
        hideReplayOffhand = false;
    }

    public static boolean isRendering()
    {
        return snapshot != null && active != null;
    }

    public static boolean shouldRenderEditorHands(float tickDelta)
    {
        return resolveEditor(tickDelta) != null;
    }

    public static boolean canVanillaRenderHands()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        return mc.player != null
            && mc.interactionManager != null
            && mc.options.getPerspective().isFirstPerson()
            && !mc.options.hudHidden
            && mc.interactionManager.getCurrentGameMode() != GameMode.SPECTATOR
            && !(mc.getCameraEntity() instanceof LivingEntity living && living.isSleeping());
    }

    public static Vector3f getHandAnchor(Hand hand)
    {
        return getHandAnchorMatrix(hand).getTranslation(new Vector3f());
    }

    public static Matrix4f getHandAnchorMatrix(Hand hand)
    {
        int side = getHandSide(hand);

        return new Matrix4f()
            .translate(side * ARM_HOLDING_X, ARM_HOLDING_Y, ARM_HOLDING_Z)
            .rotateY(MathUtils.toRad(side * ARM_HOLDING_YAW))
            .translate(side * ARM_MODEL_X, ARM_MODEL_Y, ARM_MODEL_Z)
            .rotateZ(MathUtils.toRad(side * ARM_MODEL_ROLL))
            .rotateX(MathUtils.toRad(ARM_MODEL_PITCH))
            .rotateY(MathUtils.toRad(side * ARM_MODEL_YAW))
            .translate(side * ARM_MODEL_SIDE_X, 0F, 0F)
            .translate(side * ARM_MODEL_PIVOT_X, ARM_MODEL_PIVOT_Y, 0F);
    }

    public static boolean shouldRenderHand(Hand hand)
    {
        if (hand == Hand.OFF_HAND && shouldHideOffhandForMainhandCrossbow())
        {
            return false;
        }

        Transform transform = getTransform(hand);

        return transform == null || transform.visible;
    }

    public static boolean shouldRenderExtraOffhandArm(Hand hand, ItemStack item)
    {
        return isRendering()
            && hand == Hand.OFF_HAND
            && (item == null || item.isEmpty())
            && shouldRenderHand(hand);
    }

    public static boolean shouldForceRenderBothHands(ClientPlayerEntity player)
    {
        if (!isRendering() || player == null)
        {
            return false;
        }

        if (hideReplayOffhand)
        {
            return false;
        }

        if (player.isUsingItem() && player.getActiveHand() == Hand.MAIN_HAND && !isShield(player.getActiveItem()))
        {
            return false;
        }

        ItemStack mainHand = player.getMainHandStack();

        if (mainHand != null && mainHand.isOf(Items.CROSSBOW) && CrossbowItem.isCharged(mainHand))
        {
            return false;
        }

        return true;
    }

    private static boolean isShield(ItemStack stack)
    {
        return stack != null && stack.isOf(Items.SHIELD);
    }

    private static boolean shouldHideOffhandForMainhandCrossbow()
    {
        if (!isRendering())
        {
            return false;
        }

        if (hideReplayOffhand)
        {
            return true;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;

        if (player == null)
        {
            return false;
        }

        ItemStack mainHand = player.getMainHandStack();

        if (mainHand == null || !mainHand.isOf(Items.CROSSBOW))
        {
            return false;
        }

        if (CrossbowItem.isCharged(mainHand))
        {
            return true;
        }

        return player.isUsingItem()
            && player.getActiveHand() == Hand.MAIN_HAND
            && player.getActiveItem().isOf(Items.CROSSBOW);
    }

    public static Arm getArm(Hand hand)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        Arm mainArm = mc.player == null ? Arm.RIGHT : mc.player.getMainArm();

        return hand == Hand.MAIN_HAND ? mainArm : mainArm == Arm.RIGHT ? Arm.LEFT : Arm.RIGHT;
    }

    public static void applyTransform(MatrixStack matrices, Hand hand)
    {
        if (!isRendering())
        {
            return;
        }

        applyHandBob(matrices);
        applyShieldImpact(matrices, hand);

        Transform transform = getTransform(hand);

        if (transform == null || !transform.visible || transform.isDefault())
        {
            return;
        }

        Matrix4f anchor = getHandAnchorMatrix(hand);
        Matrix4f matrix = new Matrix4f(anchor)
            .mul(transform.createMatrix())
            .mul(new Matrix4f(anchor).invert());

        MatrixStackUtils.multiply(matrices, matrix);
    }

    /**
     * Reproduces vanilla {@link net.minecraft.client.render.GameRenderer#bobView}
     * for the replayed hands. The fork's {@code GameRendererMixin} cancels the
     * real {@code bobView} whenever a camera controller is active (which it is
     * during first-person playback), so the hands would otherwise be frozen.
     *
     * <p>We drive the bob from the replay actor's {@link net.minecraft.entity.LimbAnimator}
     * (walk phase + stride amplitude) instead of the live player's, so it tracks
     * the recorded movement. It's applied once to the shared hand matrix, so
     * both hands bob together exactly like vanilla view-bob, while each hand
     * keeps its own independent swing/equip animation.
     */
    private static void applyHandBob(MatrixStack matrices)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (active == null || !mc.options.getBobView().getValue())
        {
            return;
        }

        float tickDelta = MathUtils.clamp(active.transition, 0F, 1F);
        float phase = -active.entity.getLimbPos(tickDelta);
        float amplitude = active.entity.getLimbSpeed(tickDelta);

        if (amplitude <= 0F)
        {
            return;
        }

        float sin = MathHelper.sin(phase * MathHelper.PI);
        float cos = MathHelper.cos(phase * MathHelper.PI);

        matrices.translate(sin * amplitude * 0.5F, -Math.abs(cos * amplitude), 0F);
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(sin * amplitude * 3F));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(Math.abs(MathHelper.cos(phase * MathHelper.PI - 0.2F) * amplitude) * 5F));
    }

    private static void applyShieldImpact(MatrixStack matrices, Hand hand)
    {
        float impact = getShieldImpact(active, hand);

        if (impact <= 0F)
        {
            return;
        }

        int side = getHandSide(hand);

        matrices.translate(side * 0.035F * impact, -0.08F * impact, -0.10F * impact);
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(10F * impact));
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side * -7F * impact));
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(side * -5F * impact));
    }

    private static float getShieldImpact(Active active, Hand hand)
    {
        if (!isReplayUsingShield(active, hand))
        {
            return 0F;
        }

        float tick = active.tick;
        float best = 0F;

        for (int age = 0; age <= SHIELD_IMPACT_WINDOW_TICKS; age++)
        {
            float thenTick = tick - age;

            if (thenTick < 0F)
            {
                break;
            }

            int before = getReplayShieldDamage(active, hand, thenTick - 1F);
            int after = getReplayShieldDamage(active, hand, thenTick);

            if (after > before)
            {
                float fade = 1F - age / (float) (SHIELD_IMPACT_WINDOW_TICKS + 1);

                best = Math.max(best, fade);
            }
        }

        return best;
    }

    private static boolean isReplayUsingShield(Active active, Hand hand)
    {
        if (active == null || active.replay.keyframes.isUsingItem.isEmpty())
        {
            return false;
        }

        boolean using = active.replay.keyframes.isUsingItem.interpolate(active.tick).doubleValue() > 0.5D;

        if (!using)
        {
            return false;
        }

        int handIndex = (int) Math.round(active.replay.keyframes.usingHand.interpolate(active.tick).doubleValue());
        Hand usingHand = handIndex == 1 ? Hand.OFF_HAND : Hand.MAIN_HAND;

        if (usingHand != hand)
        {
            return false;
        }

        return getReplayHandStack(active, hand, active.tick).isOf(Items.SHIELD);
    }

    private static int getReplayShieldDamage(Active active, Hand hand, float tick)
    {
        ItemStack stack = getReplayHandStack(active, hand, tick);

        return stack.isDamageable() ? stack.getDamage() : 0;
    }

    private static ItemStack getReplayHandStack(Active active, Hand hand, float tick)
    {
        if (active == null)
        {
            return ItemStack.EMPTY;
        }

        KeyframeChannel<ItemStack> channel = hand == Hand.OFF_HAND
            ? active.replay.keyframes.offHand
            : active.replay.keyframes.mainHand;
        EquipmentSlot slot = hand == Hand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;

        return getReplayStack(channel, tick, active.entity.getEquipmentStack(slot));
    }

    private static Transform getTransform(Hand hand)
    {
        if (!isRendering())
        {
            return null;
        }

        KeyframeChannel<Transform> channel = hand == Hand.OFF_HAND
            ? active.replay.keyframes.firstPersonOffHand
            : active.replay.keyframes.firstPersonMainHand;

        if (channel.isEmpty())
        {
            /* No first-person off-hand override recorded. If the actor is
             * actually holding an off-hand item (shield, torch, etc.) we
             * want vanilla to render it normally, so return null. Only hide
             * the off-hand when it's empty (otherwise an empty arm floats). */
            if (hand == Hand.OFF_HAND)
            {
                ClientPlayerEntity player = MinecraftClient.getInstance().player;
                ItemStack offHand = player == null ? ItemStack.EMPTY : player.getOffHandStack();

                return offHand == null || offHand.isEmpty() ? HIDDEN_OFF_HAND : null;
            }

            return null;
        }

        return channel.interpolate(active.tick);
    }

    private static Transform createHiddenTransform()
    {
        Transform transform = new Transform();

        transform.visible = false;

        return transform;
    }

    private static int getHandSide(Hand hand)
    {
        Arm arm = getArm(hand);

        return arm == Arm.RIGHT ? 1 : -1;
    }

    private static Active resolve(float tickDelta)
    {
        Active editor = resolveEditor(tickDelta);

        if (editor != null)
        {
            return editor;
        }

        return resolvePlayback(tickDelta);
    }

    private static Active resolveEditor(float tickDelta)
    {
        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (!(menu instanceof UIDashboard dashboard))
        {
            return null;
        }

        if (!(dashboard.getPanels().panel instanceof UIFilmPanel panel))
        {
            return null;
        }

        UIFilmController controller = panel.getController();

        if (controller.getPovMode() != UIFilmController.CAMERA_MODE_HANDS_ON_FIRST_PERSON)
        {
            return null;
        }

        /* While recording, the player holds their real items — don't override
         * the inventory from old keyframe data or the HUD shows stale items
         * in the wrong slots (e.g. a sword leaking into the golden apple slot). */
        boolean liveInput = controller.isRecording() && controller.getRecordingCountdown() <= 0;

        Replay replay = panel.replayEditor.getReplay();
        IEntity entity = controller.getCurrentEntity();

        if (replay == null || entity == null || !replay.enabled.get())
        {
            return null;
        }

        float tick = replay.getTick(panel.getCursor()) + (panel.getRunner().isRunning() ? tickDelta : 0F);

        return new Active(replay, entity, tick, panel.getRunner().isRunning() ? tickDelta : 0F, liveInput);
    }

    private static Active resolvePlayback(float tickDelta)
    {
        BaseFilmController controller = BBSModClient.getFilms().getFirstPersonController();

        if (controller == null || controller.film == null)
        {
            return null;
        }

        Replay replay = controller.film.getFirstPersonReplay();

        if (replay == null || !replay.enabled.get())
        {
            return null;
        }

        int index = controller.film.replays.getList().indexOf(replay);
        IEntity entity = index < 0 ? null : controller.getEntities().get(index);

        if (entity == null)
        {
            return null;
        }

        return new Active(replay, entity, replay.getTick(controller.getTick()) + tickDelta, tickDelta, false);
    }

    private static void apply(ClientPlayerEntity player, Active active)
    {
        hideReplayOffhand = false;

        Morph morph = Morph.getMorph(player);
        Form form = active.entity.getForm();

        if (morph != null && form != null)
        {
            morph.setFormForRender(form);
        }

        if (active.liveInput)
        {
            syncHeldItemRenderer(player.getMainHandStack(), player.getOffHandStack(), active);

            return;
        }

        ItemStack mainHand = getReplayStack(active.replay.keyframes.mainHand, active.tick, active.entity.getEquipmentStack(EquipmentSlot.MAINHAND));
        ItemStack offHand = getReplayStack(active.replay.keyframes.offHand, active.tick, active.entity.getEquipmentStack(EquipmentSlot.OFFHAND));
        int selectedSlot = getReplaySelectedSlot(active, player.getInventory().selectedSlot);

        hideReplayOffhand = shouldHideReplayOffhand(active, mainHand);

        player.getInventory().selectedSlot = selectedSlot;
        player.equipStack(EquipmentSlot.MAINHAND, mainHand);
        player.equipStack(EquipmentSlot.OFFHAND, offHand);
        syncHeldItemRenderer(mainHand, hideReplayOffhand ? ItemStack.EMPTY : offHand, active);

        if (player instanceof LivingEntityAccessor accessor)
        {
            applyItemUse(player, accessor, active);
            applySwing(player, accessor, active);
        }
    }

    private static void applyItemUse(ClientPlayerEntity player, LivingEntityAccessor accessor, Active active)
    {
        if (active.replay.keyframes.isUsingItem.isEmpty())
        {
            return;
        }

        boolean using = active.replay.keyframes.isUsingItem.interpolate(active.tick).doubleValue() > 0.5D;

        if (!using)
        {
            clearItemUse(accessor);

            return;
        }

        int handIndex = (int) Math.round(active.replay.keyframes.usingHand.interpolate(active.tick).doubleValue());
        int useTime = (int) Math.round(active.replay.keyframes.useTime.interpolate(active.tick).doubleValue());
        boolean offHand = handIndex == 1;
        /* Use the exact stack the HeldItemRenderer renders so the crossbow/bow
         * "pulling" model predicate (getActiveItem() == stack, a reference check)
         * matches and the draw-back animation actually plays. */
        ItemStack activeStack = offHand ? heldItemsState.offHand : heldItemsState.mainHand;

        if (activeStack == null || activeStack.isEmpty())
        {
            clearItemUse(accessor);

            return;
        }

        int maxUseTime = activeStack.getMaxUseTime();

        /* Set the LIVING_FLAGS bits so isUsingItem()/getActiveHand() report the
         * use — setting activeItemStack alone is not enough for the renderer. */
        accessor.bbs$setLivingFlag(1, true);
        accessor.bbs$setLivingFlag(2, offHand);
        accessor.bbs$setActiveItemStack(activeStack);
        accessor.bbs$setItemUseTimeLeft(Math.max(0, maxUseTime - useTime));
    }

    private static void clearItemUse(LivingEntityAccessor accessor)
    {
        accessor.bbs$setLivingFlag(1, false);
        accessor.bbs$setActiveItemStack(ItemStack.EMPTY);
        accessor.bbs$setItemUseTimeLeft(0);
    }

    private static void applySwing(ClientPlayerEntity player, LivingEntityAccessor accessor, Active active)
    {
        if (active.replay.keyframes.handSwingTicks.isEmpty())
        {
            return;
        }

        int wholeTick = MathHelper.floor(active.tick);
        int swingTicks = Math.max(0, (int) Math.round(active.replay.keyframes.handSwingTicks.interpolate(wholeTick).doubleValue()));
        int handIndex = (int) Math.round(active.replay.keyframes.swingHand.interpolate(wholeTick).doubleValue());
        int duration = Math.max(1, accessor.bbs$getHandSwingDuration());
        float progress = getSwingProgress(active, wholeTick, duration);

        accessor.bbs$setPreferredHand(handIndex == 1 ? Hand.OFF_HAND : Hand.MAIN_HAND);
        accessor.bbs$setLastHandSwingProgress(progress);
        accessor.bbs$setHandSwingProgress(progress);

        player.handSwinging = swingTicks > 0;
        player.handSwingTicks = swingTicks;
    }

    private static float getSwingProgress(Active active, int wholeTick, int duration)
    {
        float previous = getSwingProgressAt(active, wholeTick - 1, duration);
        float current = getSwingProgressAt(active, wholeTick, duration);
        float delta = MathUtils.clamp(active.transition, 0F, 1F);
        float diff = current - previous;

        if (diff < 0F)
        {
            diff += 1F;
        }

        return previous + diff * delta;
    }

    private static float getSwingProgressAt(Active active, int tick, int duration)
    {
        if (tick < 0 || active.replay.keyframes.handSwingTicks.isEmpty())
        {
            return 0F;
        }

        double value = active.replay.keyframes.handSwingTicks.interpolate(tick).doubleValue();

        return MathUtils.clamp((float) Math.max(0D, value) / duration, 0F, 1F);
    }

    private static ItemStack getReplayStack(KeyframeChannel<ItemStack> channel, float tick, ItemStack fallback)
    {
        if (channel == null || channel.isEmpty())
        {
            return copy(fallback);
        }

        return copy(channel.interpolate(tick, ItemStack.EMPTY));
    }

    private static boolean shouldHideReplayOffhand(Active active, ItemStack mainHand)
    {
        if (mainHand == null || !mainHand.isOf(Items.CROSSBOW))
        {
            return false;
        }

        return CrossbowItem.isCharged(mainHand) || isUsingMainHandCrossbowAt(active, active.tick);
    }

    private static boolean isUsingMainHandCrossbowAt(Active active, float tick)
    {
        if (active == null || tick < 0F || active.replay.keyframes.isUsingItem.isEmpty())
        {
            return false;
        }

        boolean using = active.replay.keyframes.isUsingItem.interpolate(tick).doubleValue() > 0.5D;

        if (!using)
        {
            return false;
        }

        int handIndex = (int) Math.round(active.replay.keyframes.usingHand.interpolate(tick).doubleValue());

        if (handIndex != 0)
        {
            return false;
        }

        ItemStack stack = getReplayStack(active.replay.keyframes.mainHand, tick, active.entity.getEquipmentStack(EquipmentSlot.MAINHAND));

        return stack.isOf(Items.CROSSBOW);
    }

    private static int getReplaySelectedSlot(Active active, int fallback)
    {
        if (active.replay.keyframes.selectedSlot.isEmpty())
        {
            return fallback;
        }

        return active.replay.keyframes.getSelectedSlotAt(active.tick, fallback);
    }

    private static void syncHeldItemRenderer(ItemStack mainHand, ItemStack offHand, Active active)
    {
        HeldItemRendererAccessor accessor = getHeldItemRenderer();

        if (accessor == null)
        {
            return;
        }

        heldItemsState.update(active, mainHand, offHand);

        accessor.bbs$setMainHand(heldItemsState.mainHand);
        accessor.bbs$setOffHand(heldItemsState.offHand);
        accessor.bbs$setEquipProgressMainHand(heldItemsState.equipProgressMainHand);
        accessor.bbs$setPrevEquipProgressMainHand(active.transition <= 0F ? heldItemsState.equipProgressMainHand : heldItemsState.prevEquipProgressMainHand);
        accessor.bbs$setEquipProgressOffHand(heldItemsState.equipProgressOffHand);
        accessor.bbs$setPrevEquipProgressOffHand(active.transition <= 0F ? heldItemsState.equipProgressOffHand : heldItemsState.prevEquipProgressOffHand);
    }

    private static HeldItemRendererAccessor getHeldItemRenderer()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.gameRenderer == null)
        {
            return null;
        }

        HeldItemRenderer renderer = mc.gameRenderer.firstPersonRenderer;

        return renderer instanceof HeldItemRendererAccessor accessor ? accessor : null;
    }

    private static ItemStack copy(ItemStack stack)
    {
        return stack == null ? ItemStack.EMPTY : stack.copy();
    }

    private record Active(Replay replay, IEntity entity, float tick, float transition, boolean liveInput) {}

    private static class HeldItemsState
    {
        private Replay replay;
        private boolean liveInput;
        private int wholeTick = Integer.MIN_VALUE;
        private ItemStack mainHand = ItemStack.EMPTY;
        private ItemStack offHand = ItemStack.EMPTY;
        private float equipProgressMainHand = 1F;
        private float prevEquipProgressMainHand = 1F;
        private float equipProgressOffHand = 1F;
        private float prevEquipProgressOffHand = 1F;

        private void update(Active active, ItemStack targetMainHand, ItemStack targetOffHand)
        {
            int tick = MathHelper.floor(active.tick);
            boolean reset = this.replay != active.replay || this.liveInput != active.liveInput || this.wholeTick == Integer.MIN_VALUE || tick < this.wholeTick || tick - this.wholeTick > 2;

            if (reset || active.liveInput)
            {
                this.replay = active.replay;
                this.liveInput = active.liveInput;
                this.wholeTick = tick;
                this.mainHand = copy(targetMainHand);
                this.offHand = copy(targetOffHand);
                this.equipProgressMainHand = 1F;
                this.prevEquipProgressMainHand = 1F;
                this.equipProgressOffHand = 1F;
                this.prevEquipProgressOffHand = 1F;

                return;
            }

            if (tick == this.wholeTick)
            {
                return;
            }

            this.wholeTick = tick;
            this.prevEquipProgressMainHand = this.equipProgressMainHand;
            this.prevEquipProgressOffHand = this.equipProgressOffHand;
            this.equipProgressMainHand = updateEquipProgress(this.equipProgressMainHand, this.mainHand, targetMainHand);
            this.equipProgressOffHand = updateEquipProgress(this.equipProgressOffHand, this.offHand, targetOffHand);

            /* Refresh the displayed stack immediately when only the item's
             * count/NBT changed but it's still the same item type (a crossbow
             * gaining its "Charged" tag after cocking, or an ammo stack
             * shrinking). That must NOT trigger a lower/raise re-equip —
             * otherwise the crossbow visibly dips back toward the hip and pops
             * up again right after it finishes cocking. A genuine item swap
             * still re-equips (its equip progress has to dip below 0.1 first). */
            if (areSameItemType(this.mainHand, targetMainHand) || this.equipProgressMainHand < 0.1F)
            {
                this.mainHand = copy(targetMainHand);
            }

            if (areSameItemType(this.offHand, targetOffHand) || this.equipProgressOffHand < 0.1F)
            {
                this.offHand = copy(targetOffHand);
            }
        }

        private static float updateEquipProgress(float current, ItemStack displayed, ItemStack target)
        {
            float targetProgress = areSameItemType(displayed, target) ? 1F : 0F;

            return current + MathHelper.clamp(targetProgress - current, -0.4F, 0.4F);
        }

        private static boolean areSameItemType(ItemStack a, ItemStack b)
        {
            if (a == null || b == null)
            {
                return a == b;
            }

            if (a.isEmpty() && b.isEmpty())
            {
                return true;
            }

            return !a.isEmpty() && !b.isEmpty() && a.isOf(b.getItem());
        }
    }

    private static class Snapshot
    {
        private final ClientPlayerEntity player;
        private final Morph morph;
        private final Form form;
        private final ItemStack mainHand;
        private final ItemStack offHand;
        private final int selectedSlot;
        private final ItemStack activeItemStack;
        private final int itemUseTimeLeft;
        private final boolean usingItem;
        private final boolean activeHandOffHand;
        private final Hand preferredHand;
        private final boolean handSwinging;
        private final int handSwingTicks;
        private final float lastHandSwingProgress;
        private final float handSwingProgress;
        private final HeldItemRendererAccessor heldItemRenderer;
        private final ItemStack heldRendererMainHand;
        private final ItemStack heldRendererOffHand;
        private final float heldRendererEquipProgressMainHand;
        private final float heldRendererPrevEquipProgressMainHand;
        private final float heldRendererEquipProgressOffHand;
        private final float heldRendererPrevEquipProgressOffHand;

        private Snapshot(ClientPlayerEntity player)
        {
            this.player = player;
            this.morph = Morph.getMorph(player);
            this.form = this.morph == null ? null : this.morph.getForm();
            this.mainHand = copy(player.getEquippedStack(EquipmentSlot.MAINHAND));
            this.offHand = copy(player.getEquippedStack(EquipmentSlot.OFFHAND));
            this.selectedSlot = player.getInventory().selectedSlot;

            if (player instanceof LivingEntityAccessor accessor)
            {
                this.activeItemStack = copy(accessor.bbs$getActiveItemStack());
                this.itemUseTimeLeft = accessor.bbs$getItemUseTimeLeft();
                this.usingItem = player.isUsingItem();
                this.activeHandOffHand = player.getActiveHand() == Hand.OFF_HAND;
                this.preferredHand = accessor.bbs$getPreferredHand();
                this.lastHandSwingProgress = accessor.bbs$getLastHandSwingProgress();
                this.handSwingProgress = accessor.bbs$getHandSwingProgress();
            }
            else
            {
                this.activeItemStack = ItemStack.EMPTY;
                this.itemUseTimeLeft = 0;
                this.usingItem = false;
                this.activeHandOffHand = false;
                this.preferredHand = Hand.MAIN_HAND;
                this.lastHandSwingProgress = 0F;
                this.handSwingProgress = 0F;
            }

            this.handSwinging = player.handSwinging;
            this.handSwingTicks = player.handSwingTicks;

            this.heldItemRenderer = getHeldItemRenderer();

            if (this.heldItemRenderer != null)
            {
                this.heldRendererMainHand = copy(this.heldItemRenderer.bbs$getMainHand());
                this.heldRendererOffHand = copy(this.heldItemRenderer.bbs$getOffHand());
                this.heldRendererEquipProgressMainHand = this.heldItemRenderer.bbs$getEquipProgressMainHand();
                this.heldRendererPrevEquipProgressMainHand = this.heldItemRenderer.bbs$getPrevEquipProgressMainHand();
                this.heldRendererEquipProgressOffHand = this.heldItemRenderer.bbs$getEquipProgressOffHand();
                this.heldRendererPrevEquipProgressOffHand = this.heldItemRenderer.bbs$getPrevEquipProgressOffHand();
            }
            else
            {
                this.heldRendererMainHand = ItemStack.EMPTY;
                this.heldRendererOffHand = ItemStack.EMPTY;
                this.heldRendererEquipProgressMainHand = 0F;
                this.heldRendererPrevEquipProgressMainHand = 0F;
                this.heldRendererEquipProgressOffHand = 0F;
                this.heldRendererPrevEquipProgressOffHand = 0F;
            }
        }

        private void restore()
        {
            if (this.morph != null)
            {
                this.morph.setFormForRender(this.form);
            }

            this.player.getInventory().selectedSlot = this.selectedSlot;
            this.player.equipStack(EquipmentSlot.MAINHAND, this.mainHand);
            this.player.equipStack(EquipmentSlot.OFFHAND, this.offHand);

            if (this.player instanceof LivingEntityAccessor accessor)
            {
                accessor.bbs$setActiveItemStack(this.activeItemStack);
                accessor.bbs$setItemUseTimeLeft(this.itemUseTimeLeft);
                accessor.bbs$setLivingFlag(1, this.usingItem);
                accessor.bbs$setLivingFlag(2, this.activeHandOffHand);
                accessor.bbs$setPreferredHand(this.preferredHand);
                accessor.bbs$setLastHandSwingProgress(this.lastHandSwingProgress);
                accessor.bbs$setHandSwingProgress(this.handSwingProgress);
            }

            this.player.handSwinging = this.handSwinging;
            this.player.handSwingTicks = this.handSwingTicks;

            if (this.heldItemRenderer != null)
            {
                this.heldItemRenderer.bbs$setMainHand(this.heldRendererMainHand);
                this.heldItemRenderer.bbs$setOffHand(this.heldRendererOffHand);
                this.heldItemRenderer.bbs$setEquipProgressMainHand(this.heldRendererEquipProgressMainHand);
                this.heldItemRenderer.bbs$setPrevEquipProgressMainHand(this.heldRendererPrevEquipProgressMainHand);
                this.heldItemRenderer.bbs$setEquipProgressOffHand(this.heldRendererEquipProgressOffHand);
                this.heldItemRenderer.bbs$setPrevEquipProgressOffHand(this.heldRendererPrevEquipProgressOffHand);
            }
        }
    }
}
