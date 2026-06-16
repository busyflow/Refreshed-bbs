package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.ClipContext;

/**
 * Base for the procedural "living camera" clips (drift, handheld, drone,
 * impact). Drives a time-based noise rather than an A-to-B move. {@code amount}
 * scales the magnitude, {@code frequency} scales the speed; {@code progress}
 * (0..1 across the clip) is handed to subclasses so one-shot effects can decay.
 * The {@code envelope} still fades the whole effect in/out.
 */
public abstract class CinematicNoiseClip extends CameraClip
{
    public final ValueFloat amount = new ValueFloat("amount", 0.3F);
    public final ValueFloat frequency = new ValueFloat("frequency", 1F);

    public CinematicNoiseClip(float defaultAmount, float defaultFrequency)
    {
        super();

        this.amount.set(defaultAmount);
        this.frequency.set(defaultFrequency);

        this.add(this.amount);
        this.add(this.frequency);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float time = (context.ticks + context.transition) * 0.1F * Math.max(0.001F, this.frequency.get());
        int duration = Math.max(1, this.duration.get());
        float progress = MathUtils.clamp((context.relativeTick + context.transition) / (float) duration, 0F, 1F);

        this.applyNoise(position, time, this.amount.get(), progress);
    }

    protected abstract void applyNoise(Position position, float time, float amount, float progress);
}
