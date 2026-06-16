package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Handheld — organic multi-frequency sway + breathing (documentary realism). */
public class HandheldClip extends CinematicNoiseClip
{
    public HandheldClip()
    {
        super(0.6F, 1F);
    }

    @Override
    protected void applyNoise(Position position, float time, float amount, float progress)
    {
        position.point.x += (Math.sin(time * 1.1F) + 0.5 * Math.sin(time * 2.3F)) * amount * 0.08F;
        position.point.y += (Math.cos(time * 0.9F) + 0.5 * Math.sin(time * 1.7F)) * amount * 0.08F;
        position.angle.yaw += Math.sin(time * 1.3F) * amount;
        position.angle.pitch += Math.cos(time * 1.05F) * amount * 0.8F;
    }

    @Override
    public Clip create()
    {
        return new HandheldClip();
    }
}
