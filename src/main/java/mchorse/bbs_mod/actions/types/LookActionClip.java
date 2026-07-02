package mchorse.bbs_mod.actions.types;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import io.netty.util.collection.IntObjectMap;

import java.util.List;

/**
 * Action clip that smoothly pulls a replay's rotation toward another
 * replay over the clip's duration. The clip stores a single target
 * replay index plus four independent 0..1 blend channels — yaw, pitch,
 * headYaw, bodyYaw — each animated by its own keyframes. A blend value
 * of {@code 0} means "leave this channel exactly as the underlying replay
 * had it"; {@code 1} means "snap fully to the look-at angle"; anything
 * in-between blends along the shortest arc for the yaws.
 *
 * <p>Each channel uses the standard keyframe interpolation curves — set
 * a keyframe to {@code 1} at the tick where the actor should be looking,
 * a keyframe to {@code 0} at the tick where they should look back, and
 * cubic/bezier interp does the ease-in/ease-out automatically.
 *
 * <p>Channels are added to the clip's child-value group via {@link #add},
 * so they serialize / deserialize alongside {@link #target} and survive
 * save/load with no extra plumbing. Frequency is forced to 1 so the
 * inherited {@link ActionClip#applyClient} firing loop calls us every
 * tick of the clip's duration (the default 0 would only fire at the
 * start tick).
 */
public class LookActionClip extends ActionClip
{
    private static final float VANILLA_HEAD_BODY_LIMIT = 75F;

    /** Replay index in {@link Film#replays} to look at. {@code -1}
     *  disables this clip (no look-at is applied even if blends are
     *  non-zero). Stored as an int so renames of the target replay
     *  don't re-bind through stale labels. */
    public final ValueInt target = new ValueInt("target", -1);

    public final KeyframeChannel<Float> yaw = new KeyframeChannel<>("yaw", KeyframeFactories.FLOAT);
    public final KeyframeChannel<Float> pitch = new KeyframeChannel<>("pitch", KeyframeFactories.FLOAT);
    public final KeyframeChannel<Float> headYaw = new KeyframeChannel<>("headYaw", KeyframeFactories.FLOAT);
    public final KeyframeChannel<Float> bodyYaw = new KeyframeChannel<>("bodyYaw", KeyframeFactories.FLOAT);

    /** Convenience array in the same order they appear in the editor —
     *  matches the {@link mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip#channels}
     *  pattern so a generic UI can iterate them without reflection. */
    public final KeyframeChannel<Float>[] channels;

    /**
     * Live entity map (keyed by replay index) for the film currently being
     * applied, set by the film controller right before it runs client
     * actions. Lets the look-at read the target replay's ACTUAL rendered
     * position each tick — which reflects position keyframes, relative
     * offset and looping — instead of re-interpolating the raw position
     * keyframes (the "true origin"). Falls back to keyframes when null or
     * the target has no live entity (e.g. disabled). Client render thread
     * only, so a plain static is safe. */
    public static IntObjectMap<IEntity> liveEntities;
    private static int liveGlobalTick;

    public static void setLiveEntities(IntObjectMap<IEntity> entities)
    {
        liveEntities = entities;
    }

    public static void setContext(IntObjectMap<IEntity> entities, int globalTick)
    {
        liveEntities = entities;
        liveGlobalTick = globalTick;
    }

    @SuppressWarnings("unchecked")
    public LookActionClip()
    {
        super();

        this.channels = new KeyframeChannel[] { this.yaw, this.pitch, this.headYaw, this.bodyYaw };

        this.add(this.target);

        for (KeyframeChannel<Float> channel : this.channels)
        {
            this.add(channel);
        }

        /* Fire every tick during the clip's duration so blend changes
         * apply continuously. The user can change this but normally
         * shouldn't. */
        this.frequency.set(1);
    }

    @Override
    public boolean isClient()
    {
        return true;
    }

