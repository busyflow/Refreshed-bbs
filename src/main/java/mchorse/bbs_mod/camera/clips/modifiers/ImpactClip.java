package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Impact — a single decaying shake on a hit / landing / explosion. */
public class ImpactClip extends CinematicNoiseClip
{
    public ImpactClip()
    {
        super(4F, 3F);
    }

    @Override
    protected void applyNoise(Position position, float time, float amount, float progress)
    {
        float decay = (1F - progress) * (1F - progress);

        position.angle.yaw += Math.sin(time * 4F) * amount * decay;
        position.angle.pitch += Math.cos(time * 3.5F) * amount * decay;
        position.point.y += Math.sin(time * 5F) * amount * 0.08F * decay;
    }

    @Override
    public Clip create()
    {
        return new ImpactClip();
    }
}
