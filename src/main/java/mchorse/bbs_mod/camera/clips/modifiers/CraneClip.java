package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;

/** Crane / jib — eased rise with a downward pitch arc, sweeping over the scene. */
public class CraneClip extends CinematicMoveClip
{
    public CraneClip()
    {
        super(3F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        position.point.y += amount * t;
        position.angle.pitch += amount * 1.5F * t;
    }

    @Override
    public Clip create()
    {
        return new CraneClip();
    }
}
