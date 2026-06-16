package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Boom / pedestal — eased pure vertical lift. */
public class BoomClip extends CinematicMoveClip
{
    public BoomClip()
    {
        super(3F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        position.point.y += amount * t;
    }

    @Override
    public Clip create()
    {
        return new BoomClip();
    }
}
