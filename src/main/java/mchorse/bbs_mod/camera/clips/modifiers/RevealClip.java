package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Vector3f;

/** Reveal — eased forward push combined with a rise (the "ta-da" move). */
public class RevealClip extends CinematicMoveClip
{
    public RevealClip()
    {
        super(3F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        Vector3f look = Matrices.rotation(MathUtils.toRad(position.angle.pitch), MathUtils.toRad(180 - position.angle.yaw)).normalize().mul(amount * t);

        position.point.x += look.x;
        position.point.z += look.z;
        position.point.y += amount * 0.7F * t;
    }

    @Override
    public Clip create()
    {
        return new RevealClip();
    }
}
