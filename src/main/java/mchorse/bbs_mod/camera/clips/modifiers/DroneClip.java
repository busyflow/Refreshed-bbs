package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Drone — gentle vertical bob plus a banking roll, like an aerial flythrough. */
public class DroneClip extends CinematicNoiseClip
{
    public DroneClip()
    {
        super(1F, 0.6F);
    }

    @Override
    protected void applyNoise(Position position, float time, float amount, float progress)
    {
        position.point.y += Math.sin(time * 0.8F) * amount * 0.3F;
        position.angle.roll += Math.sin(time * 0.5F) * amount;
        position.angle.yaw += Math.cos(time * 0.3F) * amount * 0.4F;
    }

    @Override
    public Clip create()
    {
        return new DroneClip();
    }
}
