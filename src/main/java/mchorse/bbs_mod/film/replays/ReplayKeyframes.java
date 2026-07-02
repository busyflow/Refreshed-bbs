package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.mixin.LimbAnimatorAccessor;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LimbAnimator;
import net.minecraft.item.ItemStack;
import org.joml.Vector2d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ReplayKeyframes extends ValueGroup
{
    public static final String GROUP_POSITION = "position";
    public static final String GROUP_ROTATION = "rotation";
    public static final String GROUP_LEFT_STICK = "lstick";
    public static final String GROUP_RIGHT_STICK = "rstick";
    public static final String GROUP_TRIGGERS = "triggers";
    public static final String GROUP_EXTRA1 = "extra1";
    public static final String GROUP_EXTRA2 = "extra2";
    public static final String GROUP_TRANSFORM = "transform";
    public static final String FIRST_PERSON_MAIN_HAND = "first_person_main_hand";
    public static final String FIRST_PERSON_OFF_HAND = "first_person_off_hand";

    public static final List<String> CURATED_CHANNELS = Arrays.asList("x", "y", "z", "pitch", "yaw", "headYaw", "bodyYaw", "sneaking", "sprinting", "item_main_hand", "item_off_hand", "item_head", "item_chest", "item_legs", "item_feet", "selected_slot", "stick_lx", "stick_ly", "stick_rx", "stick_ry", "trigger_l", "trigger_r", "extra1_x", "extra1_y", "extra2_x", "extra2_y", "grounded", "damage", "health", "death_time", "vX", "vY", "vZ", "is_using_item", "using_hand", "use_time", "hand_swing_ticks", "swing_hand", "mining", "mining_x", "mining_y", "mining_z");

    public final KeyframeChannel<Double> x = new KeyframeChannel<>("x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> y = new KeyframeChannel<>("y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> z = new KeyframeChannel<>("z", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> vX = new KeyframeChannel<>("vX", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> vY = new KeyframeChannel<>("vY", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> vZ = new KeyframeChannel<>("vZ", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> yaw = new KeyframeChannel<>("yaw", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> pitch = new KeyframeChannel<>("pitch", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> headYaw = new KeyframeChannel<>("headYaw", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> bodyYaw = new KeyframeChannel<>("bodyYaw", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> sneaking = new KeyframeChannel<>("sneaking", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> sprinting = new KeyframeChannel<>("sprinting", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> walk = new KeyframeChannel<>("walk", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> grounded = new KeyframeChannel<>("grounded", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> fall = new KeyframeChannel<>("fall", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> damage = new KeyframeChannel<>("damage", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> health = new KeyframeChannel<>("health", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> deathTime = new KeyframeChannel<>("death_time", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> stickLeftX = new KeyframeChannel<>("stick_lx", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> stickLeftY = new KeyframeChannel<>("stick_ly", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> stickRightX = new KeyframeChannel<>("stick_rx", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> stickRightY = new KeyframeChannel<>("stick_ry", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> triggerLeft = new KeyframeChannel<>("trigger_l", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> triggerRight = new KeyframeChannel<>("trigger_r", KeyframeFactories.DOUBLE);

    /* Miscellaneous animatable keyframe channels */
    public final KeyframeChannel<Double> extra1X = new KeyframeChannel<>("extra1_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> extra1Y = new KeyframeChannel<>("extra1_y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> extra2X = new KeyframeChannel<>("extra2_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> extra2Y = new KeyframeChannel<>("extra2_y", KeyframeFactories.DOUBLE);

    /* Item-use lifecycle: drives bow draw, eating, fishing-rod cast,
     * crossbow charge animations on the actor during playback. The
     * triplet ({@code isUsingItem}, {@code usingHand}, {@code useTime})
     * mirrors LivingEntity.isUsingItem() + getActiveHand() + getItemUseTime()
     * captured at record-time. */
    public final KeyframeChannel<Double> isUsingItem = new KeyframeChannel<>("is_using_item", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> usingHand = new KeyframeChannel<>("using_hand", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> useTime = new KeyframeChannel<>("use_time", KeyframeFactories.DOUBLE);

    /* Hand swing — captures the attack animation cycle precisely so
     * replays of you punching / mining mid-air look frame-identical to
     * what you actually did. {@code handSwingTicks > 0} means actively
     * swinging this tick; {@code swingHand} is which hand swung. */
    public final KeyframeChannel<Double> handSwingTicks = new KeyframeChannel<>("hand_swing_ticks", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> swingHand = new KeyframeChannel<>("swing_hand", KeyframeFactories.DOUBLE);

    /* Mining state — drives the block-mining particle stream on the
     * actor during playback so first-person playback shows the small
     * "chipping" particles you saw while recording, not just the big
     * block-break burst at the end. {@code mining > 0.5} means the
     * actor was actively breaking a block this tick; the next three
     * are the world coords of that block. Populated from
     * {@code ClientPlayerInteractionManager} in {@code Recorder.update()}
     * (client-only access), not from the IEntity wrapper. */
    public final KeyframeChannel<Double> mining = new KeyframeChannel<>("mining", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> miningX = new KeyframeChannel<>("mining_x", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> miningY = new KeyframeChannel<>("mining_y", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> miningZ = new KeyframeChannel<>("mining_z", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<ItemStack> mainHand = new KeyframeChannel<>("item_main_hand", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> offHand = new KeyframeChannel<>("item_off_hand", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorHead = new KeyframeChannel<>("item_head", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorChest = new KeyframeChannel<>("item_chest", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorLegs = new KeyframeChannel<>("item_legs", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<ItemStack> armorFeet = new KeyframeChannel<>("item_feet", KeyframeFactories.ITEM_STACK);
    public final KeyframeChannel<Integer> selectedSlot = new KeyframeChannel<>("selected_slot", KeyframeFactories.INTEGER);
    public final KeyframeChannel<Transform> firstPersonMainHand = new KeyframeChannel<>(FIRST_PERSON_MAIN_HAND, KeyframeFactories.TRANSFORM);
    public final KeyframeChannel<Transform> firstPersonOffHand = new KeyframeChannel<>(FIRST_PERSON_OFF_HAND, KeyframeFactories.TRANSFORM);

    public ReplayKeyframes(String id)
    {
        super(id);

        this.add(this.x);
        this.add(this.y);
        this.add(this.z);
        this.add(this.vX);
        this.add(this.vY);
        this.add(this.vZ);
        this.add(this.yaw);
        this.add(this.pitch);
        this.add(this.headYaw);
        this.add(this.bodyYaw);
        this.add(this.sneaking);
        this.add(this.sprinting);
        this.add(this.walk);
        this.add(this.grounded);
        this.add(this.fall);
        this.add(this.damage);
        this.add(this.health);
        this.add(this.deathTime);
        this.add(this.stickLeftX);
        this.add(this.stickLeftY);
        this.add(this.stickRightX);
        this.add(this.stickRightY);
        this.add(this.triggerLeft);
        this.add(this.triggerRight);
        this.add(this.extra1X);
        this.add(this.extra1Y);
        this.add(this.extra2X);
        this.add(this.extra2Y);

        this.add(this.isUsingItem);
        this.add(this.usingHand);
        this.add(this.useTime);
        this.add(this.handSwingTicks);
        this.add(this.swingHand);

        this.add(this.mining);
        this.add(this.miningX);
        this.add(this.miningY);
        this.add(this.miningZ);

        this.add(this.mainHand);
        this.add(this.offHand);
        this.add(this.armorHead);
        this.add(this.armorChest);
        this.add(this.armorLegs);
        this.add(this.armorFeet);
        this.add(this.selectedSlot);
        this.add(this.firstPersonMainHand);
        this.add(this.firstPersonOffHand);
    }

    public List<KeyframeChannel<?>> getChannels()
    {
        ArrayList<KeyframeChannel<?>> channels = new ArrayList<>();

        for (BaseValue baseValue : this.getAll())
        {
            if (baseValue instanceof KeyframeChannel<?> channel)
            {
                channels.add(channel);
            }
        }

        return channels;
    }

    public void shift(float tick)
    {
        for (KeyframeChannel<?> channel : this.getChannels())
        {
            for (Keyframe<?> keyframe : channel.getKeyframes())
            {
                keyframe.setTick(keyframe.getTick() + tick);
            }
        }
    }

    public void copyOver(ReplayKeyframes keyframes, int tick)
    {
        for (KeyframeChannel<?> channel : this.getChannels())
        {
            BaseValue keyframe = keyframes.get(channel.getId());

            if (keyframe instanceof KeyframeChannel<?> keyframeChannel)
            {
                channel.copyOver(keyframeChannel, tick);
            }
        }
    }

    public void record(int tick, IEntity entity, List<String> groups)
    {
        boolean empty = groups == null || groups.isEmpty();
        boolean position = empty || groups.contains(GROUP_POSITION);
        boolean rotation = empty || groups.contains(GROUP_ROTATION);
        boolean leftStick = empty || groups.contains(GROUP_LEFT_STICK);
        boolean rightStick = empty || groups.contains(GROUP_RIGHT_STICK);
        boolean triggers = empty || groups.contains(GROUP_TRIGGERS);
        boolean extra1 = empty || groups.contains(GROUP_EXTRA1);
        boolean extra2 = empty || groups.contains(GROUP_EXTRA2);

        /* Per-channel lock — when the user has clicked the lock icon on
         * a dope-sheet row, that channel's {@code locked} flag is true
         * and the recorder leaves whatever keyframes the user already
         * authored on it untouched. Lets you paint armor / hand items /
         * specific yaw values onto a replay and re-record body motion
         * without the live player's gear or rotation clobbering your
         * locked frames. See {@code KeyframeChannel.locked}. */

        /* Position and rotation */
        if (position)
        {
            if (!this.x.locked) this.x.insert(tick, entity.getX());
            if (!this.y.locked) this.y.insert(tick, entity.getY());
            if (!this.z.locked) this.z.insert(tick, entity.getZ());

            if (!this.vX.locked) this.vX.insert(tick, entity.getVelocity().x);
            if (!this.vY.locked) this.vY.insert(tick, entity.getVelocity().y);
            if (!this.vZ.locked) this.vZ.insert(tick, entity.getVelocity().z);

            if (!this.fall.locked) this.fall.insert(tick, (double) entity.getFallDistance());
        }

        if (!this.sneaking.locked) this.sneaking.insert(tick, entity.isSneaking() ? 1D : 0D);
        if (!this.sprinting.locked) this.sprinting.insert(tick, entity.isSprinting() ? 1D : 0D);
        if (!this.grounded.locked) this.grounded.insert(tick, entity.isOnGround() ? 1D : 0D);
        if (!this.damage.locked) this.damage.insert(tick, (double) entity.getHurtTimer());
        if (!this.health.locked) this.health.insert(tick, (double) entity.getHealth());
        if (!this.deathTime.locked) this.deathTime.insert(tick, (double) entity.getDeathTime());

        if (rotation)
        {
            if (!this.yaw.locked) this.yaw.insert(tick, (double) entity.getYaw());
            if (!this.pitch.locked) this.pitch.insert(tick, (double) entity.getPitch());
            if (!this.headYaw.locked) this.headYaw.insert(tick, (double) entity.getHeadYaw());
            if (!this.bodyYaw.locked) this.bodyYaw.insert(tick, (double) entity.getBodyYaw());
        }

        float[] sticks = entity.getExtraVariables();

        if (leftStick)
        {
            if (!this.stickLeftX.locked) this.stickLeftX.insert(tick, (double) sticks[0]);
            if (!this.stickLeftY.locked) this.stickLeftY.insert(tick, (double) sticks[1]);
        }

        if (rightStick)
        {
            if (!this.stickRightX.locked) this.stickRightX.insert(tick, (double) sticks[2]);
            if (!this.stickRightY.locked) this.stickRightY.insert(tick, (double) sticks[3]);
        }

        if (triggers)
        {
            if (!this.triggerLeft.locked) this.triggerLeft.insert(tick, (double) sticks[4]);
            if (!this.triggerRight.locked) this.triggerRight.insert(tick, (double) sticks[5]);
        }

        if (extra1)
        {
            if (!this.extra1X.locked) this.extra1X.insert(tick, (double) sticks[6]);
            if (!this.extra1Y.locked) this.extra1Y.insert(tick, (double) sticks[7]);
        }

        if (extra2)
        {
            if (!this.extra2X.locked) this.extra2X.insert(tick, (double) sticks[8]);
            if (!this.extra2Y.locked) this.extra2Y.insert(tick, (double) sticks[9]);
        }

        if (empty)
        {
            if (!this.mainHand.locked) this.mainHand.insert(tick, entity.getEquipmentStack(EquipmentSlot.MAINHAND).copy());
            if (!this.offHand.locked) this.offHand.insert(tick, entity.getEquipmentStack(EquipmentSlot.OFFHAND).copy());
            if (!this.armorHead.locked) this.armorHead.insert(tick, entity.getEquipmentStack(EquipmentSlot.HEAD).copy());
            if (!this.armorChest.locked) this.armorChest.insert(tick, entity.getEquipmentStack(EquipmentSlot.CHEST).copy());
            if (!this.armorLegs.locked) this.armorLegs.insert(tick, entity.getEquipmentStack(EquipmentSlot.LEGS).copy());
            if (!this.armorFeet.locked) this.armorFeet.insert(tick, entity.getEquipmentStack(EquipmentSlot.FEET).copy());
            if (!this.selectedSlot.locked) this.insertSelectedSlot(tick, entity.getSelectedSlot());
        }

        /* Item-use + hand-swing capture. The handIndex defaults to 0
         * (main hand) when not currently using/swinging — that's a safe
         * filler because the is_using_item channel gates whether
         * usingHand is even looked at on apply. Recording these
         * unconditionally keeps the channels populated even when use
         * isn't active so the simplifier can compress contiguous zeros
         * to a single keyframe. */
        if (!this.isUsingItem.locked) this.isUsingItem.insert(tick, entity.isUsingItem() ? 1D : 0D);
        if (!this.usingHand.locked) this.usingHand.insert(tick, (double) Math.max(0, entity.getActiveHandIndex()));
        if (!this.useTime.locked) this.useTime.insert(tick, (double) entity.getItemUseTime());
        if (!this.handSwingTicks.locked) this.handSwingTicks.insert(tick, (double) entity.getHandSwingTicks());
        if (!this.swingHand.locked) this.swingHand.insert(tick, (double) entity.getSwingHandIndex());
    }

    public void apply(int tick, IEntity entity)
    {
        this.apply(tick, entity, null);
    }

    /**
     * Apply a frame at given tick on the given entity.
     */
    public void apply(int tick, IEntity entity, List<String> groups)
    {
        boolean empty = groups == null || groups.isEmpty();
        boolean position = empty || !groups.contains(GROUP_POSITION);
        boolean rotation = empty || !groups.contains(GROUP_ROTATION);
        boolean leftStick = empty || !groups.contains(GROUP_LEFT_STICK);
        boolean rightStick = empty || !groups.contains(GROUP_RIGHT_STICK);
        boolean triggers = empty || !groups.contains(GROUP_TRIGGERS);
        boolean extra1 = empty || !groups.contains(GROUP_EXTRA1);
        boolean extra2 = empty || !groups.contains(GROUP_EXTRA2);

        if (position)
        {
            entity.setVelocity(this.vX.interpolate(tick).floatValue(), this.vY.interpolate(tick).floatValue(), this.vZ.interpolate(tick).floatValue());
            entity.setFallDistance(this.fall.interpolate(tick).floatValue());

            KeyframeSegment<Double> x = this.x.findSegment(tick);
            Vector2d xx = this.getPrev(x, this.x.interpolate(tick - 1), tick);
            KeyframeSegment<Double> y = this.y.findSegment(tick);
            Vector2d yy = this.getPrev(y, this.y.interpolate(tick - 1), tick);
            KeyframeSegment<Double> z = this.z.findSegment(tick);
            Vector2d zz = this.getPrev(z, this.z.interpolate(tick - 1), tick);

            entity.setPosition(xx.x, yy.x, zz.x);
            entity.setPrevX(xx.y);
            entity.setPrevY(yy.y);
            entity.setPrevZ(zz.y);
        }

        if (rotation)
        {
            KeyframeSegment<Double> yaw = this.yaw.findSegment(tick);
            Vector2d yyaw = this.getPrev(yaw, this.yaw.interpolate(tick - 1), tick);
            KeyframeSegment<Double> pitch = this.pitch.findSegment(tick);
            Vector2d ppitch = this.getPrev(pitch, this.pitch.interpolate(tick - 1), tick);
            KeyframeSegment<Double> headYaw = this.headYaw.findSegment(tick);
            Vector2d hheadYaw = this.getPrev(headYaw, this.headYaw.interpolate(tick - 1), tick);
            KeyframeSegment<Double> bodyYaw = this.bodyYaw.findSegment(tick);
            Vector2d bbodyYaw = this.getPrev(bodyYaw, this.bodyYaw.interpolate(tick - 1), tick);

            entity.setYaw((float) yyaw.x);
            entity.setPitch((float) ppitch.x);
            entity.setHeadYaw((float) hheadYaw.x);
            entity.setBodyYaw((float) bbodyYaw.x);

            entity.setPrevYaw((float) yyaw.y);
            entity.setPrevPitch((float) ppitch.y);
            entity.setPrevHeadYaw((float) hheadYaw.y);
            entity.setPrevBodyYaw((float) bbodyYaw.y);
        }

        /* Motion and fall distance */
        entity.setSneaking(this.sneaking.interpolate(tick) != 0D);
        entity.setSprinting(this.sprinting.interpolate(tick) != 0D);
        entity.setOnGround(this.grounded.interpolate(tick) != 0D);
        entity.setHurtTimer(this.damage.interpolate(tick).intValue());
        if (!this.health.isEmpty()) entity.setHealth(this.health.interpolate(tick).floatValue());
        if (!this.deathTime.isEmpty()) entity.setDeathTime(this.deathTime.interpolate(tick).intValue());

        /* Forced walk animation — when the "walk" channel has any keyframes,
         * override the LimbAnimator so the limbs swing at the keyframed rate
         * regardless of whether the entity is actually moving. The keyframe
         * value is normalised: 0 = idle, 0.5 = half vanilla walk pace,
         * 1 = vanilla Minecraft walk pace; values above 1 keep scaling
         * linearly past vanilla (up to a generous cap) so you can drive
         * run / sprint cadence and faster. Internally the LimbAnimator's
         * "speed" tops out around 0.4 at vanilla walk, so the keyframe is
         * multiplied by that. The
         * per-tick advance the animator just did (movement-based) is
         * subtracted so pos increments by exactly the forced value instead. */
        if (!this.walk.isEmpty())
        {
            LimbAnimator anim = entity.getLimbAnimator();

            if (anim instanceof LimbAnimatorAccessor accessor)
            {
                final float vanillaWalkLimbSpeed = 0.4F;

                float walkValue = this.walk.interpolate(tick).floatValue();
                float prevWalkValue = this.walk.interpolate(tick - 1).floatValue();

                /* Cap only at a generous upper bound rather than 1. The old
                 * ceiling of 1 (= vanilla walk pace) made every higher value
                 * look identical — that's the "speed caps around 2 and won't
                 * go faster" the user hit. Allowing up to maxWalk lets the
                 * limb cycle reach run / sprint cadence and beyond, while
                 * still rejecting runaway values. */
                final float maxWalk = 10F;

                if (walkValue < 0F) walkValue = 0F;
                if (walkValue > maxWalk) walkValue = maxWalk;
                if (prevWalkValue < 0F) prevWalkValue = 0F;
                if (prevWalkValue > maxWalk) prevWalkValue = maxWalk;

                float forcedSpeed = walkValue * vanillaWalkLimbSpeed;
                float forcedPrevSpeed = prevWalkValue * vanillaWalkLimbSpeed;

                accessor.setPos(accessor.getPos() - accessor.getSpeed() + forcedSpeed);
                accessor.setPrevSpeed(forcedPrevSpeed);
                accessor.setSpeed(forcedSpeed);
            }
        }

        float[] sticks = entity.getExtraVariables();

        if (leftStick)
        {
            sticks[0] = this.stickLeftX.interpolate(tick).floatValue();
            sticks[1] = this.stickLeftY.interpolate(tick).floatValue();
        }

        if (rightStick)
        {
            sticks[2] = this.stickRightX.interpolate(tick).floatValue();
            sticks[3] = this.stickRightY.interpolate(tick).floatValue();
        }

        if (triggers)
        {
            sticks[4] = this.triggerLeft.interpolate(tick).floatValue();
            sticks[5] = this.triggerRight.interpolate(tick).floatValue();
        }

        if (extra1)
        {
            sticks[6] = this.extra1X.interpolate(tick).floatValue();
            sticks[7] = this.extra1Y.interpolate(tick).floatValue();
        }

        if (extra2)
        {
            sticks[8] = this.extra2X.interpolate(tick).floatValue();
            sticks[9] = this.extra2Y.interpolate(tick).floatValue();
        }

        entity.setEquipmentStack(EquipmentSlot.MAINHAND, this.mainHand.interpolate(tick));
        entity.setEquipmentStack(EquipmentSlot.OFFHAND, this.offHand.interpolate(tick));
        entity.setEquipmentStack(EquipmentSlot.HEAD, this.armorHead.interpolate(tick));
        entity.setEquipmentStack(EquipmentSlot.CHEST, this.armorChest.interpolate(tick));
        entity.setEquipmentStack(EquipmentSlot.LEGS, this.armorLegs.interpolate(tick));
        entity.setEquipmentStack(EquipmentSlot.FEET, this.armorFeet.interpolate(tick));

        if (!this.selectedSlot.isEmpty())
        {
            entity.setSelectedSlot(this.getSelectedSlotAt(tick, entity.getSelectedSlot()));
        }

        /* Item-use + hand-swing playback. Gate on "channel populated"
         * so old replays without these recorded don't constantly clear
         * any state we might want to inject some other way (no-op for
         * new recordings since they always populate these). The order
         * matters here: equipment is set first (above) so when
         * setItemUseState calls LivingEntity.setCurrentHand the
         * correct item is already in hand. */
        if (!this.isUsingItem.isEmpty())
        {
            boolean usingNow = this.isUsingItem.interpolate(tick).doubleValue() > 0.5;
            int handIndex = (int) Math.round(this.usingHand.interpolate(tick).doubleValue());
            int useTimeTicks = (int) Math.round(this.useTime.interpolate(tick).doubleValue());

            entity.setItemUseState(usingNow, handIndex, useTimeTicks);
        }

        if (!this.handSwingTicks.isEmpty())
        {
            int swingTicks = (int) Math.round(this.handSwingTicks.interpolate(tick).doubleValue());
            int handIndex = (int) Math.round(this.swingHand.interpolate(tick).doubleValue());

            entity.setHandSwingState(swingTicks > 0, swingTicks, handIndex);
        }
    }

    public int getSelectedSlotAt(float tick, int fallback)
    {
        this.forceSelectedSlotConstant();

        if (this.selectedSlot.isEmpty())
        {
            return this.clampSelectedSlot(fallback);
        }

        Keyframe<Integer> selected = null;
        List<Keyframe<Integer>> keyframes = this.selectedSlot.getKeyframes();

        for (Keyframe<Integer> keyframe : keyframes)
        {
            if (keyframe.getTick() > tick)
            {
                break;
            }

            selected = keyframe;
        }

        if (selected == null)
        {
            selected = keyframes.get(0);
        }

        return this.clampSelectedSlot(selected.getValue());
    }

    public void forceSelectedSlotConstant()
    {
        for (Keyframe<Integer> keyframe : this.selectedSlot.getKeyframes())
        {
            if (keyframe.getInterpolation().getInterp() != Interpolations.CONST)
            {
                keyframe.getInterpolation().setInterp(Interpolations.CONST);
            }
        }
    }

    private void insertSelectedSlot(int tick, int slot)
    {
        this.selectedSlot.insert(tick, this.clampSelectedSlot(slot));
        this.forceSelectedSlotConstant();
    }

    private int clampSelectedSlot(int slot)
    {
        return Math.max(0, Math.min(8, slot));
    }

    /**
     * Force teleportation for the previous keyframe being constant
     */
    private Vector2d getPrev(KeyframeSegment<Double> frame, double prev, int tick)
    {
        if (frame == null)
        {
            return new Vector2d(prev, prev);
        }

        IInterp interp = frame.a.getInterpolation().getInterp();
        Double interpolated = frame.createInterpolated();

        /*  */
        if (interp == Interpolations.CONST || interp == Interpolations.STEP)
        {
            if (interpolated != null)
            {
                prev = interpolated;
            }

            return new Vector2d(prev, prev);
        }

        if (frame.preA != frame.a && frame.a.getTick() == tick && (frame.preA.getInterpolation().getInterp() == Interpolations.CONST || frame.preA.getInterpolation().getInterp() == Interpolations.STEP))
        {
            if (interpolated != null)
            {
                prev = interpolated;
            }

            return new Vector2d(prev, prev);
        }

        return new Vector2d(interpolated == null ? prev : interpolated, prev);
    }
}
