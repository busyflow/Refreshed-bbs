package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.mixin.LivingEntityAccessor;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.utils.AABB;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LimbAnimator;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

public class MCEntity implements IEntity
{
    private Entity mcEntity;

    private float prevPrevBodyYaw;
    private Vec3d lastVelocity = Vec3d.ZERO;

    private float[] extraVariables = new float[10];
    private float[] prevExtraVariables = new float[10];

    public MCEntity(Entity mcEntity)
    {
        this.mcEntity = mcEntity;
    }

    public Entity getMcEntity()
    {
        return this.mcEntity;
    }

    @Override
    public void setWorld(World world)
    {}

    @Override
    public World getWorld()
    {
        return this.mcEntity.getWorld();
    }

    @Override
    public Form getForm()
    {
        Morph morph = Morph.getMorph(this.mcEntity);

        return morph == null ? null : morph.getForm();
    }

    @Override
    public void setForm(Form form)
    {
        Morph morph = Morph.getMorph(this.mcEntity);

        if (morph != null)
        {
            morph.setForm(form);
        }
    }

    @Override
    public ItemStack getEquipmentStack(EquipmentSlot slot)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.getEquippedStack(slot);
        }

        return ItemStack.EMPTY;
    }

    @Override
    public void setEquipmentStack(EquipmentSlot slot, ItemStack stack)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            living.equipStack(slot, stack == null ? ItemStack.EMPTY : stack);
        }
    }

    @Override
    public int getSelectedSlot()
    {
        if (this.mcEntity instanceof PlayerEntity player)
        {
            return player.getInventory().selectedSlot;
        }

        return 0;
    }

    @Override
    public void setSelectedSlot(int slot)
    {
        if (this.mcEntity instanceof PlayerEntity player)
        {
            player.getInventory().selectedSlot = Math.floorMod(slot, 9);
        }
    }

    @Override
    public boolean isSneaking()
    {
        return this.mcEntity.isSneaking();
    }

    @Override
    public void setSneaking(boolean sneaking)
    {
        this.mcEntity.setSneaking(sneaking);
    }

    @Override
    public boolean isSprinting()
    {
        return this.mcEntity.isSprinting();
    }

    @Override
    public void setSprinting(boolean sprinting)
    {
        this.mcEntity.setSprinting(sprinting);
    }

    @Override
    public boolean isOnGround()
    {
        return this.mcEntity.isOnGround();
    }

    @Override
    public void setOnGround(boolean ground)
    {
        this.mcEntity.setOnGround(ground);
    }

    @Override
    public void swingArm()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            /* Skip when the entity is already mid-swing so the swing animation
             * stays continuous. Vanilla's swingHand allows re-triggering once
             * handSwingTicks passes duration/2, but during replay playback the
             * same SwipeActionClip fires on both the server (sends an animation
             * packet) and the client (this path) and the two ends often land
             * in the swing's second half, causing the arm to visibly snap back
             * to the start of the swing for a split second. */
            if (!living.handSwinging)
            {
                living.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    @Override
    public float getHandSwingProgress(float tickDelta)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.getHandSwingProgress(tickDelta);
        }

        return 0F;
    }

    @Override
    public int getAge()
    {
        return this.mcEntity.age;
    }

    @Override
    public void setAge(int ticks)
    {
        this.mcEntity.age = ticks;
    }

    @Override
    public float getFallDistance()
    {
        return this.mcEntity.fallDistance;
    }

    @Override
    public void setFallDistance(float fallDistance)
    {
        this.mcEntity.fallDistance = fallDistance;
    }

    @Override
    public int getHurtTimer()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.hurtTime;
        }

        return 0;
    }

    @Override
    public void setHurtTimer(int hurtTimer)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            living.hurtTime = hurtTimer;
        }
    }

    @Override
    public float getHealth()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.getHealth();
        }

        return 20F;
    }

    @Override
    public void setHealth(float health)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            living.setHealth(health);
        }
    }

    @Override
    public int getDeathTime()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.deathTime;
        }

        return 0;
    }

    @Override
    public void setDeathTime(int deathTime)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            living.deathTime = Math.max(0, deathTime);
        }
    }

    @Override
    public double getX()
    {
        return this.mcEntity.getX();
    }

    @Override
    public double getPrevX()
    {
        return this.mcEntity.prevX;
    }

    @Override
    public void setPrevX(double x)
    {
        this.mcEntity.prevX = x;
    }

    @Override
    public double getY()
    {
        return this.mcEntity.getY();
    }

    @Override
    public double getPrevY()
    {
        return this.mcEntity.prevY;
    }

    @Override
    public void setPrevY(double y)
    {
        this.mcEntity.prevY = y;
    }

    @Override
    public double getZ()
    {
        return this.mcEntity.getZ();
    }

    @Override
    public double getPrevZ()
    {
        return this.mcEntity.prevZ;
    }

    @Override
    public void setPrevZ(double z)
    {
        this.mcEntity.prevZ = z;
    }

    @Override
    public void setPosition(double x, double y, double z)
    {
        this.mcEntity.setPosition(x, y, z);
    }

    @Override
    public double getEyeHeight()
    {
        return this.mcEntity.getEyeHeight(this.mcEntity.getPose());
    }

    @Override
    public Vec3d getVelocity()
    {
        return this.mcEntity.getVelocity();
    }

    @Override
    public void setVelocity(float x, float y, float z)
    {
        this.mcEntity.setVelocity(x, y, z);
    }

    @Override
    public float getYaw()
    {
        return this.mcEntity.getYaw();
    }

    @Override
    public float getPrevYaw()
    {
        return this.mcEntity.prevYaw;
    }

    @Override
    public void setYaw(float yaw)
    {
        this.mcEntity.setYaw(yaw);
    }

    @Override
    public void setPrevYaw(float prevYaw)
    {
        this.mcEntity.prevYaw = prevYaw;
    }

    @Override
    public float getHeadYaw()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.getHeadYaw();
        }

        return this.mcEntity.getYaw();
    }

    @Override
    public float getPrevHeadYaw()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.prevHeadYaw;
        }

        return this.mcEntity.prevYaw;
    }

    @Override
    public void setHeadYaw(float headYaw)
    {
        this.mcEntity.setHeadYaw(headYaw);
    }

    @Override
    public void setPrevHeadYaw(float prevHeadYaw)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            living.prevHeadYaw = prevHeadYaw;
        }
    }

    @Override
    public float getPitch()
    {
        return this.mcEntity.getPitch();
    }

    @Override
    public float getPrevPitch()
    {
        return this.mcEntity.prevPitch;
    }

    @Override
    public void setPitch(float pitch)
    {
        this.mcEntity.setPitch(pitch);
    }

    @Override
    public void setPrevPitch(float prevPitch)
    {
        this.mcEntity.prevPitch = prevPitch;
    }

    @Override
    public float getBodyYaw()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.bodyYaw;
        }

        return this.getHeadYaw();
    }

    @Override
    public float getPrevBodyYaw()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.prevBodyYaw;
        }

        return this.getPrevHeadYaw();
    }

    @Override
    public float getPrevPrevBodyYaw()
    {
        return this.prevPrevBodyYaw;
    }

    @Override
    public void setBodyYaw(float bodyYaw)
    {
        this.mcEntity.setBodyYaw(bodyYaw);
    }

    @Override
    public void setPrevBodyYaw(float prevBodyYaw)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            living.prevBodyYaw = prevBodyYaw;
        }
    }

    @Override
    public void setPrevPrevBodyYaw(float prevPrevBodyYaw)
    {
        this.prevPrevBodyYaw = prevPrevBodyYaw;
    }

    @Override
    public float[] getExtraVariables()
    {
        return this.extraVariables;
    }

    @Override
    public float[] getPrevExtraVariables()
    {
        return this.prevExtraVariables;
    }

    @Override
    public AABB getPickingHitbox()
    {
        float w = this.mcEntity.getWidth();
        float h = this.mcEntity.getHeight();

        return new AABB(
            this.getX() - w / 2, this.getY(), this.getZ() - w / 2,
            w, h, w
        );
    }

    @Override
    public void update()
    {
        this.lastVelocity = this.mcEntity.getVelocity();
        this.prevPrevBodyYaw = this.getPrevBodyYaw();

        for (int i = 0; i < this.extraVariables.length; i++)
        {
            this.prevExtraVariables[i] = this.extraVariables[i];
        }
    }

    @Override
    public LimbAnimator getLimbAnimator()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.limbAnimator;
        }

        return null;
    }

    @Override
    public float getLimbPos(float tickDelta)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.limbAnimator.getPos(tickDelta);
        }

        return 0F;
    }

    @Override
    public float getLimbSpeed(float tickDelta)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.limbAnimator.getSpeed(tickDelta);
        }

        return 0F;
    }

    @Override
    public float getLeaningPitch(float tickDelta)
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.getLeaningPitch(tickDelta);
        }

        return 0F;
    }

    @Override
    public boolean isTouchingWater()
    {
        return this.mcEntity.isTouchingWater();
    }

    @Override
    public EntityPose getEntityPose()
    {
        return this.mcEntity.getPose();
    }

    @Override
    public int getRoll()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.getRoll();
        }

        return 0;
    }

    @Override
    public boolean isFallFlying()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.isFallFlying();
        }

        return false;
    }

    @Override
    public Vec3d getRotationVec(float transition)
    {
        return this.mcEntity.getRotationVec(transition);
    }

    @Override
    public Vec3d lerpVelocity(float transition)
    {
        return this.lastVelocity.lerp(this.mcEntity.getVelocity(), transition);
    }

    @Override
    public boolean isUsingRiptide()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.isUsingRiptide();
        }

        return false;
    }

    /* ---- Item use + hand swing read/write
     *
     * All implementations gate on {@code instanceof LivingEntity} so non-living
     * MC entities (item drops, projectiles, etc.) silently no-op when their
     * MCEntity is asked about item-use state. */

    @Override
    public boolean isUsingItem()
    {
        return this.mcEntity instanceof LivingEntity living && living.isUsingItem();
    }

    @Override
    public int getActiveHandIndex()
    {
        if (this.mcEntity instanceof LivingEntity living && living.isUsingItem())
        {
            return living.getActiveHand() == Hand.OFF_HAND ? 1 : 0;
        }

        return -1;
    }

    @Override
    public int getItemUseTime()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.getItemUseTime();
        }

        return 0;
    }

    @Override
    public void setItemUseState(boolean using, int handIndex, int useTime)
    {
        if (!(this.mcEntity instanceof LivingEntity living))
        {
            return;
        }

        if (!using)
        {
            /* Mid-use → not-using transition. clearActiveItem properly
             * fires the per-hand stop callbacks (bow release WITHOUT
             * shooting an arrow, fishing rod retract animation, etc.).
             * It's a no-op if no item use is currently active. */
            if (living.isUsingItem())
            {
                living.clearActiveItem();
            }

            if (living instanceof LivingEntityAccessor accessor)
            {
                accessor.bbs$setLivingFlag(1, false);
                accessor.bbs$setActiveItemStack(ItemStack.EMPTY);
                accessor.bbs$setItemUseTimeLeft(0);
            }

            return;
        }

        Hand hand = handIndex == 1 ? Hand.OFF_HAND : Hand.MAIN_HAND;
        ItemStack held = living.getStackInHand(hand);

        if (held == null || held.isEmpty())
        {
            if (living.isUsingItem())
            {
                living.clearActiveItem();
            }

            if (living instanceof LivingEntityAccessor accessor)
            {
                accessor.bbs$setLivingFlag(1, false);
                accessor.bbs$setActiveItemStack(ItemStack.EMPTY);
                accessor.bbs$setItemUseTimeLeft(0);
            }

            return;
        }

        /* Start a use if we're not already using one — setCurrentHand
         * is idempotent (no-op when isUsingItem() is already true), and
         * crucially it sets the activeItemStack + initial itemUseTimeLeft
         * from the actor's currently-held item. Required for the
         * renderer to know WHICH item the actor is using; we can't fake
         * that with field access alone. */
        if (!living.isUsingItem() || living.getActiveHand() != hand)
        {
            if (living.isUsingItem())
            {
                living.clearActiveItem();
            }

            living.setCurrentHand(hand);
        }

        /* Now force the count-down to match what was recorded. MC ticks
         * itemUseTimeLeft down naturally each tick of LivingEntity.tick();
         * by overriding it every tick we keep the visual progress tied
         * to the keyframe value (and tolerate any drift from frame-rate
         * differences between record and playback). */
        if (living instanceof LivingEntityAccessor accessor)
        {
            accessor.bbs$setLivingFlag(1, true);
            accessor.bbs$setLivingFlag(2, hand == Hand.OFF_HAND);
            accessor.bbs$setActiveItemStack(held);

            int maxUseTime = held.getMaxUseTime();
            int useTimeLeft = Math.max(0, maxUseTime - useTime);

            accessor.bbs$setItemUseTimeLeft(useTimeLeft);
        }
    }

    @Override
    public boolean isHandSwinging()
    {
        return this.mcEntity instanceof LivingEntity living && living.handSwinging;
    }

    @Override
    public int getHandSwingTicks()
    {
        if (this.mcEntity instanceof LivingEntity living)
        {
            return living.handSwingTicks;
        }

        return 0;
    }

    @Override
    public int getSwingHandIndex()
    {
        if (this.mcEntity instanceof LivingEntity living && living instanceof LivingEntityAccessor accessor)
        {
            return accessor.bbs$getPreferredHand() == Hand.OFF_HAND ? 1 : 0;
        }

        return 0;
    }

    @Override
    public void setHandSwingState(boolean swinging, int swingTicks, int handIndex)
    {
        if (!(this.mcEntity instanceof LivingEntity living))
        {
            return;
        }

        /* handSwinging and handSwingTicks are both public on LivingEntity
         * in 1.20.1 mappings, so we just write them. tickHandSwing() in
         * the next tick advances handSwingTicks by 1 and resets at the
         * duration — keep the recorded value precise we re-overwrite
         * every tick from ReplayKeyframes.apply(). */
        if (living instanceof LivingEntityAccessor accessor)
        {
            accessor.bbs$setPreferredHand(handIndex == 1 ? Hand.OFF_HAND : Hand.MAIN_HAND);

            int duration = Math.max(1, accessor.bbs$getHandSwingDuration());
            float current = swinging ? Math.min(1F, Math.max(0, swingTicks) / (float) duration) : 0F;
            float previous = swinging ? Math.min(1F, Math.max(0, swingTicks - 1) / (float) duration) : 0F;

            accessor.bbs$setLastHandSwingProgress(previous);
            accessor.bbs$setHandSwingProgress(current);
        }

        living.handSwinging = swinging;
        living.handSwingTicks = Math.max(0, swingTicks);
    }
}
