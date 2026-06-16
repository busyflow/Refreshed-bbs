package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Vector3f;

/** Push-in / pull-out — eased dolly along the camera's look direction. */
public class PushClip extends CinematicMoveClip
{
    public PushClip()
    {
        super(3F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        Vector3f look = Matrices.rotation(MathUtils.toRad(position.angle.pitch), MathUtils.toRad(180 - position.angle.yaw)).normalize().mul(amount * t);

        position.point.x += look.x;
        position.point.y += look.y;
        position.point.z += look.z;
    }

    @Override
    public Clip create()
    {
        return new PushClip();
    }
}
