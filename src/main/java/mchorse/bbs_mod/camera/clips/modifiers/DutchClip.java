package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Dutch tilt — eased canted roll for tension / unease. */
public class DutchClip extends CinematicMoveClip
{
    public DutchClip()
    {
        super(12F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        position.angle.roll += amount * t;
    }

    @Override
    public Clip create()
    {
        return new DutchClip();
    }
}
