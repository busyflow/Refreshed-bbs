package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Drift — slow, subtle living sway on a held shot. */
public class DriftClip extends CinematicNoiseClip
{
    public DriftClip()
    {
        super(0.4F, 0.4F);
    }

    @Override
    protected void applyNoise(Position position, float time, float amount, float progress)
    {
        position.angle.yaw += Math.sin(time * 0.5F) * amount;
        position.angle.pitch += Math.cos(time * 0.37F) * amount * 0.6F;
    }

    @Override
    public Clip create()
    {
        return new DriftClip();
    }
}
