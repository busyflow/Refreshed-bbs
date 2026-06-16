package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Vector3f;

/** Truck — eased lateral slide along the camera's right vector (parallax). */
public class TruckClip extends CinematicMoveClip
{
    public TruckClip()
    {
        super(3F);
    }

    @Override
    protected void applyMove(Position position, float t, float amount)
    {
        Vector3f right = Matrices.rotation(0F, MathUtils.toRad(180 - (position.angle.yaw + 90F))).normalize().mul(amount * t);

        position.point.x += right.x;
        position.point.z += right.z;
    }

    @Override
    public Clip create()
    {
        return new TruckClip();
    }
}
