package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Whip pan — eased fast yaw sweep (pair with a short duration for snap cuts). */
public class WhipClip extends CinematicMoveClip
{
    public WhipClip()
    {
        super(60F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        position.angle.yaw += amount * t;
    }

    @Override
    public Clip create()
    {
        return new WhipClip();
    }
}
