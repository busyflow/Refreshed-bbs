package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.entity.ActorEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Defensive crit-particle spawn for BBS actor targets.
 *
 * <p><b>The bug.</b> Vanilla MC fires the crit particle via the server's
 * {@code sendEntityStatus(target, (byte) 4)} which clients receive and
 * route to {@code LivingEntity.handleStatus(4)}. {@link ActorEntity}
 * inherits that, so on paper it should work — but in practice users
 * report no crit particles when they land falling-strikes on replay
 * actors. The packet either isn't tracked for actors, or BBS's interaction
 * routing intercepts the attack before the server sees a crit. We don't
 * have time to chase down which; this mixin adds a client-side particle
 * spawn on top so users get the visual regardless of whether the
 * natural flow fires.
 *
 * <p><b>Why not always spawn.</b> If we fire on every {@code PlayerEntity.attack}
 * we'd double up with vanilla's natural flow on regular mobs. So this is
 * gated on {@code target instanceof ActorEntity} — BBS-specific spawn
 * only for BBS actors. Vanilla mobs keep their existing single-particle
 * spawn.
 *
 * <p>Crit detection mirrors vanilla's own (see {@code PlayerEntity.attack}):
 * falling, off-ground, not sprinting / climbing / in-water / blinded /
 * mounted, attacking a LivingEntity. The {@code bbs$wasCritCondition}
 * flag is captured at HEAD (before {@code attack} mutates fall state)
 * and spawned at TAIL only if the target's {@code hurtTime} ticked
 * up — i.e. damage actually applied this swing.
 */
@Mixin(PlayerEntity.class)
public abstract class PlayerEntityCritParticleMixin
{
    @Unique private boolean bbs$wasCritCondition;

    @Inject(method = "attack", at = @At("HEAD"))
    private void bbs$captureCritState(Entity target, CallbackInfo ci)
    {
        PlayerEntity self = (PlayerEntity) (Object) this;

        /* Skip on server side — the mixin loads in both environments in
         * singleplayer (client mixin config applies to client-loaded
         * classes only, but in singleplayer the same JVM hosts server too,
         * and class verification doesn't split per-side). We only want
         * client-side particle spawn since we'd otherwise interleave with
         * vanilla's server-side handleStatus flow. */
        if (!self.getWorld().isClient)
        {
            this.bbs$wasCritCondition = false;
            return;
        }

        this.bbs$wasCritCondition = self.fallDistance > 0.0F
            && !self.isOnGround()
            && !self.isClimbing()
            && !self.isTouchingWater()
            && !self.hasStatusEffect(StatusEffects.BLINDNESS)
            && !self.hasVehicle()
            && target instanceof LivingEntity
            && !self.isSprinting();
    }

    @Inject(method = "attack", at = @At("RETURN"))
    private void bbs$spawnCritParticles(Entity target, CallbackInfo ci)
    {
        if (!this.bbs$wasCritCondition)
        {
            return;
        }

        /* Restrict to BBS actor targets so we don't double up with
         * vanilla's natural flow on regular mobs. Vanilla flow only
         * fails for ActorEntity, so that's the only case we need to
         * compensate for. */
        if (!(target instanceof ActorEntity actor))
        {
            return;
        }

        /* {@code hurtTime} ticks up immediately when damage applies — it's
         * MC's own marker for "this entity got hit this tick". If it's
         * zero the attack didn't connect (target invulnerable, cancelled,
         * out of range despite the visual swing). No particle in that
         * case so users don't get phantom feedback. */
        if (actor.hurtTime <= 0)
        {
            return;
        }

        Random random = actor.getRandom();

        /* Five particles, gaussian-jittered velocity, around the body —
         * mirrors LivingEntity.handleStatus(4) so the result looks
         * indistinguishable from vanilla's own crit puff. */
        for (int i = 0; i < 5; i++)
        {
            double dx = random.nextGaussian() * 0.02;
            double dy = random.nextGaussian() * 0.02;
            double dz = random.nextGaussian() * 0.02;

            actor.getWorld().addParticle(
                ParticleTypes.CRIT,
                actor.getParticleX(1.0),
                actor.getRandomBodyY() + 1.0,
                actor.getParticleZ(1.0),
                dx, dy, dz
            );
        }
    }
}
