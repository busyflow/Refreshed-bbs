package mchorse.bbs_mod.entity;

import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.network.ServerNetwork;
import mchorse.bbs_mod.utils.pose.Transform;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Arm;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ActorEntity extends LivingEntity implements IEntityFormProvider
{
    public static DefaultAttributeContainer.Builder createActorAttributes()
    {
        return LivingEntity.createLivingAttributes()
            .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 1D)
            .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.1D)
            .add(EntityAttributes.GENERIC_ATTACK_SPEED)
            .add(EntityAttributes.GENERIC_LUCK);
    }

    private boolean despawn;
    private MCEntity entity = new MCEntity(this);
    private Form form;

    private Map<EquipmentSlot, ItemStack> equipment = new HashMap<>();

    public ActorEntity(EntityType<? extends LivingEntity> entityType, World world)
    {
        super(entityType, world);
    }

    public MCEntity getEntity()
    {
        return this.entity;
    }

    @Override
    public int getEntityId()
    {
        return this.getId();
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    @Override
    public void setForm(Form form)
    {
        Form lastForm = this.form;

        this.form = form;

        if (!this.getWorld().isClient())
        {
            if (lastForm != null) lastForm.onDemorph(this);
            if (form != null) form.onMorph(this);
        }

        /* Refresh the cached bounding box so the next collision / hit
         * detection query sees the new form's hitbox immediately, instead
         * of using the stale player-sized box until the next pose change.
         * Without this an arrow fired right after morphing would still
         * miss a giant-scaled actor. */
        this.calculateDimensions();
    }

    /**
     * Hitbox follows the form so attacks on the visible silhouette actually
     * register damage. Three branches:
     *
     * <ul>
     *   <li>No form → vanilla actor dimensions (player-sized 0.6 × 1.8).</li>
     *   <li>{@code form.hitbox = true} → explicit
     *       {@code hitboxWidth} / {@code hitboxHeight} from the form (mirrors
     *       {@link mchorse.bbs_mod.mixin.PlayerEntityMixin#onGetDimensions}
     *       so morphed players and actors share the same opt-in path).</li>
     *   <li>{@code form.hitbox = false} → vanilla dimensions scaled by the
     *       form's transform scale, so cranking a model up to 3× also gives
     *       the actor a 3× hitbox without forcing the user to also click
     *       the hitbox toggle. Horizontal width averages the X and Z scales
     *       since the hitbox is square in plan view.</li>
     * </ul>
     */
    @Override
    public EntityDimensions getDimensions(EntityPose pose)
    {
        EntityDimensions base = super.getDimensions(pose);

        if (this.form == null)
        {
            return base;
        }

        if (this.form.hitbox.get())
        {
            float height = this.form.hitboxHeight.get() * (this.isSneaking() ? this.form.hitboxSneakMultiplier.get() : 1F);
            float width = this.form.hitboxWidth.get();

            return base.fixed
                ? EntityDimensions.fixed(width, height)
                : EntityDimensions.changing(width, height);
        }

        Transform transform = this.form.transform.get();

        if (transform == null)
        {
            return base;
        }

        /* Guard against zero / negative scales which would produce a
         * degenerate hitbox that swallows every raytrace from the origin
         * or just fails collision entirely. Clamp to a small positive so
         * the actor can still be hit at "effectively-invisible" scale. */
        float scaleX = Math.max(0.01F, (transform.scale.x + transform.scale.z) * 0.5F);
        float scaleY = Math.max(0.01F, transform.scale.y);

        if (scaleX == 1F && scaleY == 1F)
        {
            return base;
        }

        return base.fixed
            ? EntityDimensions.fixed(base.width * scaleX, base.height * scaleY)
            : EntityDimensions.changing(base.width * scaleX, base.height * scaleY);
    }

    /**
     * Eye height follows the same rules as {@link #getDimensions} so the
     * actor's line-of-sight checks and projectile spawn anchor sit at the
     * right vertical position for the scaled hitbox. Without this a 3×
     * actor would still raycast from the original 1.62 m default and shoot
     * out of its chin.
     */
    @Override
    protected float getActiveEyeHeight(EntityPose pose, EntityDimensions dimensions)
    {
        float base = super.getActiveEyeHeight(pose, dimensions);

        if (this.form == null)
        {
            return base;
        }

        if (this.form.hitbox.get())
        {
            float height = this.form.hitboxHeight.get() * (this.isSneaking() ? this.form.hitboxSneakMultiplier.get() : 1F);

            return this.form.hitboxEyeHeight.get() * height;
        }

        Transform transform = this.form.transform.get();

        if (transform == null)
        {
            return base;
        }

        float scaleY = Math.max(0.01F, transform.scale.y);

        return base * scaleY;
    }

    @Override
    public boolean shouldRender(double distance)
    {
        double d = this.getBoundingBox().getAverageSideLength();

        if (Double.isNaN(d))
        {
            d = 1D;
        }

        return distance < (d * 256D) * (d * 256D);
    }

    @Override
    public Iterable<ItemStack> getHandItems()
    {
        return List.of(this.getEquippedStack(EquipmentSlot.MAINHAND), this.getEquippedStack(EquipmentSlot.OFFHAND));
    }

    @Override
    public Iterable<ItemStack> getArmorItems()
    {
        return List.of(this.getEquippedStack(EquipmentSlot.FEET), this.getEquippedStack(EquipmentSlot.LEGS), this.getEquippedStack(EquipmentSlot.CHEST), this.getEquippedStack(EquipmentSlot.HEAD));
    }

    @Override
    public ItemStack getEquippedStack(EquipmentSlot slot)
    {
        return this.equipment.getOrDefault(slot, ItemStack.EMPTY);
    }

    @Override
    public void equipStack(EquipmentSlot slot, ItemStack stack)
    {
        this.equipment.put(slot, stack == null ? ItemStack.EMPTY : stack);
    }

    @Override
    public Arm getMainArm()
    {
        return Arm.RIGHT;
    }

    @Override
    public void tick()
    {
        super.tick();

        this.tickHandSwing();

        if (this.form != null)
        {
            this.form.update(this.entity);
        }

        if (this.getWorld().isClient)
        {
            return;
        }

        /* Pickup items — plain vanilla vacuum (matches original BBS): any
         * nearby pickable item is collected with the vanilla pickup
         * animation. Uses the vanilla pickup reach, expand(1, 0.5, 1). */
        Box box = this.getBoundingBox().expand(1D, 0.5D, 1D);
        List<Entity> list = this.getWorld().getOtherEntities(this, box);

        for (Entity entity : list)
        {
            if (entity instanceof ItemEntity itemEntity)
            {
                ItemStack itemStack = itemEntity.getStack();
                int i = itemStack.getCount();

                if (!entity.isRemoved() && !itemEntity.cannotPickup())
                {
                    ((ServerWorld) this.getWorld()).getChunkManager().sendToOtherNearbyPlayers(entity, new ItemPickupAnimationS2CPacket(entity.getId(), this.getId(), i));
                    entity.discard();
                }
            }
        }
    }

    @Override
    public void checkDespawn()
    {
        super.checkDespawn();

        if (this.despawn)
        {
            this.discard();
        }
    }

    @Override
    public void onStartedTrackingBy(ServerPlayerEntity player)
    {
        super.onStartedTrackingBy(player);

        ServerNetwork.sendEntityForm(player, this);
    }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt)
    {
        super.readCustomDataFromNbt(nbt);

        this.despawn = nbt.getBoolean("despawn");
    }

    @Override
    public void writeCustomDataToNbt(NbtCompound nbt)
    {
        super.writeCustomDataToNbt(nbt);

        nbt.putBoolean("despawn", true);
    }

    @Override
    protected int getPermissionLevel()
    {
        return 4;
    }
}
