package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Zoom punch — eased FOV change (positive amount = punch in). */
public class ZoomClip extends CinematicMoveClip
{
    public ZoomClip()
    {
        super(15F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        position.angle.fov -= amount * t;
    }

    @Override
    public Clip create()
    {
        return new ZoomClip();
    }
}