    @Override
    protected void applyClientAction(IEntity entity, Film film, Replay replay, int tick)
    {
        if (entity == null || film == null)
        {
            return;
        }

        int targetIndex = this.target.get();

        if (targetIndex < 0)
        {
            return;
        }

        /* Tick relative to clip start — keyframes are stored relative to
         * the clip's local timeline, so the inherited keyframe interp
         * works the same way it does inside a KeyframeClip. */
        float localTick = tick - this.tick.get();

        float yawBlend = sample(this.yaw, localTick);
        float pitchBlend = sample(this.pitch, localTick);
        float headYawBlend = sample(this.headYaw, localTick);
        float bodyYawBlend = sample(this.bodyYaw, localTick);

        /* Bail before computing the look-at when every blend is zero —
         * the result would be a no-op anyway and we save the math. */
        if (yawBlend <= 0F && pitchBlend <= 0F && headYawBlend <= 0F && bodyYawBlend <= 0F)
        {
            return;
        }

        List<Replay> replays = film.replays.getList();

        if (targetIndex >= replays.size())
        {
            return;
        }

        Replay target = replays.get(targetIndex);

        if (target == replay)
        {
            /* Looking at yourself produces a zero direction; bail. */
            return;
        }

        /* Eye-to-eye aim so the head doesn't tilt toward the target's
         * feet at close range. The actor's own eye height is honoured for
         * the source; the target's eye height comes from its live entity
         * when available, else the vanilla 1.62 fallback. */
        double eyeSelf = entity.getEyeHeight();

        /* Resolve the target's eye height from the live entity when possible,
         * but sample its position from keyframes using the film's global tick.
         * Reading live current/prev positions here is order-dependent: if the
         * target replay is updated later in the entity loop, a look clip can
         * see yesterday's target for one frame. Keyframe sampling is stable
         * for every source/target order and removes that split-second pop. */
        IEntity targetEntity = liveEntities == null ? null : liveEntities.get(targetIndex);

        double eyeTarget = targetEntity != null ? targetEntity.getEyeHeight() : 1.62D;

        /* CURRENT-tick look-at — direction from this actor's current
         * position toward the target's current position. */
        double tx, ty, tz;

        int targetTick = target.getTick(liveGlobalTick);

        tx = target.keyframes.x.interpolate(targetTick);
        ty = target.keyframes.y.interpolate(targetTick);
        tz = target.keyframes.z.interpolate(targetTick);

        double ax = entity.getX();
        double ay = entity.getY();
        double az = entity.getZ();

        LookAngles look = computeLookAngles(tx - ax, (ty + eyeTarget) - (ay + eyeSelf), tz - az);

        if (look == null)
        {
            return;
        }

        /* PREVIOUS-tick look-at — uses the actor's and the target's
         * previous-tick positions (the same anchors the renderer Lerps
         * between for sub-frame interpolation) plus the blend value
         * sampled at the previous local tick. This is what makes the
         * head-follow feel smooth: setting prev = current would give the
         * renderer zero to interpolate, producing a one-tick snap every
         * frame; setting prev to the previous tick's blended angle lets
         * Lerps.lerp(prev, current, transition) glide through sub-ticks. */
        float prevLocalTick = Math.max(0F, localTick - 1F);
        float yawBlendPrev = sample(this.yaw, prevLocalTick);
        float pitchBlendPrev = sample(this.pitch, prevLocalTick);
        float headYawBlendPrev = sample(this.headYaw, prevLocalTick);
        float bodyYawBlendPrev = sample(this.bodyYaw, prevLocalTick);

        double prevTx, prevTy, prevTz;

        int prevTargetTick = target.getTick(liveGlobalTick - 1);

        prevTx = target.keyframes.x.interpolate(prevTargetTick);
        prevTy = target.keyframes.y.interpolate(prevTargetTick);
        prevTz = target.keyframes.z.interpolate(prevTargetTick);

        double prevAx = entity.getPrevX();
        double prevAy = entity.getPrevY();
        double prevAz = entity.getPrevZ();

        LookAngles prevLook = computeLookAngles(prevTx - prevAx, (prevTy + eyeTarget) - (prevAy + eyeSelf), prevTz - prevAz);

        if (prevLook == null)
        {
            prevLook = look;
        }

        float currYaw = entity.getYaw();
        float currPitch = entity.getPitch();
        float currHeadYaw = entity.getHeadYaw();
        float currBodyYaw = entity.getBodyYaw();

        float prevYaw = entity.getPrevYaw();
        float prevPitch = entity.getPrevPitch();
        float prevHeadYaw = entity.getPrevHeadYaw();
        float prevBodyYaw = entity.getPrevBodyYaw();

        float newYaw = blendAngle(currYaw, look.yaw, yawBlend);
        float newPitch = currPitch + (look.pitch - currPitch) * MathUtils.clamp(pitchBlend, 0F, 1F);
        float newHeadYaw = blendAngle(currHeadYaw, look.yaw, headYawBlend);
        float newBodyYaw = blendAngle(currBodyYaw, look.yaw, bodyYawBlend);

        float newPrevYaw = blendAngle(prevYaw, prevLook.yaw, yawBlendPrev);
        float newPrevPitch = prevPitch + (prevLook.pitch - prevPitch) * MathUtils.clamp(pitchBlendPrev, 0F, 1F);
        float newPrevHeadYaw = blendAngle(prevHeadYaw, prevLook.yaw, headYawBlendPrev);
        float newPrevBodyYaw = blendAngle(prevBodyYaw, prevLook.yaw, bodyYawBlendPrev);

        if (usesVanillaNeckLimit(yawBlend, headYawBlend, bodyYawBlend))
        {
            newHeadYaw = unwrapAngle(currHeadYaw, look.yaw);
            newBodyYaw = limitBodyYaw(currBodyYaw, look.yaw);
            newYaw = newBodyYaw;
        }

        if (usesVanillaNeckLimit(yawBlendPrev, headYawBlendPrev, bodyYawBlendPrev))
        {
            newPrevHeadYaw = unwrapAngle(prevHeadYaw, prevLook.yaw);
            newPrevBodyYaw = limitBodyYaw(prevBodyYaw, prevLook.yaw);
            newPrevYaw = newPrevBodyYaw;
        }

        newYaw = unwrapAngle(newPrevYaw, newYaw);
        newHeadYaw = unwrapAngle(newPrevHeadYaw, newHeadYaw);
        newBodyYaw = unwrapAngle(newPrevBodyYaw, newBodyYaw);

        entity.setYaw(newYaw);
        entity.setPitch(newPitch);
        entity.setHeadYaw(newHeadYaw);
        entity.setBodyYaw(newBodyYaw);

        entity.setPrevYaw(newPrevYaw);
        entity.setPrevPitch(newPrevPitch);
        entity.setPrevHeadYaw(newPrevHeadYaw);
        entity.setPrevBodyYaw(newPrevBodyYaw);
    }

