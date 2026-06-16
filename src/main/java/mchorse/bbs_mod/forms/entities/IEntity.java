package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.AABB;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LimbAnimator;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Interface that provides access to an "Entity" within forms for rendering
 * and updating.
 */
public interface IEntity
{
    public void setWorld(World world);

    public World getWorld();

    public Form getForm();

    public void setForm(Form form);

    public ItemStack getEquipmentStack(EquipmentSlot slot);

    public void setEquipmentStack(EquipmentSlot slot, ItemStack stack);

    public int getSelectedSlot();

    public default void setSelectedSlot(int slot)
    {}

    public boolean isSneaking();

    public void setSneaking(boolean sneaking);

    public boolean isSprinting();

    public void setSprinting(boolean sprinting);

    public boolean isOnGround();

    public void setOnGround(boolean ground);

    public void swingArm();

    public float getHandSwingProgress(float tickDelta);

    public int getAge();

    public void setAge(int ticks);

    public float getFallDistance();

    public void setFallDistance(float fallDistance);

    public int getHurtTimer();

    public void setHurtTimer(int hurtTimer);

    public default float getHealth()
    {
        return 20F;
    }

    public default void setHealth(float health)
    {}

    public default int getDeathTime()
    {
        return 0;
    }

    public default void setDeathTime(int deathTime)
    {}

    public double getX();

    public double getPrevX();

    public void setPrevX(double x);

    public double getY();

    public double getPrevY();

    public void setPrevY(double y);

    public double getZ();

    public double getPrevZ();

    public void setPrevZ(double z);

    public void setPosition(double x, double y, double z);

    public double getEyeHeight();

    public Vec3d getVelocity();

    public void setVelocity(float x, float y, float z);

    public float getYaw();

    public float getPrevYaw();

    public void setYaw(float yaw);

    public void setPrevYaw(float prevYaw);

    public float getHeadYaw();

    public float getPrevHeadYaw();

    public void setHeadYaw(float headYaw);

    public void setPrevHeadYaw(float prevHeadYaw);

    public float getPitch();

    public float getPrevPitch();

    public void setPitch(float pitch);

    public void setPrevPitch(float prevPitch);

    public float getBodyYaw();

    public float getPrevBodyYaw();

    public float getPrevPrevBodyYaw();

    public void setBodyYaw(float bodyYaw);

    public void setPrevBodyYaw(float prevBodyYaw);

    public void setPrevPrevBodyYaw(float prevPrevBodyYaw);

    public float[] getExtraVariables();

    public float[] getPrevExtraVariables();

    public AABB getPickingHitbox();

    public void update();

    public default void copy(IEntity entity)
    {
        this.setForm(entity.getForm());

        this.setSneaking(entity.isSneaking());
        this.setSprinting(entity.isSprinting());
        this.setOnGround(entity.isOnGround());
        this.setFallDistance(entity.getFallDistance());
        this.setHurtTimer(entity.getHurtTimer());
        this.setHealth(entity.getHealth());
        this.setDeathTime(entity.getDeathTime());

        this.setPrevX(entity.getPrevX());
        this.setPrevY(entity.getPrevY());
        this.setPrevZ(entity.getPrevZ());
        this.setPosition(entity.getX(), entity.getY(), entity.getZ());

        this.setPrevYaw(entity.getPrevYaw());
        this.setPrevHeadYaw(entity.getPrevHeadYaw());
        this.setPrevPitch(entity.getPrevPitch());
        this.setPrevBodyYaw(entity.getPrevBodyYaw());
        this.setPrevPrevBodyYaw(entity.getPrevPrevBodyYaw());

        this.setYaw(entity.getYaw());
        this.setHeadYaw(entity.getHeadYaw());
        this.setPitch(entity.getPitch());
        this.setBodyYaw(entity.getBodyYaw());

        this.setVelocity((float) entity.getVelocity().x, (float) entity.getVelocity().y, (float) entity.getVelocity().z);

        float[] extraVariables = this.getExtraVariables();
        float[] prevExtraVariables = this.getPrevExtraVariables();

        for (int i = 0; i < extraVariables.length; i++)
        {
            extraVariables[i] = entity.getExtraVariables()[i];
            prevExtraVariables[i] = entity.getPrevExtraVariables()[i];
        }
    }

    public LimbAnimator getLimbAnimator();

    public float getLimbPos(float tickDelta);

    public float getLimbSpeed(float tickDelta);

    /* Swimming */

    public float getLeaningPitch(float tickDelta);

    public boolean isTouchingWater();

    public EntityPose getEntityPose();

    public int getRoll();

    public boolean isFallFlying();

    public Vec3d getRotationVec(float transition);

    public Vec3d lerpVelocity(float transition);

    public boolean isUsingRiptide();

    /* ---- Item use + hand swing state (recorded into ReplayKeyframes,
     *      applied back during playback so actor entities show bow-draw,
     *      eating, fishing, crossbow-charge, and attack swing animations
     *      exactly as they happened during recording). All methods are
     *      defaulted to safe no-ops here so existing IEntity implementations
     *      don't break — MCEntity overrides them with real LivingEntity
     *      field access via {@code LivingEntityAccessor}. ---- */

    /** True if the underlying entity has an active item use ongoing
     *  (drawing bow, eating, fishing, etc.). */
    public default boolean isUsingItem()
    {
        return false;
    }

    /** 0 = main hand, 1 = off hand, -1 = none / not using. */
    public default int getActiveHandIndex()
    {
        return -1;
    }

    /** Ticks of item-use elapsed since {@code setCurrentHand}. Renderer
     *  reads this for bow draw progress, food bite cycle, etc. */
    public default int getItemUseTime()
    {
        return 0;
    }

    /**
     * Apply a captured item-use state. {@code using == false} ends use;
     * {@code using == true} ensures a use is active on {@code handIndex}
     * and overrides the underlying {@code itemUseTimeLeft} so the visual
     * progress matches what was recorded. Idempotent — safe to call every
     * tick of playback.
     */
    public default void setItemUseState(boolean using, int handIndex, int useTime)
    {}

    /** Whether the underlying entity is mid-swing this tick. */
    public default boolean isHandSwinging()
    {
        return false;
    }

    /** Current tick within the swing animation (0 to {@code handSwingDuration}). */
    public default int getHandSwingTicks()
    {
        return 0;
    }

    /** 0 = main hand, 1 = off hand. Caller's responsibility to track the
     *  hand alongside the tick count — MC stores the swung hand on
     *  {@code preferredHand} (private) which we don't bother accessing
     *  here; we infer from the recorded value instead. */
    public default int getSwingHandIndex()
    {
        return 0;
    }

    /**
     * Apply a captured hand-swing state. Setting {@code swinging == true}
     * with {@code swingTicks == 0} starts a fresh swing in {@code handIndex};
     * non-zero ticks force the visual progress mid-swing (used for
     * frame-accurate playback of attacks that the user landed during
     * recording).
     */
    public default void setHandSwingState(boolean swinging, int swingTicks, int handIndex)
    {}
}