    /** Read the blend factor at {@code localTick} from a float channel,
     *  defaulting to {@code 0} when the channel is empty. The keyframes
     *  themselves carry the interpolation curve (linear / cubic / bezier /
     *  step / etc.) so ease-in / ease-out is the user's choice per
     *  keyframe. The result is clamped to [0, 1]. */
    private static float sample(KeyframeChannel<Float> channel, float localTick)
    {
        if (channel.isEmpty())
        {
            return 0F;
        }

        Float v = channel.interpolate(localTick);

        if (v == null)
        {
            return 0F;
        }

        return MathUtils.clamp(v.floatValue(), 0F, 1F);
    }

    private static float blendAngle(float current, float target, float blend)
    {
        float b = MathUtils.clamp(blend, 0F, 1F);

        if (b <= 0F) return current;

        float diff = ((target - current) % 360F + 540F) % 360F - 180F;

        return current + diff * b;
    }

    private static LookAngles computeLookAngles(double dx, double dy, double dz)
    {
        double horiz = Math.sqrt(dx * dx + dz * dz);

        if (horiz < 1.0E-6D && Math.abs(dy) < 1.0E-6D)
        {
            return null;
        }

        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(horiz, 1.0E-6D)));

        return new LookAngles(yaw, pitch);
    }

    private static boolean usesVanillaNeckLimit(float yawBlend, float headYawBlend, float bodyYawBlend)
    {
        return yawBlend >= 0.999F && headYawBlend >= 0.999F && bodyYawBlend >= 0.999F;
    }

    private static float limitBodyYaw(float currentBodyYaw, float desiredHeadYaw)
    {
        float unwrappedHeadYaw = unwrapAngle(currentBodyYaw, desiredHeadYaw);
        float diff = wrapDegrees(unwrappedHeadYaw - currentBodyYaw);

        if (Math.abs(diff) <= VANILLA_HEAD_BODY_LIMIT)
        {
            return currentBodyYaw;
        }

        return unwrappedHeadYaw - Math.signum(diff) * VANILLA_HEAD_BODY_LIMIT;
    }

    private static float wrapDegrees(float angle)
    {
        return (angle % 360F + 540F) % 360F - 180F;
    }

    private static float unwrapAngle(float reference, float angle)
    {
        return reference + wrapDegrees(angle - reference);
    }

    private record LookAngles(float yaw, float pitch) {}

    @Override
    protected Clip create()
    {
        return new LookActionClip();
    }
}
